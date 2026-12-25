package com.basicfit.pplu.platform.timer

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.StateFlow

class RestTimerController(private val appContext: Context) {

    val state: StateFlow<RestTimerState> = RestTimerService.state

    private fun isLiveNotificationEnabled(): Boolean =
        RestTimerService.readAlertSettings(appContext).liveNotificationEnabled

    fun start(durationSec: Int) {
        val safeDuration = if (durationSec <= 0) 120 else durationSec
        if (!isLiveNotificationEnabled()) {
            RestTimerService.startInApp(appContext, safeDuration)
            return
        }
        val intent = Intent(appContext, RestTimerService::class.java).apply {
            action = RestTimerService.ACTION_START
            putExtra(RestTimerService.EXTRA_DURATION_SEC, safeDuration)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        ContextCompat.startForegroundService(appContext, intent)
    }

    fun togglePlayPause() {
        val cur = state.value
        if (!cur.isRunning && !cur.isPaused) {
            start(120)
            return
        }
        if (isLiveNotificationEnabled() || RestTimerService.hasActiveServiceInstance()) {
            val intent = Intent(appContext, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_TOGGLE_PAUSE
            }
            appContext.startService(intent)
        } else {
            RestTimerService.togglePauseInApp(appContext)
        }
    }

    fun adjust(deltaSec: Int) {
        val cur = state.value
        if (!cur.isRunning && !cur.isPaused) {
            if (deltaSec > 0) {
                if (isLiveNotificationEnabled()) {
                    val intent = Intent(appContext, RestTimerService::class.java).apply {
                        action = RestTimerService.ACTION_ADJUST
                        putExtra(RestTimerService.EXTRA_DELTA_SEC, deltaSec)
                        putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
                    }
                    ContextCompat.startForegroundService(appContext, intent)
                } else {
                    RestTimerService.adjustInApp(appContext, deltaSec)
                }
            }
            return
        }
        if (isLiveNotificationEnabled() || RestTimerService.hasActiveServiceInstance()) {
            val intent = Intent(appContext, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_ADJUST
                putExtra(RestTimerService.EXTRA_DELTA_SEC, deltaSec)
            }
            appContext.startService(intent)
        } else {
            RestTimerService.adjustInApp(appContext, deltaSec)
        }
    }

    fun stop() {
        val cur = state.value
        if (cur.isRunning || cur.isPaused) {
            if (isLiveNotificationEnabled() || RestTimerService.hasActiveServiceInstance()) {
                val intent = Intent(appContext, RestTimerService::class.java).apply {
                    action = RestTimerService.ACTION_STOP
                }
                appContext.startService(intent)
            } else {
                RestTimerService.stopInApp(appContext)
            }
        }
    }

    fun clearDoneNotification() {
        RestTimerService.cancelDoneNotification(appContext)
    }

    fun syncLiveNotificationVisibility() {
        if (!isLiveNotificationEnabled()) {
            RestTimerService.hideLiveNotification(appContext)
            return
        }
        val cur = state.value
        if (cur.isRunning || cur.isPaused) {
            val intent = Intent(appContext, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_SYNC_LIVE_NOTIFICATION
                putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
            }
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    fun syncClock() {
        RestTimerService.refreshSnapshotFromClock(appContext)
    }
}
