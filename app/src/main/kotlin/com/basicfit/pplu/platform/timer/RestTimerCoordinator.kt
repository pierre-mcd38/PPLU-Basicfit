package com.basicfit.pplu.platform.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

/**
 * Coordinateur Android du chronomètre :
 * relie la machine à états pure ([RestTimerStateMachine]) aux alarmes, au ticker UI
 * et aux alertes sonores / visuelles.
 */
internal object RestTimerCoordinator {

    private val handlerLock = Any()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val machine = RestTimerStateMachine { SystemClock.elapsedRealtime() }
    private val _state = MutableStateFlow(RestTimerState())

    val state: StateFlow<RestTimerState> = _state.asStateFlow()

    var elapsedClockMs: () -> Long = { SystemClock.elapsedRealtime() }
        set(value) {
            field = value
            machine.setClock(value)
        }

    var preAlertTriggerCountForTest: Int = 0

    private var finishRunnable: Runnable? = null
    private var tickRunnable: Runnable? = null

    fun isRunning(): Boolean = machine.isRunning()

    fun isPaused(): Boolean = machine.isPaused()

    fun currentActiveSnapshot(): RestTimerState? = machine.currentActiveSnapshot()

    fun startCore(appCtx: Context, durationSec: Int): RestTimerState {
        val transition = machine.start(durationSec)
        transition.previousToken?.let { cancelScheduledCallbacksAndAlarms(appCtx, it) }
        RestTimerNotifications.cancelDoneNotification(appCtx)
        schedulePlan(appCtx, transition.schedule)
        emitState(transition.snapshot)
        return transition.snapshot
    }

    fun pauseCore(appCtx: Context): RestTimerState? {
        val transition = machine.pause() ?: return null
        cancelScheduledCallbacksAndAlarms(appCtx, transition.previousToken)
        emitState(transition.snapshot)
        return transition.snapshot
    }

    fun resumeCore(appCtx: Context): RestTimerState? {
        val transition = machine.resume() ?: return null
        schedulePlan(appCtx, transition.schedule)
        emitState(transition.snapshot)
        return transition.snapshot
    }

    fun adjustCore(
        appCtx: Context,
        deltaSec: Int,
        stopIfZero: Boolean
    ): RestTimerStateMachine.AdjustTransition? {
        val transition = machine.adjust(deltaSec, stopIfZero) ?: return null
        if (transition.shouldCancelNow) return transition

        transition.previousToken?.let { cancelScheduledCallbacksAndAlarms(appCtx, it) }
        transition.schedule?.let { plan ->
            RestTimerNotifications.cancelDoneNotification(appCtx)
            schedulePlan(appCtx, plan)
        }
        emitState(transition.snapshot)
        return transition
    }

    fun stopCore(appCtx: Context): RestTimerState {
        val transition = machine.stop()
        cancelScheduledCallbacksAndAlarms(appCtx, transition.previousToken)
        emitState(transition.snapshot)
        return transition.snapshot
    }

    fun refreshSnapshotFromClock(context: Context? = null) {
        val transition = machine.refreshFromClock()
        val resolvedCtx = context?.applicationContext ?: RestTimerService.activeApplicationContext()
        val expiredToken = transition.expiredToken
        if (expiredToken != null) {
            if (resolvedCtx != null) {
                handleTimerFinished(resolvedCtx, expiredToken)
            } else {
                finishWithoutContext(expiredToken)
            }
            return
        }
        if (transition.shouldFirePreAlert && resolvedCtx != null) {
            triggerPreAlertIfEnabled(resolvedCtx)
        }
        transition.snapshot?.let(::emitState)
    }

    fun handlePreAlertAlarm(context: Context, token: Long) {
        if (machine.consumePreAlertAlarm(token)) {
            triggerPreAlertIfEnabled(context)
        }
    }

    fun handleTimerFinished(context: Context, token: Long) {
        val transition = machine.completeTimer(token) ?: return
        cancelScheduledCallbacksAndAlarms(context, transition.previousToken)
        RestTimerService.hideLiveNotification(context)

        RestTimerNotifications.ensureChannels(context)
        val alerts = RestTimerNotifications.readAlertSettings(context)
        TimerAlertPlayer.trigger(
            context = context,
            kind = TimerAlertKind.FINISHED,
            soundEnabled = alerts.soundEnabled,
            vibrationEnabled = alerts.vibrationEnabled
        )
        if (alerts.doneNotificationEnabled) {
            val doneNotif = RestTimerNotifications.buildDoneNotification(context, alerts)
            try {
                NotificationManagerCompat.from(context).notify(RestTimerService.DONE_NOTIF_ID, doneNotif)
            } catch (_: SecurityException) {
            }
        } else {
            RestTimerNotifications.cancelDoneNotification(context)
        }

        emitState(transition.snapshot)
    }

