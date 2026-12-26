package com.basicfit.pplu.platform

import com.basicfit.pplu.platform.timer.RestTimerStateMachine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RestTimerStateMachineTest {

    @Test
    fun startPauseResumeAndAdjustFollowExpectedTransitions() {
        var nowMs = 1_000L
        val machine = RestTimerStateMachine { nowMs }

        val started = machine.start(90)
        assertTrue(started.snapshot.isRunning)
        assertFalse(started.snapshot.isPaused)
        assertEquals(90, started.snapshot.remainingSec)
        assertEquals(90, started.snapshot.totalSec)
        assertEquals(81_000L, started.schedule.preAlertAtMs)

        nowMs = 21_000L
        val paused = requireNotNull(machine.pause())
        assertTrue(paused.snapshot.isPaused)
        assertFalse(paused.snapshot.isRunning)
        assertEquals(70, paused.snapshot.remainingSec)

        // Adjusting while paused updates remaining without scheduling alarms
        val adjustedPaused = requireNotNull(machine.adjust(15, stopIfZero = false))
        assertNull(adjustedPaused.schedule)
        assertEquals(85, adjustedPaused.snapshot.remainingSec)
        assertEquals(90, adjustedPaused.snapshot.totalSec)

        nowMs = 50_000L
        val resumed = requireNotNull(machine.resume())
        assertTrue(resumed.snapshot.isRunning)
        assertEquals(85, resumed.snapshot.remainingSec)
        assertEquals(135_000L, resumed.schedule.endTimeMs)
        assertEquals(125_000L, resumed.schedule.preAlertAtMs)

        // Adjusting below zero requests cancellation without mutating running state prematurely
        val cancelAdj = requireNotNull(machine.adjust(-200, stopIfZero = false))
        assertTrue(cancelAdj.shouldCancelNow)

        val stopped = machine.stop()
        assertFalse(stopped.snapshot.isRunning)
        assertFalse(stopped.snapshot.isPaused)
        assertEquals(0, stopped.snapshot.remainingSec)
    }

    @Test
    fun preAlertRespectsDurationThresholdAndFiresAtMostOnceAcrossPauseAndAdjust() {
        var nowMs = 10_000L
        val machine = RestTimerStateMachine { nowMs }

        // Duration < 16s -> pre-alert ineligible
        val shortStart = machine.start(15)
        assertNull(shortStart.schedule.preAlertAtMs)
        nowMs = 18_000L
        val shortTick = requireNotNull(machine.onTick(shortStart.schedule.token))
        assertFalse(shortTick.shouldFirePreAlert)
        assertFalse(machine.consumePreAlertAlarm(shortStart.schedule.token))

        // Duration >= 16s -> pre-alert survives pause/resume and rearms when extended back >= 16s
        nowMs = 100_000L
        val longStart = machine.start(30)
        assertNotNull(longStart.schedule.preAlertAtMs)

        nowMs = 105_000L
        machine.pause()
        nowMs = 120_000L
        val resumed = requireNotNull(machine.resume())

        nowMs = 136_000L // 9s remaining
        val firstAlert = machine.refreshFromClock()
        assertTrue(firstAlert.shouldFirePreAlert)
        assertEquals(9, firstAlert.snapshot?.remainingSec)

        // Second check does not double-fire
        nowMs = 138_000L
        assertFalse(machine.refreshFromClock().shouldFirePreAlert)
        assertFalse(machine.consumePreAlertAlarm(resumed.schedule.token))

        // Extending remaining >= 16s rearms pre-alert
        val extended = requireNotNull(machine.adjust(15, stopIfZero = false))
        assertNotNull(extended.schedule?.preAlertAtMs)
        assertNotEquals(resumed.schedule.token, extended.schedule?.token)
    }

    @Test
    fun staleTokensAndDozeExpirationAreHandledCleanly() {
        var nowMs = 5_000L
        val machine = RestTimerStateMachine { nowMs }

        val first = machine.start(60)
        val second = machine.start(40)

        assertNull(machine.onTick(first.schedule.token))
        assertFalse(machine.consumePreAlertAlarm(first.schedule.token))
        assertNull(machine.completeTimer(first.schedule.token))

        // Advance past deadline (Doze wakeup)
        nowMs = 50_000L
        val refresh = machine.refreshFromClock()
        assertEquals(second.schedule.token, refresh.expiredToken)

        val finished = requireNotNull(machine.completeTimer(second.schedule.token))
        assertFalse(finished.snapshot.isRunning)
        assertEquals(1L, finished.snapshot.finishedEventId)
        assertNull(machine.completeTimer(second.schedule.token))
    }

    @Test
    fun idleAdjustHandlesPositiveAndNonPositiveDeltas() {
        var nowMs = 0L
        val machine = RestTimerStateMachine { nowMs }

        assertNull(machine.adjust(-15, stopIfZero = false))
        assertTrue(requireNotNull(machine.adjust(-15, stopIfZero = true)).shouldCancelNow)

        nowMs = 1_000L
        val startedFromIdle = requireNotNull(machine.adjust(30, stopIfZero = false))
        assertTrue(startedFromIdle.snapshot.isRunning)
        assertEquals(30, startedFromIdle.snapshot.remainingSec)
        assertEquals(21_000L, startedFromIdle.schedule?.preAlertAtMs)
    }
}
