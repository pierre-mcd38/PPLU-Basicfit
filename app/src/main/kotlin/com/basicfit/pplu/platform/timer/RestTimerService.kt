package com.basicfit.pplu.platform.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.ceil
import kotlin.math.max

data class RestTimerState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val remainingSec: Int = 0,
    val totalSec: Int = 0,
    val endTimeMs: Long = 0L,
    val finishedEventId: Long = 0L
)

class RestTimerService : Service() {

    private var isForeground = false

    override fun onCreate() {
        super.onCreate()
        synchronized(LOCK) {
            sInstance = this
        }
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannels(this)
        val startedAsForeground = intent?.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false) == true

        when (intent?.action ?: ACTION_STOP) {
            ACTION_START -> {
                val rawDuration = intent?.getIntExtra(EXTRA_DURATION_SEC, 120) ?: 120
                startTimer(if (rawDuration <= 0) 120 else rawDuration, startedAsForeground)
            }
            ACTION_PAUSE -> pauseTimer(startedAsForeground)
            ACTION_RESUME -> resumeTimer(startedAsForeground)
            ACTION_TOGGLE_PAUSE -> handleTogglePauseCommand(startedAsForeground)
            ACTION_ADJUST -> adjustTimer(intent?.getIntExtra(EXTRA_DELTA_SEC, 15) ?: 15, startedAsForeground)
            ACTION_SYNC_LIVE_NOTIFICATION -> syncLiveNotification(startedAsForeground)
            else -> stopTimer(startedAsForeground)
        }

