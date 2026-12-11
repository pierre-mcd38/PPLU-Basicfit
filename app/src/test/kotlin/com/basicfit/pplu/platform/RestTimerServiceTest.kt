package com.basicfit.pplu.platform

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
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
        stopServiceCleanly()
    }

    @After
    fun tearDown() {
        stopServiceCleanly()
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
}
