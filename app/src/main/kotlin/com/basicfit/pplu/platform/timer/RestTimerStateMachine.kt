package com.basicfit.pplu.platform.timer

import androidx.compose.runtime.Immutable
import kotlin.math.ceil
import kotlin.math.max

@Immutable
data class RestTimerState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val remainingSec: Int = 0,
    val totalSec: Int = 0,
    val endTimeMs: Long = 0L,
    val finishedEventId: Long = 0L
)

/**
 * Machine à états pure du chronomètre de repos (aucune dépendance Android).
 * Tout l'état mutable est encapsulé dans une unique instance protégée par un verrou.
 */
internal class RestTimerStateMachine(initialClockMs: () -> Long) {

    data class SchedulePlan(
        val token: Long,
        val endTimeMs: Long,
        val preAlertAtMs: Long?
    )

    data class CancelTransition(
        val previousToken: Long,
        val snapshot: RestTimerState
    )

    data class StartOrResumeTransition(
        val previousToken: Long?,
        val schedule: SchedulePlan,
        val snapshot: RestTimerState
    )

    data class AdjustTransition(
        val previousToken: Long?,
        val schedule: SchedulePlan?,
        val snapshot: RestTimerState,
        val shouldCancelNow: Boolean = false
    )

    data class TickTransition(
        val snapshot: RestTimerState,
        val shouldFirePreAlert: Boolean = false,
        val expiredToken: Long? = null
    )

    data class RefreshTransition(
        val snapshot: RestTimerState? = null,
        val shouldFirePreAlert: Boolean = false,
        val expiredToken: Long? = null
    )

    data class FinishTransition(
        val previousToken: Long,
        val snapshot: RestTimerState
    )

    private data class InternalTimerState(
        val isRunning: Boolean = false,
        val isPaused: Boolean = false,
        val remainingSec: Int = 0,
        val totalSec: Int = 0,
        val endTimeMs: Long = 0L,
        val sessionToken: Long = 0L,
        val finishedEventId: Long = 0L,
        val preAlertEligible: Boolean = false,
        val preAlertFired: Boolean = false
    ) {
        fun toPublicState(remainingOverride: Int = remainingSec, endTimeOverride: Long = endTimeMs): RestTimerState =
            RestTimerState(
                isRunning = isRunning,
                isPaused = isPaused,
                remainingSec = remainingOverride,
                totalSec = totalSec,
                endTimeMs = endTimeOverride,
                finishedEventId = finishedEventId
            )

        fun preAlertAtMsOrNull(): Long? =
            if (isRunning && preAlertEligible && !preAlertFired) {
                endTimeMs - PRE_ALERT_THRESHOLD_SEC * 1000L
            } else {
                null
            }
    }

    private val lock = Any()
    private var clockMs: () -> Long = initialClockMs
    private var state = InternalTimerState()

    fun setClock(provider: () -> Long) {
        synchronized(lock) {
            clockMs = provider
        }
    }

    fun readClockMs(): Long = synchronized(lock) { clockMs() }

    fun isRunning(): Boolean = synchronized(lock) { state.isRunning }

    fun isPaused(): Boolean = synchronized(lock) { state.isPaused }

    fun currentActiveSnapshot(): RestTimerState? = synchronized(lock) {
        when {
            state.isRunning -> state.toPublicState(
                remainingOverride = max(1, ceil((state.endTimeMs - clockMs()) / 1000.0).toInt()),
                endTimeOverride = state.endTimeMs
            )
            state.isPaused -> state.toPublicState(endTimeOverride = 0L)
            else -> null
        }
    }

    fun start(durationSec: Int): StartOrResumeTransition = synchronized(lock) {
        val safeDuration = if (durationSec <= 0) 120 else durationSec
        val previousToken = state.sessionToken
        val nextToken = previousToken + 1
        val endMs = clockMs() + safeDuration * 1000L
        val nextState = state.copy(
            isRunning = true,
            isPaused = false,
            remainingSec = safeDuration,
            totalSec = safeDuration,
            endTimeMs = endMs,
            sessionToken = nextToken,
            preAlertEligible = safeDuration >= PRE_ALERT_MIN_DURATION_SEC,
            preAlertFired = false
        )
        state = nextState
        StartOrResumeTransition(
            previousToken = previousToken,
            schedule = SchedulePlan(nextToken, endMs, nextState.preAlertAtMsOrNull()),
            snapshot = nextState.toPublicState()
        )
    }

