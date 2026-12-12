package com.basicfit.pplu.platform.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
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
import androidx.annotation.ColorInt
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.R
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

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
                startTimer(if (rawDuration <= 0) 120 else rawDuration)
            }
            ACTION_PAUSE -> {
                pauseTimer()
                if (startedAsForeground && !isForeground) stopTimer(true)
            }
            ACTION_RESUME -> {
                resumeTimer()
                if (startedAsForeground && !isForeground) stopTimer(true)
            }
            ACTION_TOGGLE_PAUSE -> handleTogglePauseCommand(startedAsForeground)
            ACTION_ADJUST -> adjustTimer(intent?.getIntExtra(EXTRA_DELTA_SEC, 15) ?: 15, startedAsForeground)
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
            running -> pauseTimer()
            paused -> resumeTimer()
            startedAsForeground && !isForeground -> stopTimer(true)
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

    private fun startTimer(durationSec: Int) {
        val snapshot: RestTimerState
        val token: Long
        val endMs: Long

        synchronized(LOCK) {
            cancelScheduledFinishLocked(this)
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

        cancelDoneNotification(this)
        promoteToForeground(buildOngoingNotification(this, paused = false, remSec = durationSec, totalSec = durationSec))
        scheduleFinish(this, endMs, token)
        schedulePreAlertIfEligible(this, endMs, token)
        scheduleUiTick(this, token)
        emitState(snapshot)
    }

    private fun pauseTimer() {
        val snapshot: RestTimerState?
        synchronized(LOCK) {
            if (!sIsRunning) return
            val diff = sEndTimeMs - elapsedClockMs()
            val rem = max(1, ceil(diff / 1000.0).toInt())
            cancelScheduledFinishLocked(this, resetPreAlertState = false)
            sSessionToken++
            sRemainingSec = rem
            sEndTimeMs = 0L
            sIsRunning = false
            sIsPaused = true
            snapshot = RestTimerState(
                isRunning = false,
                isPaused = true,
                remainingSec = rem,
                totalSec = sTotalSec,
                endTimeMs = 0L,
                finishedEventId = sFinishedEventId
            )
        }

        if (snapshot != null) {
            updateOrPromoteNotification(
                buildOngoingNotification(this, paused = true, remSec = snapshot.remainingSec, totalSec = snapshot.totalSec)
            )
            emitState(snapshot)
        }
    }

    private fun resumeTimer() {
        val snapshot: RestTimerState?
        val token: Long
        val endMs: Long

        synchronized(LOCK) {
            if (!sIsPaused || sRemainingSec <= 0) return
            sSessionToken++
            token = sSessionToken
            sEndTimeMs = elapsedClockMs() + sRemainingSec * 1000L
            endMs = sEndTimeMs
            sIsRunning = true
            sIsPaused = false
            snapshot = RestTimerState(
                isRunning = true,
                isPaused = false,
                remainingSec = sRemainingSec,
                totalSec = sTotalSec,
                endTimeMs = endMs,
                finishedEventId = sFinishedEventId
            )
        }

        if (snapshot != null) {
            updateOrPromoteNotification(
                buildOngoingNotification(this, paused = false, remSec = snapshot.remainingSec, totalSec = snapshot.totalSec)
            )
            scheduleFinish(this, endMs, token)
            schedulePreAlertIfEligible(this, endMs, token)
            scheduleUiTick(this, token)
            emitState(snapshot)
        }
    }

    private data class AdjustTimerOutcome(
        val snapshot: RestTimerState,
        val token: Long = 0L,
        val endMs: Long = 0L,
        val shouldCancelNow: Boolean = false
    )

    private fun adjustTimer(deltaSec: Int, startedAsForeground: Boolean) {
        val outcome = synchronized(LOCK) {
            if (!sIsRunning && !sIsPaused) {
                adjustIdleTimerLocked(deltaSec, startedAsForeground)
            } else {
                adjustActiveTimerLocked(deltaSec)
            }
        } ?: return

        if (outcome.shouldCancelNow) {
            stopTimer(startedAsForeground)
            return
        }

        applyAdjustedTimerState(outcome)
    }

    private fun adjustIdleTimerLocked(deltaSec: Int, startedAsForeground: Boolean): AdjustTimerOutcome? {
        if (deltaSec <= 0) {
            return if (startedAsForeground) {
                AdjustTimerOutcome(snapshot = RestTimerState(finishedEventId = sFinishedEventId), shouldCancelNow = true)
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
        return AdjustTimerOutcome(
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

    private fun adjustActiveTimerLocked(deltaSec: Int): AdjustTimerOutcome {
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
            return AdjustTimerOutcome(snapshot = RestTimerState(finishedEventId = sFinishedEventId), shouldCancelNow = true)
        }
        if (sIsRunning) {
            cancelScheduledFinishLocked(this, resetPreAlertState = false)
            sSessionToken++
            sEndTimeMs = elapsedClockMs() + rem * 1000L
            return AdjustTimerOutcome(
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
        return AdjustTimerOutcome(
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

    private fun applyAdjustedTimerState(outcome: AdjustTimerOutcome) {
        val snapshot = outcome.snapshot
        if (snapshot.isRunning) {
            cancelDoneNotification(this)
            updateOrPromoteNotification(
                buildOngoingNotification(this, paused = false, remSec = snapshot.remainingSec, totalSec = snapshot.totalSec)
            )
            scheduleFinish(this, outcome.endMs, outcome.token)
            schedulePreAlertIfEligible(this, outcome.endMs, outcome.token)
            scheduleUiTick(this, outcome.token)
        } else {
            updateOrPromoteNotification(
                buildOngoingNotification(this, paused = true, remSec = snapshot.remainingSec, totalSec = snapshot.totalSec)
            )
        }
        emitState(snapshot)
    }

    private fun stopTimer(startedAsForeground: Boolean) {
        if (startedAsForeground && !isForeground) {
            promoteToForeground(buildOngoingNotification(this, paused = false, remSec = 0, totalSec = 1))
        }
        val snapshot: RestTimerState
        synchronized(LOCK) {
            cancelScheduledFinishLocked(this)
            sSessionToken++
            sIsRunning = false
            sIsPaused = false
            sRemainingSec = 0
            sTotalSec = 0
            sEndTimeMs = 0L
            snapshot = RestTimerState(finishedEventId = sFinishedEventId)
        }

        if (isForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        NotificationManagerCompat.from(this).cancel(ONGOING_NOTIF_ID)
        emitState(snapshot)
        stopSelf()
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
        private val LEGACY_DONE_CHANNELS = listOf(
            "pplu_rest_timer_done",
            "pplu_rest_timer_done_vibrate",
            "pplu_rest_timer_done_sound"
        )

        const val PRE_ALERT_THRESHOLD_SEC = 10
        const val PRE_ALERT_MIN_DURATION_SEC = 16

        private const val ALERT_PREFS_NAME = "pplu_timer_alert_prefs"
        private const val KEY_ALERT_SOUND = "sound_enabled"
        private const val KEY_ALERT_VIBRATION = "vibration_enabled"
        private const val KEY_ALERT_PRE = "pre_alert_enabled"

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

        const val EXTRA_DURATION_SEC = "durationSec"
        const val EXTRA_DELTA_SEC = "deltaSec"
        const val EXTRA_SESSION_TOKEN = "sessionToken"
        const val EXTRA_STARTED_AS_FOREGROUND = "startedAsForeground"

        private const val REQ_OPEN_APP = 100
        private const val REQ_ACTION_PAUSE = 101
        private const val REQ_ACTION_STOP = 103
        private const val REQ_ALARM = 104
        private const val REQ_ALARM_PRE_ALERT = 105

        @ColorInt
        private const val COLOR_PRIMARY = 0xFF7C6CF6.toInt()
        @ColorInt
        private const val COLOR_PAUSED = 0xFFF59E0B.toInt()
        @ColorInt
        private const val COLOR_DONE = 0xFF22C58B.toInt()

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

                        val notif = buildOngoingNotification(appCtx, paused = false, remSec = rem, totalSec = tot)
                        try {
                            NotificationManagerCompat.from(appCtx).notify(ONGOING_NOTIF_ID, notif)
                        } catch (_: SecurityException) {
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
            val doneNotif = buildDoneNotification(context, alerts)
            try {
                NotificationManagerCompat.from(context).notify(DONE_NOTIF_ID, doneNotif)
            } catch (_: SecurityException) {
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

        private fun cancelDoneNotification(context: Context) {
            NotificationManagerCompat.from(context).cancel(DONE_NOTIF_ID)
        }

        fun ensureChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return

            LEGACY_DONE_CHANNELS.forEach { legacyId ->
                runCatching { nm.deleteNotificationChannel(legacyId) }
            }

            if (nm.getNotificationChannel(CHANNEL_LIVE) == null) {
                val liveChannel = NotificationChannel(
                    CHANNEL_LIVE,
                    "Chrono de repos (En direct)",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Affichage du compte à rebours en cours sur l'écran verrouillé et la Now Bar"
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(liveChannel)
            }

            ensureDoneChannels(nm)
        }

        private fun ensureDoneChannels(nm: NotificationManager) {
            if (nm.getNotificationChannel(CHANNEL_DONE_BANNER) == null) {
                val bannerChannel = NotificationChannel(
                    CHANNEL_DONE_BANNER,
                    "Fin du temps de repos",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Bannière visuelle de fin de repos (son et vibration gérés directement par l'app)"
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(bannerChannel)
            }

            if (nm.getNotificationChannel(CHANNEL_DONE_SILENT) == null) {
                val silentChannel = NotificationChannel(
                    CHANNEL_DONE_SILENT,
                    "Fin du temps de repos (Silencieux)",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notification visuelle discrète sans son ni vibration"
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(silentChannel)
            }
        }

        fun saveAlertSettings(context: Context, settings: TimerAlertSettings) {
            context.applicationContext
                .getSharedPreferences(ALERT_PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ALERT_SOUND, settings.soundEnabled)
                .putBoolean(KEY_ALERT_VIBRATION, settings.vibrationEnabled)
                .putBoolean(KEY_ALERT_PRE, settings.preAlertEnabled)
                .apply()
        }

        fun readAlertSettings(context: Context): TimerAlertSettings {
            val prefs = context.applicationContext
                .getSharedPreferences(ALERT_PREFS_NAME, Context.MODE_PRIVATE)
            return TimerAlertSettings(
                soundEnabled = prefs.getBoolean(KEY_ALERT_SOUND, true),
                vibrationEnabled = prefs.getBoolean(KEY_ALERT_VIBRATION, true),
                preAlertEnabled = prefs.getBoolean(KEY_ALERT_PRE, false)
            )
        }

        fun resolveDoneChannelId(soundEnabled: Boolean, vibrationEnabled: Boolean): String =
            if (soundEnabled || vibrationEnabled) CHANNEL_DONE_BANNER else CHANNEL_DONE_SILENT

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
        ): Notification {
            val formatted = formatMMSS(remSec)
            val safeTotal = max(1, totalSec)
            val safeRem = max(0, min(safeTotal, remSec))
            val barColor = if (paused) COLOR_PAUSED else COLOR_PRIMARY

            val progressStyle = NotificationCompat.ProgressStyle()
                .setStyledByProgress(true)
                .setProgress(safeRem)
                .addProgressSegment(
                    NotificationCompat.ProgressStyle.Segment(safeTotal).setColor(barColor)
                )

            val builder = NotificationCompat.Builder(context, CHANNEL_LIVE)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setColor(COLOR_PRIMARY)
                .setContentTitle(if (paused) "Repos en pause" else "Temps de repos")
                .setContentText(formatted)
                .setShortCriticalText(formatted)
                .setShowWhen(false)
                .setUsesChronometer(false)
                .setStyle(progressStyle)
                .setOngoing(true)
                .setRequestPromotedOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(createOpenAppIntent(context))

            val pauseIcon = if (paused) R.drawable.ic_notif_play else R.drawable.ic_notif_pause
            val pauseLabel = if (paused) "Reprendre" else "Pause"
            builder.addAction(
                pauseIcon,
                pauseLabel,
                createServiceActionIntent(context, ACTION_TOGGLE_PAUSE, REQ_ACTION_PAUSE)
            )
            builder.addAction(
                R.drawable.ic_notif_stop,
                "Arrêter",
                createServiceActionIntent(context, ACTION_STOP, REQ_ACTION_STOP)
            )

            return builder.build()
        }

        private fun buildDoneNotification(
            context: Context,
            alerts: TimerAlertSettings
        ): Notification {
            val channelId = resolveDoneChannelId(alerts.soundEnabled, alerts.vibrationEnabled)
            val isSilent = !alerts.soundEnabled && !alerts.vibrationEnabled
            return NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setColor(COLOR_DONE)
                .setContentTitle("Temps de repos terminé")
                .setContentText("Prêt pour la série suivante")
                .setPriority(if (isSilent) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
                .setCategory(if (isSilent) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setSilent(true)
                .setAutoCancel(true)
                .setContentIntent(createOpenAppIntent(context))
                .build()
        }

        private fun createOpenAppIntent(context: Context): PendingIntent {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                REQ_OPEN_APP,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createServiceActionIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, RestTimerService::class.java).apply {
                this.action = action
            }
            return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createAlarmPendingIntent(context: Context, token: Long): PendingIntent {
            val alarmIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_FINISH
                putExtra(EXTRA_SESSION_TOKEN, token)
            }
            return PendingIntent.getBroadcast(
                context,
                REQ_ALARM,
                alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun createPreAlertAlarmPendingIntent(context: Context, token: Long): PendingIntent {
            val alarmIntent = Intent(context, AlarmReceiver::class.java).apply {
                action = ACTION_PRE_ALERT
                putExtra(EXTRA_SESSION_TOKEN, token)
            }
            return PendingIntent.getBroadcast(
                context,
                REQ_ALARM_PRE_ALERT,
                alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun formatMMSS(totalSeconds: Int): String {
            val safe = max(0, totalSeconds)
            val m = safe / 60
            val s = safe % 60
            return String.format(Locale.US, "%02d:%02d", m, s)
        }
    }
}
