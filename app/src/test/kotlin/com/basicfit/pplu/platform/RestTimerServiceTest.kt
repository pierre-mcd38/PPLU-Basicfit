package com.basicfit.pplu.platform

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RestTimerServiceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        RestTimerService.elapsedClockMs = { android.os.SystemClock.elapsedRealtime() }
        RestTimerService.saveAlertSettings(context, TimerAlertSettings())
        RestTimerService.preAlertTriggerCountForTest = 0
        stopServiceCleanly()
    }

    @After
    fun tearDown() {
        stopServiceCleanly()
        RestTimerService.preAlertTriggerCountForTest = 0
        RestTimerService.saveAlertSettings(context, TimerAlertSettings())
        RestTimerService.elapsedClockMs = { android.os.SystemClock.elapsedRealtime() }
    }

    private fun stopServiceCleanly() {
        val controller = Robolectric.buildService(
            RestTimerService::class.java,
            Intent(context, RestTimerService::class.java).apply {
                action = RestTimerService.ACTION_STOP
            }
        ).create()
        controller.startCommand(0, 1)
    }

    private fun sendAction(action: String, extras: Intent.() -> Unit = {}) {
        val intent = Intent(context, RestTimerService::class.java).apply {
            this.action = action
            extras()
        }
        val controller = Robolectric.buildService(RestTimerService::class.java, intent).create()
        controller.startCommand(0, 1)
    }

    @Test
    fun startPauseResumeAdjustAndStopUpdateStateAndMinimalistNotification() {
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 90)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }

        var state = RestTimerService.state.value
        assertTrue(state.isRunning)
        assertFalse(state.isPaused)
        assertEquals(90, state.totalSec)
        assertEquals(90, state.remainingSec)

        // Verify minimalist notification actions (only Pause + Arrêter, no +15s)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        val ongoingNotif = shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID)
        assertNotNull(ongoingNotif)
        val actionTitles = ongoingNotif.actions?.map { it.title.toString() }.orEmpty()
        assertEquals(listOf("Pause", "Arrêter"), actionTitles)

        // Toggle pause -> pauses timer and updates action to Reprendre
        sendAction(RestTimerService.ACTION_TOGGLE_PAUSE)
        state = RestTimerService.state.value
        assertFalse(state.isRunning)
        assertTrue(state.isPaused)
        assertTrue(state.remainingSec in 1..90)

        val pausedNotif = shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID)
        val pausedTitles = pausedNotif.actions?.map { it.title.toString() }.orEmpty()
        assertEquals(listOf("Reprendre", "Arrêter"), pausedTitles)

        // Adjust +15s while paused
        val beforeAdjust = state.remainingSec
        sendAction(RestTimerService.ACTION_ADJUST) {
            putExtra(RestTimerService.EXTRA_DELTA_SEC, 15)
        }
        state = RestTimerService.state.value
        assertTrue(state.isPaused)
        assertEquals(beforeAdjust + 15, state.remainingSec)

        // Resume -> running again
        sendAction(RestTimerService.ACTION_TOGGLE_PAUSE)
        state = RestTimerService.state.value
        assertTrue(state.isRunning)
        assertFalse(state.isPaused)

        // Adjust below 0 stops timer
        sendAction(RestTimerService.ACTION_ADJUST) {
            putExtra(RestTimerService.EXTRA_DELTA_SEC, -300)
        }
        state = RestTimerService.state.value
        assertFalse(state.isRunning)
        assertFalse(state.isPaused)
        assertEquals(0, state.remainingSec)
    }

    @Test
    fun controllerAndFormatAndAlarmReceiverWorkProperly() {
        assertEquals("00:00", RestTimerService.formatMMSS(-5))
        assertEquals("01:30", RestTimerService.formatMMSS(90))

        val timerController = RestTimerController(context)
        val beforeFinishedId = timerController.state.value.finishedEventId

        // Starting via service then triggering AlarmReceiver finishes timer
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 60)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        @Suppress("DEPRECATION")
        val alarmIntent = shadowOf(
            context.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        ).nextScheduledAlarm?.operation
        assertNotNull(alarmIntent)
        val broadcastIntent = shadowOf(alarmIntent).savedIntent

        val receiver = RestTimerService.AlarmReceiver()
        receiver.onReceive(context, broadcastIntent)

        val finishedState = RestTimerService.state.value
        assertFalse(finishedState.isRunning)
        assertFalse(finishedState.isPaused)
        assertEquals(beforeFinishedId + 1, finishedState.finishedEventId)
        assertNotNull(shadowNm.getNotification(RestTimerService.DONE_NOTIF_ID))

        // Controller methods dispatch expected intents without throwing
        timerController.start(0) // falls back to 120s
        timerController.togglePlayPause()
        timerController.adjust(15)
        timerController.syncClock()
        timerController.stop()
    }

    @Test
    fun refreshSnapshotFromClockUpdatesRemainingAndFinishesCleanlyAfterDoze() {
        var nowMs = 10_000L
        RestTimerService.elapsedClockMs = { nowMs }
        val timerController = RestTimerController(context)
        val beforeFinishedId = timerController.state.value.finishedEventId

        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 60)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }

        // Advance 25s -> 35s remaining, still running
        nowMs = 35_000L
        timerController.syncClock()
        val midState = RestTimerService.state.value
        assertTrue(midState.isRunning)
        assertFalse(midState.isPaused)
        assertEquals(35, midState.remainingSec)

        // Advance past deadline (Doze wakeup) -> cleanly finishes timer
        nowMs = 75_000L
        timerController.syncClock()
        val finishedState = RestTimerService.state.value
        assertFalse(finishedState.isRunning)
        assertFalse(finishedState.isPaused)
        assertEquals(0, finishedState.remainingSec)
        assertEquals(beforeFinishedId + 1, finishedState.finishedEventId)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertNotNull(shadowOf(nm).getNotification(RestTimerService.DONE_NOTIF_ID))
    }

    @Test
    fun finishUsesChannelMatchingSoundAndVibrationPreferencesWhileKeepingOngoingMinimal() {
        assertEquals(RestTimerService.CHANNEL_DONE, RestTimerService.resolveDoneChannelId(true, true))
        assertEquals(RestTimerService.CHANNEL_DONE_VIBRATE_ONLY, RestTimerService.resolveDoneChannelId(false, true))
        assertEquals(RestTimerService.CHANNEL_DONE_SOUND_ONLY, RestTimerService.resolveDoneChannelId(true, false))
        assertEquals(RestTimerService.CHANNEL_DONE_SILENT, RestTimerService.resolveDoneChannelId(false, false))

        val cases = listOf(
            TimerAlertSettings(soundEnabled = true, vibrationEnabled = true) to RestTimerService.CHANNEL_DONE,
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = true) to RestTimerService.CHANNEL_DONE_VIBRATE_ONLY,
            TimerAlertSettings(soundEnabled = true, vibrationEnabled = false) to RestTimerService.CHANNEL_DONE_SOUND_ONLY,
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = false) to RestTimerService.CHANNEL_DONE_SILENT
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)

        cases.forEach { (settings, expectedChannel) ->
            RestTimerService.saveAlertSettings(context, settings)
            var nowMs = 1_000L
            RestTimerService.elapsedClockMs = { nowMs }

            sendAction(RestTimerService.ACTION_START) {
                putExtra(RestTimerService.EXTRA_DURATION_SEC, 60)
                putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
            }

            // Ongoing Now Bar notification remains strictly minimalist
            val ongoingNotif = shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID)
            assertNotNull(ongoingNotif)
            assertEquals(listOf("Pause", "Arrêter"), ongoingNotif.actions?.map { it.title.toString() }.orEmpty())

            nowMs = 65_000L
            RestTimerService.refreshSnapshotFromClock(context)

            val doneNotif = shadowNm.getNotification(RestTimerService.DONE_NOTIF_ID)
            assertNotNull(doneNotif)
            assertEquals(expectedChannel, doneNotif.channelId)
        }
    }

    @Test
    fun preAlertFiresOnceAtTenSecondsOnlyWhenEnabledAndDurationSufficient() {
        var nowMs = 10_000L
        RestTimerService.elapsedClockMs = { nowMs }
        RestTimerService.saveAlertSettings(context, TimerAlertSettings(preAlertEnabled = true))

        // 1. Duration 30s (>= 16s): pre-alert fires once when remaining <= 10s
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 30)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        nowMs = 25_000L // 15s left -> not yet
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(0, RestTimerService.preAlertTriggerCountForTest)

        nowMs = 31_000L // 9s left -> fires once
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(1, RestTimerService.preAlertTriggerCountForTest)

        nowMs = 35_000L // 5s left -> does not fire a second time
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(1, RestTimerService.preAlertTriggerCountForTest)

        stopServiceCleanly()
        RestTimerService.preAlertTriggerCountForTest = 0

        // 2. Short duration 15s (< 16s): pre-alert does not fire
        nowMs = 100_000L
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 15)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        nowMs = 107_000L // 8s left
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(0, RestTimerService.preAlertTriggerCountForTest)

        stopServiceCleanly()
        RestTimerService.preAlertTriggerCountForTest = 0

        // 3. Disabled setting: pre-alert does not fire even for 30s
        RestTimerService.saveAlertSettings(context, TimerAlertSettings(preAlertEnabled = false))
        nowMs = 200_000L
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 30)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        nowMs = 222_000L // 8s left
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(0, RestTimerService.preAlertTriggerCountForTest)
    }
}