        return START_NOT_STICKY
    }

    private fun handleTogglePauseCommand(startedAsForeground: Boolean) {
        val running: Boolean
        val paused: Boolean
        synchronized(LOCK) {
            running = sIsRunning
            paused = sIsPaused
        }
        when {
            running -> pauseTimer(startedAsForeground)
            paused -> resumeTimer(startedAsForeground)
            startedAsForeground && !isForeground -> dismissForegroundService()
        }
    }

    private fun syncLiveNotification(startedAsForeground: Boolean) {
        val liveEnabled = readAlertSettings(this).liveNotificationEnabled
        val activeSnapshot = currentActiveSnapshot()
        if (liveEnabled && activeSnapshot != null) {
            updateOrPromoteNotification(
                buildOngoingNotification(
                    this,
                    paused = activeSnapshot.isPaused,
                    remSec = activeSnapshot.remainingSec,
                    totalSec = activeSnapshot.totalSec
                )
            )
            return
        }
        if (startedAsForeground && !isForeground) {
            promoteToForeground(buildOngoingNotification(this, paused = false, remSec = 0, totalSec = 1))
        }
        dismissForegroundService()
    }

    private fun dismissForegroundService() {
        if (isForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        NotificationManagerCompat.from(this).cancel(ONGOING_NOTIF_ID)
        stopSelf()
    }

    private fun handleLiveVisibilityAfterStateChange(
        snapshot: RestTimerState,
        startedAsForeground: Boolean
    ) {
        if (readAlertSettings(this).liveNotificationEnabled) {
            updateOrPromoteNotification(
                buildOngoingNotification(
                    this,
                    paused = snapshot.isPaused,
                    remSec = snapshot.remainingSec,
                    totalSec = snapshot.totalSec
                )
            )
        } else {
            if (startedAsForeground && !isForeground) {
                promoteToForeground(buildOngoingNotification(this, paused = false, remSec = 0, totalSec = 1))
            }
            dismissForegroundService()
        }
    }

    override fun onDestroy() {
        synchronized(LOCK) {
            if (sInstance === this) {
                sInstance = null
            }
        }
        isForeground = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startTimer(durationSec: Int, startedAsForeground: Boolean) {
        val snapshot = startCore(applicationContext, durationSec)
        handleLiveVisibilityAfterStateChange(snapshot, startedAsForeground)
    }

    private fun pauseTimer(startedAsForeground: Boolean) {
        val snapshot = pauseCore(applicationContext)
        if (snapshot != null) {
            handleLiveVisibilityAfterStateChange(snapshot, startedAsForeground)
        } else if (startedAsForeground && !isForeground) {
            promoteToForeground(buildOngoingNotification(this, paused = false, remSec = 0, totalSec = 1))
            dismissForegroundService()
        }
    }

    private fun resumeTimer(startedAsForeground: Boolean) {
        val snapshot = resumeCore(applicationContext)
        if (snapshot != null) {
            handleLiveVisibilityAfterStateChange(snapshot, startedAsForeground)
        } else if (startedAsForeground && !isForeground) {
            promoteToForeground(buildOngoingNotification(this, paused = false, remSec = 0, totalSec = 1))
            dismissForegroundService()
        }
    }

    private fun adjustTimer(deltaSec: Int, startedAsForeground: Boolean) {
        val outcome = adjustCore(applicationContext, deltaSec, startedAsForeground) ?: return
        if (outcome.shouldCancelNow) {
            stopTimer(startedAsForeground)
            return
        }
        handleLiveVisibilityAfterStateChange(outcome.snapshot, startedAsForeground)
    }

    private fun stopTimer(startedAsForeground: Boolean) {
        if (startedAsForeground && !isForeground) {
            promoteToForeground(buildOngoingNotification(this, paused = false, remSec = 0, totalSec = 1))
        }
        stopCore(applicationContext)
        dismissForegroundService()
    }

    private fun promoteToForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                this,
                ONGOING_NOTIF_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            ServiceCompat.startForeground(this, ONGOING_NOTIF_ID, notification, 0)
        }
        isForeground = true
    }

    private fun updateOrPromoteNotification(notification: Notification) {
        if (!isForeground) {
            promoteToForeground(notification)
        } else {
            try {
                NotificationManagerCompat.from(this).notify(ONGOING_NOTIF_ID, notification)
            } catch (_: SecurityException) {
            }
        }
    }

    class AlarmReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            val token = intent?.getLongExtra(EXTRA_SESSION_TOKEN, -1L) ?: -1L
            if (token <= 0L) return
            val pendingResult = goAsync()
            val appCtx = context.applicationContext
            when (intent?.action) {
                ACTION_PRE_ALERT -> handlePreAlertAlarm(appCtx, token)
                else -> handleTimerFinished(appCtx, token)
            }
            if (pendingResult != null) {
                MAIN_HANDLER.postDelayed({ runCatching { pendingResult.finish() } }, 750L)
            }
        }
    }

    companion object {
        const val CHANNEL_LIVE = "pplu_rest_timer_live"
        const val CHANNEL_DONE_BANNER = "pplu_rest_timer_done_banner"
        const val CHANNEL_DONE_SILENT = "pplu_rest_timer_done_silent"

        const val PRE_ALERT_THRESHOLD_SEC = 10
        const val PRE_ALERT_MIN_DURATION_SEC = 16

        const val ONGOING_NOTIF_ID = 4201
        const val DONE_NOTIF_ID = 4202

        const val ACTION_START = "com.basicfit.pplu.kt.timer.START"
        const val ACTION_PAUSE = "com.basicfit.pplu.kt.timer.PAUSE"
        const val ACTION_RESUME = "com.basicfit.pplu.kt.timer.RESUME"
        const val ACTION_TOGGLE_PAUSE = "com.basicfit.pplu.kt.timer.TOGGLE_PAUSE"
        const val ACTION_ADJUST = "com.basicfit.pplu.kt.timer.ADJUST"
        const val ACTION_STOP = "com.basicfit.pplu.kt.timer.STOP"
        const val ACTION_FINISH = "com.basicfit.pplu.kt.timer.FINISH"
        const val ACTION_PRE_ALERT = "com.basicfit.pplu.kt.timer.PRE_ALERT"
        const val ACTION_SYNC_LIVE_NOTIFICATION = "com.basicfit.pplu.kt.timer.SYNC_LIVE_NOTIFICATION"

        const val EXTRA_DURATION_SEC = "durationSec"
        const val EXTRA_DELTA_SEC = "deltaSec"
        const val EXTRA_SESSION_TOKEN = "sessionToken"
        const val EXTRA_STARTED_AS_FOREGROUND = "startedAsForeground"

        internal var elapsedClockMs: () -> Long = { SystemClock.elapsedRealtime() }

        @VisibleForTesting
        internal fun seedRunningStateForTest(durationSec: Int = 90) {
            val snapshot: RestTimerState
            synchronized(LOCK) {
                sSessionToken++
                sTotalSec = durationSec
                sRemainingSec = durationSec
                sEndTimeMs = elapsedClockMs() + durationSec * 1000L
                sIsRunning = true
                sIsPaused = false
                sPreAlertEligible = durationSec >= PRE_ALERT_MIN_DURATION_SEC
                sPreAlertFired = false
                snapshot = RestTimerState(
                    isRunning = true,
                    isPaused = false,
                    remainingSec = durationSec,
                    totalSec = durationSec,
                    endTimeMs = sEndTimeMs,
                    finishedEventId = sFinishedEventId
                )
            }
            emitState(snapshot)
        }

        @VisibleForTesting
        internal fun resetStateForTest() {
            val snapshot: RestTimerState
            synchronized(LOCK) {
                sFinishRunnable?.let {
                    MAIN_HANDLER.removeCallbacks(it)
                    sFinishRunnable = null
                }
                sTickRunnable?.let {
                    MAIN_HANDLER.removeCallbacks(it)
                    sTickRunnable = null
                }
                sSessionToken++
                sIsRunning = false
                sIsPaused = false
                sRemainingSec = 0
                sTotalSec = 0
                sEndTimeMs = 0L
                sPreAlertEligible = false
                sPreAlertFired = false
                preAlertTriggerCountForTest = 0
                snapshot = RestTimerState(finishedEventId = sFinishedEventId)
            }
            emitState(snapshot)
        }

        private val LOCK = Any()
        private val MAIN_HANDLER = Handler(Looper.getMainLooper())

        private var sIsRunning = false
        private var sIsPaused = false
        private var sRemainingSec = 0
        private var sTotalSec = 0
        private var sEndTimeMs = 0L
        private var sSessionToken = 0L
        private var sFinishedEventId = 0L
        private var sPreAlertEligible = false
        private var sPreAlertFired = false
        private var sInstance: RestTimerService? = null
        private var sFinishRunnable: Runnable? = null
        private var sTickRunnable: Runnable? = null

        @VisibleForTesting
        internal var preAlertTriggerCountForTest = 0

        private val _state = MutableStateFlow(RestTimerState())
        val state: StateFlow<RestTimerState> = _state.asStateFlow()

        private data class AdjustOutcome(
            val snapshot: RestTimerState,
            val token: Long = 0L,
            val endMs: Long = 0L,
            val shouldCancelNow: Boolean = false
        )

        fun hasActiveServiceInstance(): Boolean = synchronized(LOCK) { sInstance?.isForeground == true }

        fun startInApp(context: Context, durationSec: Int) {
            val appCtx = context.applicationContext
            hideLiveNotification(appCtx)
            startCore(appCtx, if (durationSec <= 0) 120 else durationSec)
        }

        fun togglePauseInApp(context: Context) {
            val appCtx = context.applicationContext
            val running: Boolean
            val paused: Boolean
            synchronized(LOCK) {
                running = sIsRunning
                paused = sIsPaused
            }
            when {
                running -> pauseCore(appCtx)
                paused -> resumeCore(appCtx)
            }
        }

        fun adjustInApp(context: Context, deltaSec: Int) {
            val appCtx = context.applicationContext
            val outcome = adjustCore(appCtx, deltaSec, stopIfZero = false) ?: return
            if (outcome.shouldCancelNow) {
                stopInApp(appCtx)
            }
        }

        fun stopInApp(context: Context) {
            val appCtx = context.applicationContext
            stopCore(appCtx)
            hideLiveNotification(appCtx)
        }

        fun hideLiveNotification(context: Context) {
            val activeService = synchronized(LOCK) { sInstance }
            if (activeService != null) {
                if (activeService.isForeground) {
                    ServiceCompat.stopForeground(activeService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    activeService.isForeground = false
                }
                activeService.stopSelf()
            }
            NotificationManagerCompat.from(context.applicationContext).cancel(ONGOING_NOTIF_ID)
        }

        private fun currentActiveSnapshot(): RestTimerState? = synchronized(LOCK) {
            when {
                sIsRunning -> RestTimerState(
                    isRunning = true,
                    isPaused = false,
                    remainingSec = max(1, ceil((sEndTimeMs - elapsedClockMs()) / 1000.0).toInt()),
                    totalSec = sTotalSec,
                    endTimeMs = sEndTimeMs,
                    finishedEventId = sFinishedEventId
                )
                sIsPaused -> RestTimerState(
                    isRunning = false,
                    isPaused = true,
                    remainingSec = sRemainingSec,
                    totalSec = sTotalSec,
                    endTimeMs = 0L,
                    finishedEventId = sFinishedEventId
                )
                else -> null
            }
        }

        private fun startCore(appCtx: Context, durationSec: Int): RestTimerState {
            val snapshot: RestTimerState
            val token: Long
            val endMs: Long

            synchronized(LOCK) {
                cancelScheduledFinishLocked(appCtx)
                sSessionToken++
                token = sSessionToken
                sTotalSec = durationSec
                sRemainingSec = durationSec
                sEndTimeMs = elapsedClockMs() + durationSec * 1000L
                endMs = sEndTimeMs
                sIsRunning = true
                sIsPaused = false
                sPreAlertEligible = durationSec >= PRE_ALERT_MIN_DURATION_SEC
                sPreAlertFired = false
                snapshot = RestTimerState(
                    isRunning = true,
                    isPaused = false,
                    remainingSec = durationSec,
                    totalSec = durationSec,
                    endTimeMs = endMs,
                    finishedEventId = sFinishedEventId
                )
            }

            cancelDoneNotification(appCtx)
            scheduleFinish(appCtx, endMs, token)
            schedulePreAlertIfEligible(appCtx, endMs, token)
            scheduleUiTick(appCtx, token)
            emitState(snapshot)
            return snapshot
        }

        private fun pauseCore(appCtx: Context): RestTimerState? {
            val snapshot = synchronized(LOCK) {
                if (!sIsRunning) return@synchronized null
                val diff = sEndTimeMs - elapsedClockMs()
                val rem = max(1, ceil(diff / 1000.0).toInt())
                cancelScheduledFinishLocked(appCtx, resetPreAlertState = false)
                sSessionToken++
                sRemainingSec = rem
                sEndTimeMs = 0L
                sIsRunning = false
                sIsPaused = true
                RestTimerState(
                    isRunning = false,
                    isPaused = true,
                    remainingSec = rem,
                    totalSec = sTotalSec,
                    endTimeMs = 0L,
                    finishedEventId = sFinishedEventId
                )
            } ?: return null

            emitState(snapshot)
            return snapshot
        }

        private fun resumeCore(appCtx: Context): RestTimerState? {
            var token = 0L
            var endMs = 0L
            val snapshot = synchronized(LOCK) {
                if (!sIsPaused || sRemainingSec <= 0) return@synchronized null
                sSessionToken++
                token = sSessionToken
                sEndTimeMs = elapsedClockMs() + sRemainingSec * 1000L
                endMs = sEndTimeMs
                sIsRunning = true
                sIsPaused = false
                RestTimerState(
                    isRunning = true,
                    isPaused = false,
                    remainingSec = sRemainingSec,
                    totalSec = sTotalSec,
                    endTimeMs = endMs,
                    finishedEventId = sFinishedEventId
                )
            } ?: return null

            scheduleFinish(appCtx, endMs, token)
            schedulePreAlertIfEligible(appCtx, endMs, token)
            scheduleUiTick(appCtx, token)
            emitState(snapshot)
            return snapshot
        }

        private fun adjustCore(appCtx: Context, deltaSec: Int, stopIfZero: Boolean): AdjustOutcome? {
            val outcome = synchronized(LOCK) {
                if (!sIsRunning && !sIsPaused) {
                    adjustIdleLocked(deltaSec, stopIfZero)
                } else {
                    adjustActiveLocked(appCtx, deltaSec)
                }
            } ?: return null

            if (outcome.shouldCancelNow) return outcome

            val snapshot = outcome.snapshot
            if (snapshot.isRunning) {
                cancelDoneNotification(appCtx)
                scheduleFinish(appCtx, outcome.endMs, outcome.token)
                schedulePreAlertIfEligible(appCtx, outcome.endMs, outcome.token)
                scheduleUiTick(appCtx, outcome.token)
            }
            emitState(snapshot)
            return outcome
        }

        private fun adjustIdleLocked(deltaSec: Int, stopIfZero: Boolean): AdjustOutcome? {
            if (deltaSec <= 0) {
                return if (stopIfZero) {
                    AdjustOutcome(snapshot = RestTimerState(finishedEventId = sFinishedEventId), shouldCancelNow = true)
                } else {
                    null
                }
            }
            sTotalSec = deltaSec
            sRemainingSec = deltaSec
            sEndTimeMs = elapsedClockMs() + deltaSec * 1000L
            sIsRunning = true
            sIsPaused = false
            sPreAlertEligible = deltaSec >= PRE_ALERT_MIN_DURATION_SEC
            sPreAlertFired = false
            sSessionToken++
            return AdjustOutcome(
                snapshot = RestTimerState(
                    isRunning = true,
                    isPaused = false,
                    remainingSec = deltaSec,
                    totalSec = deltaSec,
                    endTimeMs = sEndTimeMs,
                    finishedEventId = sFinishedEventId
                ),
                token = sSessionToken,
                endMs = sEndTimeMs
            )
        }

        private fun adjustActiveLocked(appCtx: Context, deltaSec: Int): AdjustOutcome {
            val currentRem = if (sIsRunning) {
                max(0, ceil((sEndTimeMs - elapsedClockMs()) / 1000.0).toInt())
            } else {
                sRemainingSec
            }
            val rem = max(0, currentRem + deltaSec)
            sRemainingSec = rem
            if (rem > sTotalSec) sTotalSec = rem
            if (rem >= PRE_ALERT_MIN_DURATION_SEC) {
                sPreAlertEligible = true
                sPreAlertFired = false
            }

            if (rem <= 0) {
                return AdjustOutcome(snapshot = RestTimerState(finishedEventId = sFinishedEventId), shouldCancelNow = true)
            }
            if (sIsRunning) {
                cancelScheduledFinishLocked(appCtx, resetPreAlertState = false)
                sSessionToken++
                sEndTimeMs = elapsedClockMs() + rem * 1000L
                return AdjustOutcome(
                    snapshot = RestTimerState(
                        isRunning = true,
                        isPaused = false,
                        remainingSec = rem,
                        totalSec = sTotalSec,
                        endTimeMs = sEndTimeMs,
                        finishedEventId = sFinishedEventId
                    ),
                    token = sSessionToken,
                    endMs = sEndTimeMs
                )
            }
            return AdjustOutcome(
                snapshot = RestTimerState(
                    isRunning = false,
                    isPaused = true,
                    remainingSec = rem,
                    totalSec = sTotalSec,
                    endTimeMs = 0L,
                    finishedEventId = sFinishedEventId
                )
            )
        }

        private fun stopCore(appCtx: Context): RestTimerState {
            val snapshot: RestTimerState
            synchronized(LOCK) {
                cancelScheduledFinishLocked(appCtx)
                sSessionToken++
                sIsRunning = false
                sIsPaused = false
                sRemainingSec = 0
                sTotalSec = 0
                sEndTimeMs = 0L
                snapshot = RestTimerState(finishedEventId = sFinishedEventId)
            }
            emitState(snapshot)
            return snapshot
        }

        fun refreshSnapshotFromClock(context: Context? = null) {
            var expiredToken = -1L
            var expiredCtx: Context? = null
            var updatedState: RestTimerState? = null
            var shouldFirePreAlert = false
            synchronized(LOCK) {
                if (sIsRunning && sEndTimeMs > 0L) {
                    val diff = sEndTimeMs - elapsedClockMs()
                    if (diff <= 0L) {
                        expiredToken = sSessionToken
                        expiredCtx = context?.applicationContext ?: sInstance?.applicationContext
                    } else {
                        val rem = max(1, ceil(diff / 1000.0).toInt())
                        sRemainingSec = rem
                        if (sPreAlertEligible && !sPreAlertFired && rem in 1..PRE_ALERT_THRESHOLD_SEC) {
                            sPreAlertFired = true
                            shouldFirePreAlert = true
                        }
                        updatedState = RestTimerState(
                            isRunning = true,
                            isPaused = false,
                            remainingSec = rem,
                            totalSec = sTotalSec,
                            endTimeMs = sEndTimeMs,
                            finishedEventId = sFinishedEventId
                        )
                    }
                }
            }
            if (expiredToken > 0L) {
                val ctx = expiredCtx
                if (ctx != null) {
                    handleTimerFinished(ctx, expiredToken)
                } else {
                    finishWithoutContext(expiredToken)
                }
            } else {
                if (shouldFirePreAlert) {
                    val ctx = context?.applicationContext ?: sInstance?.applicationContext
                    if (ctx != null) {
                        triggerPreAlertIfEnabled(ctx)
                    }
                }
                updatedState?.let { emitState(it) }
            }
        }

        private fun finishWithoutContext(token: Long) {
            val nextFinishedId: Long
            synchronized(LOCK) {
                if (!sIsRunning || token != sSessionToken) return
                sFinishRunnable?.let {
                    MAIN_HANDLER.removeCallbacks(it)
                    sFinishRunnable = null
                }
                sTickRunnable?.let {
                    MAIN_HANDLER.removeCallbacks(it)
                    sTickRunnable = null
                }
                sSessionToken++
                sIsRunning = false
                sIsPaused = false
                sRemainingSec = 0
                sTotalSec = 0
                sEndTimeMs = 0L
                sFinishedEventId++
                nextFinishedId = sFinishedEventId
            }
            emitState(
                RestTimerState(
                    isRunning = false,
                    isPaused = false,
                    remainingSec = 0,
                    totalSec = 0,
                    endTimeMs = 0L,
                    finishedEventId = nextFinishedId
                )
            )
        }

        private fun emitState(newState: RestTimerState) {
            _state.value = newState
        }

        private fun scheduleFinish(context: Context, endTimeMs: Long, token: Long) {
            val delayMs = max(0L, endTimeMs - elapsedClockMs())
            val appCtx = context.applicationContext

            synchronized(LOCK) {
                sFinishRunnable?.let { MAIN_HANDLER.removeCallbacks(it) }
                val runnable = Runnable { handleTimerFinished(appCtx, token) }
                sFinishRunnable = runnable
                MAIN_HANDLER.postDelayed(runnable, delayMs)
            }

            scheduleExactOrInexactAlarm(context, endTimeMs, createAlarmPendingIntent(context, token))
        }

        private fun schedulePreAlertIfEligible(context: Context, endTimeMs: Long, token: Long) {
            val shouldSchedule: Boolean
            synchronized(LOCK) {
                shouldSchedule = sIsRunning && token == sSessionToken && sPreAlertEligible && !sPreAlertFired
            }
            if (!shouldSchedule) return
            val preAlertMs = endTimeMs - PRE_ALERT_THRESHOLD_SEC * 1000L
            if (preAlertMs <= elapsedClockMs()) return
            scheduleExactOrInexactAlarm(context, preAlertMs, createPreAlertAlarmPendingIntent(context, token))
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
            synchronized(LOCK) {
                sTickRunnable?.let { MAIN_HANDLER.removeCallbacks(it) }
                val tick = object : Runnable {
                    override fun run() {
                        val rem: Int
                        val tot: Int
                        val endMs: Long
                        val finishedId: Long
                        var shouldFirePreAlert = false
                        synchronized(LOCK) {
                            if (!sIsRunning || token != sSessionToken) return
                            val diff = sEndTimeMs - elapsedClockMs()
                            rem = max(0, ceil(diff / 1000.0).toInt())
                            sRemainingSec = rem
                            tot = sTotalSec
                            endMs = sEndTimeMs
                            finishedId = sFinishedEventId
                            if (sPreAlertEligible && !sPreAlertFired && rem in 1..PRE_ALERT_THRESHOLD_SEC) {
                                sPreAlertFired = true
                                shouldFirePreAlert = true
                            }
                        }

                        if (rem <= 0) {
                            handleTimerFinished(appCtx, token)
                            return
                        }

                        if (shouldFirePreAlert) {
                            triggerPreAlertIfEnabled(appCtx)
                        }

                        emitState(
                            RestTimerState(
                                isRunning = true,
                                isPaused = false,
                                remainingSec = rem,
                                totalSec = tot,
                                endTimeMs = endMs,
                                finishedEventId = finishedId
                            )
                        )

                        if (readAlertSettings(appCtx).liveNotificationEnabled) {
                            val notif = buildOngoingNotification(appCtx, paused = false, remSec = rem, totalSec = tot)
                            try {
                                NotificationManagerCompat.from(appCtx).notify(ONGOING_NOTIF_ID, notif)
                            } catch (_: SecurityException) {
                            }
                        }

                        synchronized(LOCK) {
                            if (sIsRunning && token == sSessionToken && sTickRunnable === this) {
                                MAIN_HANDLER.postDelayed(this, 1000L)
                            }
                        }
                    }
                }
                sTickRunnable = tick
                if (sIsRunning && token == sSessionToken) {
                    MAIN_HANDLER.postDelayed(tick, 1000L)
                }
            }
        }

        private fun cancelScheduledFinishLocked(context: Context, resetPreAlertState: Boolean = true) {
            sFinishRunnable?.let {
                MAIN_HANDLER.removeCallbacks(it)
                sFinishRunnable = null
            }
            sTickRunnable?.let {
                MAIN_HANDLER.removeCallbacks(it)
                sTickRunnable = null
            }
            if (resetPreAlertState) {
                sPreAlertEligible = false
                sPreAlertFired = false
            }
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            alarmManager.cancel(createAlarmPendingIntent(context, sSessionToken))
            alarmManager.cancel(createPreAlertAlarmPendingIntent(context, sSessionToken))
        }

        private fun handlePreAlertAlarm(context: Context, token: Long) {
            synchronized(LOCK) {
                if (!sIsRunning || token != sSessionToken || !sPreAlertEligible || sPreAlertFired) return
                val diff = sEndTimeMs - elapsedClockMs()
                if (diff <= 0L) return
                sPreAlertFired = true
            }
            triggerPreAlertIfEnabled(context)
        }

        private fun handleTimerFinished(context: Context, token: Long) {
            val activeService: RestTimerService?
            val nextFinishedId: Long
            synchronized(LOCK) {
                if (!sIsRunning || token != sSessionToken) return
                cancelScheduledFinishLocked(context)
                sSessionToken++
                sIsRunning = false
                sIsPaused = false
                sRemainingSec = 0
                sTotalSec = 0
                sEndTimeMs = 0L
                sFinishedEventId++
                nextFinishedId = sFinishedEventId
                activeService = sInstance
            }

            if (activeService != null) {
                if (activeService.isForeground) {
                    ServiceCompat.stopForeground(activeService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    activeService.isForeground = false
                }
                activeService.stopSelf()
            }
            NotificationManagerCompat.from(context).cancel(ONGOING_NOTIF_ID)

            ensureChannels(context)
            val alerts = readAlertSettings(context)
            TimerAlertPlayer.trigger(
                context = context,
                kind = TimerAlertKind.FINISHED,
                soundEnabled = alerts.soundEnabled,
                vibrationEnabled = alerts.vibrationEnabled
            )
            if (alerts.doneNotificationEnabled) {
                val doneNotif = buildDoneNotification(context, alerts)
                try {
                    NotificationManagerCompat.from(context).notify(DONE_NOTIF_ID, doneNotif)
                } catch (_: SecurityException) {
                }
            } else {
                cancelDoneNotification(context)
            }

            emitState(
                RestTimerState(
                    isRunning = false,
                    isPaused = false,
                    remainingSec = 0,
                    totalSec = 0,
                    endTimeMs = 0L,
                    finishedEventId = nextFinishedId
                )
            )
        }

        fun cancelDoneNotification(context: Context) = RestTimerNotifications.cancelDoneNotification(context)

        fun ensureChannels(context: Context) = RestTimerNotifications.ensureChannels(context)

        fun saveAlertSettings(context: Context, settings: TimerAlertSettings) =
            RestTimerNotifications.saveAlertSettings(context, settings)

        fun readAlertSettings(context: Context): TimerAlertSettings =
            RestTimerNotifications.readAlertSettings(context)

        fun resolveDoneChannelId(soundEnabled: Boolean, vibrationEnabled: Boolean): String =
            RestTimerNotifications.resolveDoneChannelId(soundEnabled, vibrationEnabled)

        private fun triggerPreAlertIfEnabled(context: Context) {
            val alerts = readAlertSettings(context)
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

        private fun buildOngoingNotification(
            context: Context,
            paused: Boolean,
            remSec: Int,
            totalSec: Int
        ): Notification = RestTimerNotifications.buildOngoingNotification(context, paused, remSec, totalSec)

        private fun buildDoneNotification(
            context: Context,
            alerts: TimerAlertSettings
        ): Notification = RestTimerNotifications.buildDoneNotification(context, alerts)

        private fun createAlarmPendingIntent(context: Context, token: Long): PendingIntent =
            RestTimerNotifications.createAlarmPendingIntent(context, token)

        private fun createPreAlertAlarmPendingIntent(context: Context, token: Long): PendingIntent =
            RestTimerNotifications.createPreAlertAlarmPendingIntent(context, token)

        fun formatMMSS(totalSeconds: Int): String = RestTimerNotifications.formatMMSS(totalSeconds)
    }
}