    fun postDelayedOnMain(delayMs: Long, action: () -> Unit) {
        mainHandler.postDelayed(action, delayMs)
    }

    fun seedRunningStateForTest(durationSec: Int) {
        emitState(machine.seedRunningStateForTest(durationSec))
    }

    fun resetStateForTest() {
        cancelRunnables()
        preAlertTriggerCountForTest = 0
        emitState(machine.resetForTest().snapshot)
    }

    private fun finishWithoutContext(token: Long) {
        val transition = machine.completeTimer(token) ?: return
        cancelRunnables()
        emitState(transition.snapshot)
    }

    private fun emitState(newState: RestTimerState) {
        _state.value = newState
    }

    private fun schedulePlan(context: Context, plan: RestTimerStateMachine.SchedulePlan) {
        scheduleFinish(context, plan.endTimeMs, plan.token)
        plan.preAlertAtMs?.let { preAlertMs ->
            if (preAlertMs > machine.readClockMs()) {
                scheduleExactOrInexactAlarm(
                    context = context,
                    triggerAtMs = preAlertMs,
                    pendingIntent = RestTimerNotifications.createPreAlertAlarmPendingIntent(context, plan.token)
                )
            }
        }
        scheduleUiTick(context, plan.token)
    }

    private fun scheduleFinish(context: Context, endTimeMs: Long, token: Long) {
        val delayMs = max(0L, endTimeMs - machine.readClockMs())
        val appCtx = context.applicationContext
        synchronized(handlerLock) {
            finishRunnable?.let { mainHandler.removeCallbacks(it) }
            val runnable = Runnable { handleTimerFinished(appCtx, token) }
            finishRunnable = runnable
            mainHandler.postDelayed(runnable, delayMs)
        }
        scheduleExactOrInexactAlarm(
            context = context,
            triggerAtMs = endTimeMs,
            pendingIntent = RestTimerNotifications.createAlarmPendingIntent(context, token)
        )
    }

    private fun scheduleExactOrInexactAlarm(
        context: Context,
        triggerAtMs: Long,
        pendingIntent: PendingIntent
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtMs,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtMs,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtMs,
                    pendingIntent
                )
            } catch (_: SecurityException) {
            }
        }
    }

    private fun scheduleUiTick(context: Context, token: Long) {
        val appCtx = context.applicationContext
        synchronized(handlerLock) {
            tickRunnable?.let { mainHandler.removeCallbacks(it) }
            val tick = object : Runnable {
                override fun run() {
                    val transition = machine.onTick(token) ?: return
                    val expiredToken = transition.expiredToken
                    if (expiredToken != null) {
                        handleTimerFinished(appCtx, expiredToken)
                        return
                    }
                    if (transition.shouldFirePreAlert) {
                        triggerPreAlertIfEnabled(appCtx)
                    }
                    emitState(transition.snapshot)
                    if (RestTimerNotifications.readAlertSettings(appCtx).liveNotificationEnabled) {
                        val notif = RestTimerNotifications.buildOngoingNotification(
                            context = appCtx,
                            paused = false,
                            remSec = transition.snapshot.remainingSec,
                            totalSec = transition.snapshot.totalSec
                        )
                        try {
                            NotificationManagerCompat.from(appCtx).notify(RestTimerService.ONGOING_NOTIF_ID, notif)
                        } catch (_: SecurityException) {
                        }
                    }
                    synchronized(handlerLock) {
                        if (machine.isRunning() && tickRunnable === this) {
                            mainHandler.postDelayed(this, 1000L)
                        }
                    }
                }
            }
            tickRunnable = tick
            if (machine.isRunning()) {
                mainHandler.postDelayed(tick, 1000L)
            }
        }
    }

    private fun cancelRunnables() {
        synchronized(handlerLock) {
            finishRunnable?.let {
                mainHandler.removeCallbacks(it)
                finishRunnable = null
            }
            tickRunnable?.let {
                mainHandler.removeCallbacks(it)
                tickRunnable = null
            }
        }
    }

    private fun cancelScheduledCallbacksAndAlarms(context: Context, token: Long) {
        cancelRunnables()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(RestTimerNotifications.createAlarmPendingIntent(context, token))
        alarmManager.cancel(RestTimerNotifications.createPreAlertAlarmPendingIntent(context, token))
    }

    private fun triggerPreAlertIfEnabled(context: Context) {
        val alerts = RestTimerNotifications.readAlertSettings(context)
        if (!alerts.preAlertEnabled) return
        if (!alerts.soundEnabled && !alerts.vibrationEnabled) return
        preAlertTriggerCountForTest++
        TimerAlertPlayer.trigger(
            context = context,
            kind = TimerAlertKind.PRE_ALERT,
            soundEnabled = alerts.soundEnabled,
            vibrationEnabled = alerts.vibrationEnabled
        )
    }
}