    fun pause(): CancelTransition? = synchronized(lock) {
        if (!state.isRunning) return@synchronized null
        val previousToken = state.sessionToken
        val rem = max(1, ceil((state.endTimeMs - clockMs()) / 1000.0).toInt())
        val nextState = state.copy(
            isRunning = false,
            isPaused = true,
            remainingSec = rem,
            endTimeMs = 0L,
            sessionToken = previousToken + 1
        )
        state = nextState
        CancelTransition(previousToken = previousToken, snapshot = nextState.toPublicState())
    }

    fun resume(): StartOrResumeTransition? = synchronized(lock) {
        if (!state.isPaused || state.remainingSec <= 0) return@synchronized null
        val nextToken = state.sessionToken + 1
        val endMs = clockMs() + state.remainingSec * 1000L
        val nextState = state.copy(
            isRunning = true,
            isPaused = false,
            endTimeMs = endMs,
            sessionToken = nextToken
        )
        state = nextState
        StartOrResumeTransition(
            previousToken = null,
            schedule = SchedulePlan(nextToken, endMs, nextState.preAlertAtMsOrNull()),
            snapshot = nextState.toPublicState()
        )
    }

    fun adjust(deltaSec: Int, stopIfZero: Boolean): AdjustTransition? = synchronized(lock) {
        if (!state.isRunning && !state.isPaused) {
            adjustIdleLocked(deltaSec, stopIfZero)
        } else {
            adjustActiveLocked(deltaSec)
        }
    }

    private fun adjustIdleLocked(deltaSec: Int, stopIfZero: Boolean): AdjustTransition? {
        if (deltaSec <= 0) {
            return if (stopIfZero) {
                AdjustTransition(
                    previousToken = null,
                    schedule = null,
                    snapshot = RestTimerState(finishedEventId = state.finishedEventId),
                    shouldCancelNow = true
                )
            } else {
                null
            }
        }
        val nextToken = state.sessionToken + 1
        val endMs = clockMs() + deltaSec * 1000L
        val nextState = state.copy(
            isRunning = true,
            isPaused = false,
            remainingSec = deltaSec,
            totalSec = deltaSec,
            endTimeMs = endMs,
            sessionToken = nextToken,
            preAlertEligible = deltaSec >= PRE_ALERT_MIN_DURATION_SEC,
            preAlertFired = false
        )
        state = nextState
        return AdjustTransition(
            previousToken = null,
            schedule = SchedulePlan(nextToken, endMs, nextState.preAlertAtMsOrNull()),
            snapshot = nextState.toPublicState()
        )
    }

    private fun adjustActiveLocked(deltaSec: Int): AdjustTransition {
        val currentRem = if (state.isRunning) {
            max(0, ceil((state.endTimeMs - clockMs()) / 1000.0).toInt())
        } else {
            state.remainingSec
        }
        val rem = max(0, currentRem + deltaSec)
        val total = max(state.totalSec, rem)
        val rearmPreAlert = rem >= PRE_ALERT_MIN_DURATION_SEC
        val preAlertEligible = if (rearmPreAlert) true else state.preAlertEligible
        val preAlertFired = if (rearmPreAlert) false else state.preAlertFired

        if (rem <= 0) {
            return AdjustTransition(
                previousToken = state.sessionToken,
                schedule = null,
                snapshot = RestTimerState(finishedEventId = state.finishedEventId),
                shouldCancelNow = true
            )
        }

        if (state.isRunning) {
            val previousToken = state.sessionToken
            val nextToken = previousToken + 1
            val endMs = clockMs() + rem * 1000L
            val nextState = state.copy(
                remainingSec = rem,
                totalSec = total,
                endTimeMs = endMs,
                sessionToken = nextToken,
                preAlertEligible = preAlertEligible,
                preAlertFired = preAlertFired
            )
            state = nextState
            return AdjustTransition(
                previousToken = previousToken,
                schedule = SchedulePlan(nextToken, endMs, nextState.preAlertAtMsOrNull()),
                snapshot = nextState.toPublicState()
            )
        }

        val nextState = state.copy(
            remainingSec = rem,
            totalSec = total,
            endTimeMs = 0L,
            preAlertEligible = preAlertEligible,
            preAlertFired = preAlertFired
        )
        state = nextState
        return AdjustTransition(
            previousToken = null,
            schedule = null,
            snapshot = nextState.toPublicState()
        )
    }

