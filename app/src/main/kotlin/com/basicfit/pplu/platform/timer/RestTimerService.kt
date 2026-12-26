package com.basicfit.pplu.platform.timer

import android.app.Notification
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.annotation.VisibleForTesting
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import kotlinx.coroutines.flow.StateFlow

/**
 * Service Android gérant le cycle de vie foreground / notification en direct (Now Bar)
 * et le récepteur d'alarmes. La logique métier du chronomètre réside dans
 * [RestTimerStateMachine] et [RestTimerCoordinator].
 */
class RestTimerService : Service() {

    private var isForeground = false

    override fun onCreate() {
        super.onCreate()
        synchronized(SERVICE_LOCK) {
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

    override fun onDestroy() {
        synchronized(SERVICE_LOCK) {
            if (sInstance === this) {
                sInstance = null
            }
        }
        isForeground = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleTogglePauseCommand(startedAsForeground: Boolean) {
        when {
            RestTimerCoordinator.isRunning() -> pauseTimer(startedAsForeground)
            RestTimerCoordinator.isPaused() -> resumeTimer(startedAsForeground)
            startedAsForeground && !isForeground -> dismissForegroundService()
        }
    }

    private fun syncLiveNotification(startedAsForeground: Boolean) {
        val liveEnabled = readAlertSettings(this).liveNotificationEnabled
        val activeSnapshot = RestTimerCoordinator.currentActiveSnapshot()
        if (liveEnabled && activeSnapshot != null) {
            updateOrPromoteNotification(
                RestTimerNotifications.buildOngoingNotification(
                    context = this,
                    paused = activeSnapshot.isPaused,
                    remSec = activeSnapshot.remainingSec,
                    totalSec = activeSnapshot.totalSec
                )
            )
            return
        }
        if (startedAsForeground && !isForeground) {
            promoteToForeground(RestTimerNotifications.buildOngoingNotification(this, false, 0, 1))
        }
        dismissForegroundService()
    }

    private fun startTimer(durationSec: Int, startedAsForeground: Boolean) {
        val snapshot = RestTimerCoordinator.startCore(applicationContext, durationSec)
        handleLiveVisibilityAfterStateChange(snapshot, startedAsForeground)
    }

    private fun pauseTimer(startedAsForeground: Boolean) {
        val snapshot = RestTimerCoordinator.pauseCore(applicationContext)
        if (snapshot != null) {
            handleLiveVisibilityAfterStateChange(snapshot, startedAsForeground)
        } else if (startedAsForeground && !isForeground) {
            promoteToForeground(RestTimerNotifications.buildOngoingNotification(this, false, 0, 1))
            dismissForegroundService()
        }
    }

    private fun resumeTimer(startedAsForeground: Boolean) {
        val snapshot = RestTimerCoordinator.resumeCore(applicationContext)
        if (snapshot != null) {
            handleLiveVisibilityAfterStateChange(snapshot, startedAsForeground)
        } else if (startedAsForeground && !isForeground) {
            promoteToForeground(RestTimerNotifications.buildOngoingNotification(this, false, 0, 1))
            dismissForegroundService()
        }
    }

    private fun adjustTimer(deltaSec: Int, startedAsForeground: Boolean) {
        val outcome = RestTimerCoordinator.adjustCore(applicationContext, deltaSec, startedAsForeground) ?: return
        if (outcome.shouldCancelNow) {
            stopTimer(startedAsForeground)
            return
        }
        handleLiveVisibilityAfterStateChange(outcome.snapshot, startedAsForeground)
    }

    private fun stopTimer(startedAsForeground: Boolean) {
        if (startedAsForeground && !isForeground) {
            promoteToForeground(RestTimerNotifications.buildOngoingNotification(this, false, 0, 1))
        }
        RestTimerCoordinator.stopCore(applicationContext)
        dismissForegroundService()
    }

    private fun handleLiveVisibilityAfterStateChange(
        snapshot: RestTimerState,
        startedAsForeground: Boolean
    ) {
        if (readAlertSettings(this).liveNotificationEnabled) {
            updateOrPromoteNotification(
                RestTimerNotifications.buildOngoingNotification(
                    context = this,
                    paused = snapshot.isPaused,
                    remSec = snapshot.remainingSec,
                    totalSec = snapshot.totalSec
                )
            )
        } else {
            if (startedAsForeground && !isForeground) {
                promoteToForeground(RestTimerNotifications.buildOngoingNotification(this, false, 0, 1))
            }
            dismissForegroundService()
        }
    }

    private fun dismissForegroundService() {
        if (isForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForeground = false
        }
        NotificationManagerCompat.from(this).cancel(ONGOING_NOTIF_ID)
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
                ACTION_PRE_ALERT -> RestTimerCoordinator.handlePreAlertAlarm(appCtx, token)
                else -> RestTimerCoordinator.handleTimerFinished(appCtx, token)
            }
            if (pendingResult != null) {
                RestTimerCoordinator.postDelayedOnMain(750L) {
                    runCatching { pendingResult.finish() }
                }
            }
        }
    }

    companion object {
        const val CHANNEL_LIVE = "pplu_rest_timer_live"
        const val CHANNEL_DONE_BANNER = "pplu_rest_timer_done_banner"
        const val CHANNEL_DONE_SILENT = "pplu_rest_timer_done_silent"

        const val PRE_ALERT_THRESHOLD_SEC = RestTimerStateMachine.PRE_ALERT_THRESHOLD_SEC
        const val PRE_ALERT_MIN_DURATION_SEC = RestTimerStateMachine.PRE_ALERT_MIN_DURATION_SEC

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

        private val SERVICE_LOCK = Any()
        private var sInstance: RestTimerService? = null

        val state: StateFlow<RestTimerState>
            get() = RestTimerCoordinator.state

        internal var elapsedClockMs: () -> Long
            get() = RestTimerCoordinator.elapsedClockMs
            set(value) {
                RestTimerCoordinator.elapsedClockMs = value
            }

        @VisibleForTesting
        internal var preAlertTriggerCountForTest: Int
            get() = RestTimerCoordinator.preAlertTriggerCountForTest
            set(value) {
                RestTimerCoordinator.preAlertTriggerCountForTest = value
            }

        internal fun activeApplicationContext(): Context? =
            synchronized(SERVICE_LOCK) { sInstance?.applicationContext }

        @VisibleForTesting
        internal fun seedRunningStateForTest(durationSec: Int = 90) =
            RestTimerCoordinator.seedRunningStateForTest(durationSec)

        @VisibleForTesting
        internal fun resetStateForTest() =
            RestTimerCoordinator.resetStateForTest()

        fun hasActiveServiceInstance(): Boolean =
            synchronized(SERVICE_LOCK) { sInstance?.isForeground == true }

        fun startInApp(context: Context, durationSec: Int) {
            val appCtx = context.applicationContext
            hideLiveNotification(appCtx)
            RestTimerCoordinator.startCore(appCtx, if (durationSec <= 0) 120 else durationSec)
        }

        fun togglePauseInApp(context: Context) {
            val appCtx = context.applicationContext
            when {
                RestTimerCoordinator.isRunning() -> RestTimerCoordinator.pauseCore(appCtx)
                RestTimerCoordinator.isPaused() -> RestTimerCoordinator.resumeCore(appCtx)
            }
        }

        fun adjustInApp(context: Context, deltaSec: Int) {
            val appCtx = context.applicationContext
            val outcome = RestTimerCoordinator.adjustCore(appCtx, deltaSec, stopIfZero = false) ?: return
            if (outcome.shouldCancelNow) {
                stopInApp(appCtx)
            }
        }

        fun stopInApp(context: Context) {
            val appCtx = context.applicationContext
            RestTimerCoordinator.stopCore(appCtx)
            hideLiveNotification(appCtx)
        }

        fun hideLiveNotification(context: Context) {
            val activeService = synchronized(SERVICE_LOCK) { sInstance }
            if (activeService != null) {
                if (activeService.isForeground) {
                    ServiceCompat.stopForeground(activeService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    activeService.isForeground = false
                }
                activeService.stopSelf()
            }
            NotificationManagerCompat.from(context.applicationContext).cancel(ONGOING_NOTIF_ID)
        }

        fun refreshSnapshotFromClock(context: Context? = null) =
            RestTimerCoordinator.refreshSnapshotFromClock(context)

        fun cancelDoneNotification(context: Context) =
            RestTimerNotifications.cancelDoneNotification(context)

        fun ensureChannels(context: Context) =
            RestTimerNotifications.ensureChannels(context)

        fun saveAlertSettings(context: Context, settings: TimerAlertSettings) =
            RestTimerNotifications.saveAlertSettings(context, settings)

        fun readAlertSettings(context: Context): TimerAlertSettings =
            RestTimerNotifications.readAlertSettings(context)

        fun resolveDoneChannelId(soundEnabled: Boolean, vibrationEnabled: Boolean): String =
            RestTimerNotifications.resolveDoneChannelId(soundEnabled, vibrationEnabled)

        fun formatMMSS(totalSeconds: Int): String =
            RestTimerNotifications.formatMMSS(totalSeconds)
    }
}
