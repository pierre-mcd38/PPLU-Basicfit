package com.basicfit.pplu.platform

import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerService
import com.basicfit.pplu.platform.timer.TimerAlertKind
import com.basicfit.pplu.platform.timer.TimerAlertPlayer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RestTimerServiceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        runBlocking {
            (context.applicationContext as? PpluApplication)?.awaitStartupSyncForTest()
        }
        RestTimerService.elapsedClockMs = { android.os.SystemClock.elapsedRealtime() }
        RestTimerService.saveAlertSettings(context, TimerAlertSettings())
        RestTimerService.preAlertTriggerCountForTest = 0
        TimerAlertPlayer.skipAudioHardwareForTest = true
        TimerAlertPlayer.onAlertDispatchedForTest = null
        stopServiceCleanly()
    }

    @After
    fun tearDown() {
        stopServiceCleanly()
        TimerAlertPlayer.onAlertDispatchedForTest = null
        TimerAlertPlayer.skipAudioHardwareForTest = false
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

    @Suppress("DEPRECATION")
    private fun scheduledAlarmIntent(alarm: ShadowAlarmManager.ScheduledAlarm): Intent =
        shadowOf(alarm.operation).savedIntent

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
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val finishAlarm = shadowOf(alarmManager).scheduledAlarms
            .map(::scheduledAlarmIntent)
            .firstOrNull { it.action == RestTimerService.ACTION_FINISH }
        assertNotNull(finishAlarm)

        val receiver = RestTimerService.AlarmReceiver()
        receiver.onReceive(context, finishAlarm)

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
    fun finishUsesVisualBannerChannelsAndDispatchesDirectAlertsIndependently() {
        assertEquals(RestTimerService.CHANNEL_DONE_BANNER, RestTimerService.resolveDoneChannelId(true, true))
        assertEquals(RestTimerService.CHANNEL_DONE_BANNER, RestTimerService.resolveDoneChannelId(false, true))
        assertEquals(RestTimerService.CHANNEL_DONE_BANNER, RestTimerService.resolveDoneChannelId(true, false))
        assertEquals(RestTimerService.CHANNEL_DONE_SILENT, RestTimerService.resolveDoneChannelId(false, false))

        val cases = listOf(
            TimerAlertSettings(soundEnabled = true, vibrationEnabled = true) to RestTimerService.CHANNEL_DONE_BANNER,
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = true) to RestTimerService.CHANNEL_DONE_BANNER,
            TimerAlertSettings(soundEnabled = true, vibrationEnabled = false) to RestTimerService.CHANNEL_DONE_BANNER,
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = false) to RestTimerService.CHANNEL_DONE_SILENT
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        RestTimerService.ensureChannels(context)
        val bannerChannel = nm.getNotificationChannel(RestTimerService.CHANNEL_DONE_BANNER)
        assertNotNull(bannerChannel)
        assertEquals(null, bannerChannel.sound)
        assertFalse(bannerChannel.shouldVibrate())

        cases.forEach { (settings, expectedChannel) ->
            val dispatched = mutableListOf<TimerAlertPlayer.DispatchedAlert>()
            TimerAlertPlayer.onAlertDispatchedForTest = { dispatched += it }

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
            assertTrue((doneNotif.flags and Notification.FLAG_AUTO_CANCEL) != 0)

            if (settings.soundEnabled || settings.vibrationEnabled) {
                assertEquals(
                    listOf(
                        TimerAlertPlayer.DispatchedAlert(
                            kind = TimerAlertKind.FINISHED,
                            soundEnabled = settings.soundEnabled,
                            vibrationEnabled = settings.vibrationEnabled
                        )
                    ),
                    dispatched
                )
            } else {
                assertTrue(dispatched.isEmpty())
            }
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

    @Test
    fun preAlertRespectsSoundAndVibrationSettings() {
        var nowMs = 10_000L
        RestTimerService.elapsedClockMs = { nowMs }

        // 1. Both sound & vibration disabled -> pre-alert does not trigger
        val dispatchedSilent = mutableListOf<TimerAlertPlayer.DispatchedAlert>()
        TimerAlertPlayer.onAlertDispatchedForTest = { dispatchedSilent += it }
        RestTimerService.saveAlertSettings(
            context,
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = false, preAlertEnabled = true)
        )
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 30)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        nowMs = 31_000L
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(0, RestTimerService.preAlertTriggerCountForTest)
        assertTrue(dispatchedSilent.isEmpty())
        stopServiceCleanly()

        // 2. Vibration-only pre-alert
        RestTimerService.preAlertTriggerCountForTest = 0
        val dispatchedVibrateOnly = mutableListOf<TimerAlertPlayer.DispatchedAlert>()
        TimerAlertPlayer.onAlertDispatchedForTest = { dispatchedVibrateOnly += it }
        RestTimerService.saveAlertSettings(
            context,
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = true, preAlertEnabled = true)
        )
        nowMs = 300_000L
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 30)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        nowMs = 321_000L
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(
            listOf(
                TimerAlertPlayer.DispatchedAlert(
                    kind = TimerAlertKind.PRE_ALERT,
                    soundEnabled = false,
                    vibrationEnabled = true
                )
            ),
            dispatchedVibrateOnly
        )
    }

    @Test
    fun preAlertSurvivesPauseAndAdjustAndFiresViaAlarm() {
        var nowMs = 100_000L
        RestTimerService.elapsedClockMs = { nowMs }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val dispatchedSoundOnly = mutableListOf<TimerAlertPlayer.DispatchedAlert>()
        TimerAlertPlayer.onAlertDispatchedForTest = { dispatchedSoundOnly += it }
        RestTimerService.saveAlertSettings(
            context,
            TimerAlertSettings(soundEnabled = true, vibrationEnabled = false, preAlertEnabled = true)
        )

        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 40)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }

        // Pause after 5s, advance clock while paused, then resume and add +15s
        nowMs = 105_000L
        sendAction(RestTimerService.ACTION_TOGGLE_PAUSE)
        nowMs = 120_000L
        sendAction(RestTimerService.ACTION_TOGGLE_PAUSE)
        sendAction(RestTimerService.ACTION_ADJUST) {
            putExtra(RestTimerService.EXTRA_DELTA_SEC, 15)
        }

        val preAlertIntent = shadowOf(alarmManager).scheduledAlarms
            .map(::scheduledAlarmIntent)
            .firstOrNull { it.action == RestTimerService.ACTION_PRE_ALERT }
        assertNotNull(preAlertIntent)

        // Advance to 10s before end (remaining was 35s + 15s = 50s -> ends at 170_000L)
        nowMs = 160_000L
        RestTimerService.AlarmReceiver().onReceive(context, preAlertIntent)
        assertEquals(1, RestTimerService.preAlertTriggerCountForTest)
        assertEquals(
            listOf(
                TimerAlertPlayer.DispatchedAlert(
                    kind = TimerAlertKind.PRE_ALERT,
                    soundEnabled = true,
                    vibrationEnabled = false
                )
            ),
            dispatchedSoundOnly
        )

        // Subsequent clock refresh does not double-fire pre-alert
        nowMs = 163_000L
        RestTimerService.refreshSnapshotFromClock(context)
        assertEquals(1, RestTimerService.preAlertTriggerCountForTest)
    }

    @Test
    fun generatedTonePcmsAreNonEmptyDistinctAndSmoothlyEnveloped() {
        val preAlertPcm = TimerAlertPlayer.generateTonePcm(TimerAlertKind.PRE_ALERT)
        val finishedPcm = TimerAlertPlayer.generateTonePcm(TimerAlertKind.FINISHED)

        assertTrue(preAlertPcm.isNotEmpty())
        assertTrue(finishedPcm.isNotEmpty())
        assertTrue(finishedPcm.size > preAlertPcm.size)
        assertFalse(preAlertPcm.contentEquals(finishedPcm))
        assertEquals(0, preAlertPcm.first().toInt())
        assertEquals(0, finishedPcm.first().toInt())
        assertTrue(preAlertPcm.any { it > 1000 || it < -1000 })
        assertTrue(finishedPcm.any { it > 1000 || it < -1000 })
    }

    @Test
    fun doneNotificationDisabledSuppressesEndBannerButKeepsSoundVibrationAndEvent() {
        var nowMs = 1_000L
        RestTimerService.elapsedClockMs = { nowMs }
        val dispatched = mutableListOf<TimerAlertPlayer.DispatchedAlert>()
        TimerAlertPlayer.onAlertDispatchedForTest = { dispatched += it }

        RestTimerService.saveAlertSettings(
            context,
            TimerAlertSettings(
                soundEnabled = true,
                vibrationEnabled = true,
                doneNotificationEnabled = false,
                liveNotificationEnabled = true
            )
        )

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        nm.cancelAll()
        val beforeFinishedId = RestTimerService.state.value.finishedEventId

        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 60)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        assertNotNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))

        nowMs = 65_000L
        RestTimerService.refreshSnapshotFromClock(context)

        assertEquals(beforeFinishedId + 1, RestTimerService.state.value.finishedEventId)
        assertNull(shadowNm.getNotification(RestTimerService.DONE_NOTIF_ID))
        assertEquals(
            listOf(
                TimerAlertPlayer.DispatchedAlert(
                    kind = TimerAlertKind.FINISHED,
                    soundEnabled = true,
                    vibrationEnabled = true
                )
            ),
            dispatched
        )
    }

    @Test
    fun liveNotificationDisabledRunsTimerInAppWithoutForegroundServiceOrOngoingNotif() {
        var nowMs = 10_000L
        RestTimerService.elapsedClockMs = { nowMs }
        val shadowApp = shadowOf(context as Application)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val dispatched = mutableListOf<TimerAlertPlayer.DispatchedAlert>()
        TimerAlertPlayer.onAlertDispatchedForTest = { dispatched += it }

        RestTimerService.saveAlertSettings(
            context,
            TimerAlertSettings(
                soundEnabled = true,
                vibrationEnabled = false,
                preAlertEnabled = true,
                doneNotificationEnabled = true,
                liveNotificationEnabled = false
            )
        )

        nm.cancelAll()
        shadowApp.clearStartedServices()
        val controller = RestTimerController(context)

        // Start in-app
        controller.start(40)
        assertTrue(RestTimerService.state.value.isRunning)
        assertEquals(40, RestTimerService.state.value.remainingSec)
        assertNull(shadowApp.nextStartedService)
        assertNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))

        val scheduledActions = shadowOf(alarmManager).scheduledAlarms
            .map { scheduledAlarmIntent(it).action }
        assertTrue(RestTimerService.ACTION_FINISH in scheduledActions)
        assertTrue(RestTimerService.ACTION_PRE_ALERT in scheduledActions)

        // Pause in-app
        nowMs = 15_000L
        controller.togglePlayPause()
        assertTrue(RestTimerService.state.value.isPaused)
        assertEquals(35, RestTimerService.state.value.remainingSec)
        assertNull(shadowApp.nextStartedService)
        assertNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))

        // Adjust while paused
        controller.adjust(15)
        assertTrue(RestTimerService.state.value.isPaused)
        assertEquals(50, RestTimerService.state.value.remainingSec)
        assertNull(shadowApp.nextStartedService)
        assertNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))

        // Resume in-app and expire -> fires alert and done notification
        nowMs = 20_000L
        controller.togglePlayPause()
        assertTrue(RestTimerService.state.value.isRunning)
        assertNull(shadowApp.nextStartedService)
        assertNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))

        nowMs = 75_000L
        controller.syncClock()
        assertFalse(RestTimerService.state.value.isRunning)
        assertNotNull(shadowNm.getNotification(RestTimerService.DONE_NOTIF_ID))
        assertEquals(
            listOf(
                TimerAlertPlayer.DispatchedAlert(
                    kind = TimerAlertKind.FINISHED,
                    soundEnabled = true,
                    vibrationEnabled = false
                )
            ),
            dispatched
        )

        // clearDoneNotification removes existing finished notification
        controller.clearDoneNotification()
        assertNull(shadowNm.getNotification(RestTimerService.DONE_NOTIF_ID))

        // Stop in-app resets state without launching service
        controller.start(30)
        controller.stop()
        assertFalse(RestTimerService.state.value.isRunning)
        assertFalse(RestTimerService.state.value.isPaused)
        assertNull(shadowApp.nextStartedService)
        assertNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))
    }

    @Test
    fun syncLiveNotificationVisibilityHidesAndRestoresOngoingNotificationMidTimer() {
        var nowMs = 5_000L
        RestTimerService.elapsedClockMs = { nowMs }
        val shadowApp = shadowOf(context as Application)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = shadowOf(nm)
        val controller = RestTimerController(context)

        // Start with live notification enabled
        sendAction(RestTimerService.ACTION_START) {
            putExtra(RestTimerService.EXTRA_DURATION_SEC, 90)
            putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true)
        }
        assertNotNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))

        // Disable live notification mid-timer -> hides notification while timer keeps running
        nowMs = 20_000L
        RestTimerService.saveAlertSettings(
            context,
            TimerAlertSettings(liveNotificationEnabled = false)
        )
        controller.syncLiveNotificationVisibility()
        assertNull(shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID))
        assertTrue(RestTimerService.state.value.isRunning)

        // Re-enable live notification mid-timer -> requests ACTION_SYNC_LIVE_NOTIFICATION and restores it
        shadowApp.clearStartedServices()
        RestTimerService.saveAlertSettings(
            context,
            TimerAlertSettings(liveNotificationEnabled = true)
        )
        controller.syncLiveNotificationVisibility()
        val syncIntent = shadowApp.nextStartedService
        assertNotNull(syncIntent)
        assertEquals(RestTimerService.ACTION_SYNC_LIVE_NOTIFICATION, syncIntent.action)

        val syncController = Robolectric.buildService(RestTimerService::class.java, syncIntent).create()
        syncController.startCommand(0, 1)

        val restoredNotif = shadowNm.getNotification(RestTimerService.ONGOING_NOTIF_ID)
        assertNotNull(restoredNotif)
        assertEquals("01:15", restoredNotif.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString())
    }
}