    fun stop(): CancelTransition = synchronized(lock) {
        val previousToken = state.sessionToken
        val nextState = InternalTimerState(
            sessionToken = previousToken + 1,
            finishedEventId = state.finishedEventId
        )
        state = nextState
        CancelTransition(previousToken = previousToken, snapshot = nextState.toPublicState())
    }

    fun onTick(token: Long): TickTransition? = synchronized(lock) {
        if (!state.isRunning || token != state.sessionToken) return@synchronized null
        val diff = state.endTimeMs - clockMs()
        val rem = max(0, ceil(diff / 1000.0).toInt())
        if (rem <= 0) {
            return@synchronized TickTransition(snapshot = state.toPublicState(remainingOverride = 0), expiredToken = token)
        }
        val firePreAlert = state.preAlertEligible && !state.preAlertFired && rem in 1..PRE_ALERT_THRESHOLD_SEC
        val nextState = state.copy(
            remainingSec = rem,
            preAlertFired = state.preAlertFired || firePreAlert
        )
        state = nextState
        TickTransition(snapshot = nextState.toPublicState(), shouldFirePreAlert = firePreAlert)
    }

    fun refreshFromClock(): RefreshTransition = synchronized(lock) {
        if (!state.isRunning || state.endTimeMs <= 0L) {
            return@synchronized RefreshTransition()
        }
        val diff = state.endTimeMs - clockMs()
        if (diff <= 0L) {
            return@synchronized RefreshTransition(expiredToken = state.sessionToken)
        }
        val rem = max(1, ceil(diff / 1000.0).toInt())
        val firePreAlert = state.preAlertEligible && !state.preAlertFired && rem in 1..PRE_ALERT_THRESHOLD_SEC
        val nextState = state.copy(
            remainingSec = rem,
            preAlertFired = state.preAlertFired || firePreAlert
        )
        state = nextState
        RefreshTransition(snapshot = nextState.toPublicState(), shouldFirePreAlert = firePreAlert)
    }

    fun consumePreAlertAlarm(token: Long): Boolean = synchronized(lock) {
        if (!state.isRunning || token != state.sessionToken || !state.preAlertEligible || state.preAlertFired) {
            return@synchronized false
        }
        if (state.endTimeMs - clockMs() <= 0L) {
            return@synchronized false
        }
        state = state.copy(preAlertFired = true)
        true
    }

    fun completeTimer(token: Long): FinishTransition? = synchronized(lock) {
        if (!state.isRunning || token != state.sessionToken) return@synchronized null
        val previousToken = state.sessionToken
        val nextState = InternalTimerState(
            sessionToken = previousToken + 1,
            finishedEventId = state.finishedEventId + 1
        )
        state = nextState
        FinishTransition(previousToken = previousToken, snapshot = nextState.toPublicState())
    }

    fun seedRunningStateForTest(durationSec: Int): RestTimerState = synchronized(lock) {
        val nextToken = state.sessionToken + 1
        val endMs = clockMs() + durationSec * 1000L
        val nextState = state.copy(
            isRunning = true,
            isPaused = false,
            remainingSec = durationSec,
            totalSec = durationSec,
            endTimeMs = endMs,
            sessionToken = nextToken,
            preAlertEligible = durationSec >= PRE_ALERT_MIN_DURATION_SEC,
            preAlertFired = false
        )
        state = nextState
        nextState.toPublicState()
    }

    fun resetForTest(): CancelTransition = stop()

    companion object {
        const val PRE_ALERT_THRESHOLD_SEC = 10
        const val PRE_ALERT_MIN_DURATION_SEC = 16
    }
}
