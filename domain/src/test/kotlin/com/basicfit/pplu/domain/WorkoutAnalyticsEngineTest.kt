package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WorkoutAnalyticsEngineTest {

    private val zone = ZoneId.of("Europe/Paris")

    private fun millisAt(date: String, hour: Int = 18): Long {
        return LocalDate.parse(date).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    }

    @Test
    fun suggestInitialWorkoutIdxPrioritizesActiveNonStaleSessionThenRotationThenLastTab() {
        val now = millisAt("2026-12-10", 18)

        // 1. Active non-stale session wins over logs and lastTab
        val withActive = BackupMigrator.createEmptySnapshot().copy(
            sessionStartTimes = mapOf(
                "0" to now - 60_000L * 45, // 45 min ago
                "2" to now - 60_000L * 10  // 10 min ago (most recent active)
            ),
            sessionLogs = listOf(
                WorkoutSessionLog(id = "1_old", workoutIdx = 1, completedAtMs = now - 86_400_000L)
            )
        )
        assertEquals(2, WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(withActive, lastSavedTab = 4, nowMs = now))

        // 2. Stale session (>12h) is ignored; rotates from latest archived log (PULL -> LEGS)
        val withStaleAndLog = BackupMigrator.createEmptySnapshot().copy(
            sessionStartTimes = mapOf(
                "0" to now - SetValidationEngine.SESSION_STALE_MS - 1_000L
            ),
            sessionLogs = listOf(
                WorkoutSessionLog(id = "1_recent", workoutIdx = 1, completedAtMs = now - 86_400_000L),
                WorkoutSessionLog(id = "3_older", workoutIdx = 3, completedAtMs = now - 3 * 86_400_000L)
            )
        )
        assertEquals(2, WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(withStaleAndLog, lastSavedTab = 0, nowMs = now))

        // 3. Rotation wraps UPPER (3) -> PUSH (0)
        val afterUpper = BackupMigrator.createEmptySnapshot().copy(
            sessionLogs = listOf(
                WorkoutSessionLog(id = "3_last", workoutIdx = 3, completedAtMs = now - 86_400_000L)
            )
        )
        assertEquals(0, WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(afterUpper, lastSavedTab = 3, nowMs = now))

        // 4. Empty state falls back to lastSavedTab
        val empty = BackupMigrator.createEmptySnapshot()
        assertEquals(4, WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(empty, lastSavedTab = 4, nowMs = now))
    }

    @Test
    fun computeDashboardAggregatesWeekStreakVolumeCalendarAndDuration() {
        // Thursday 2026-12-10
        val now = millisAt("2026-12-10", 20)
        val logs = listOf(
            // Current week (Mon 2026-12-07 .. Sun 2026-12-13)
            WorkoutSessionLog(
                id = "1_thu",
                workoutIdx = 1,
                completedAtMs = millisAt("2026-12-10", 19),
                dateLabel = "10/12/26",
                durationMin = 50,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 4000.0,
                prCount = 1,
                setsByVolumeGroup = mapOf(1 to 9, 2 to 3, 3 to 6)
            ),
            WorkoutSessionLog(
                id = "0_tue",
                workoutIdx = 0,
                completedAtMs = millisAt("2026-12-08", 18),
                dateLabel = "08/12/26",
                durationMin = 40,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 3500.0,
                prCount = 0,
                setsByVolumeGroup = mapOf(0 to 6, 2 to 6, 4 to 6)
            ),
            // Last week (within 7 days on Sat 2026-12-05)
            WorkoutSessionLog(
                id = "3_sat",
                workoutIdx = 3,
                completedAtMs = millisAt("2026-12-05", 11),
                dateLabel = "05/12/26",
                durationMin = 60,
                completedSets = 21,
                totalSets = 21,
                exercisesCount = 7,
                totalVolumeKg = 5000.0,
                prCount = 2,
                setsByVolumeGroup = mapOf(0 to 6, 1 to 6, 2 to 3, 3 to 3, 4 to 3)
            ),
            // Two weeks ago (2026-11-26) -> makes 3-week streak!
            WorkoutSessionLog(
                id = "2_prev2",
                workoutIdx = 2,
                completedAtMs = millisAt("2026-11-26", 18),
                dateLabel = "26/11/26",
                durationMin = null,
                completedSets = 21,
                totalSets = 21,
                exercisesCount = 7,
                totalVolumeKg = 8000.0,
                prCount = 0,
                setsByVolumeGroup = mapOf(5 to 9, 6 to 12)
            )
        )

        val snapshot = BackupMigrator.createEmptySnapshot().copy(sessionLogs = logs)
        val dash = WorkoutAnalyticsEngine.computeDashboard(snapshot, nowMs = now, zoneId = zone)

        assertEquals(2, dash.sessionsThisWeek)
        assertEquals(3, dash.streakWeeks)
        assertEquals(50, dash.averageDurationMin) // (50 + 40 + 60) / 3 = 50
        assertEquals(12500.0, dash.volume7DaysKg, 0.01) // 4000 + 3500 + 5000 (11-26 is outside 7 days)

        // Real 7-day volume by group:
        // Group 0 (Pecs): 6 + 6 = 12
        // Group 1 (Back): 9 + 6 = 15
        // Group 2 (Shoulders): 3 + 6 + 3 = 12
        // Group 3 (Biceps): 6 + 3 = 9
        // Group 4 (Triceps): 6 + 3 = 9
        assertEquals(12, dash.weeklyVolume[0].actualSets)
        assertEquals(15, dash.weeklyVolume[1].actualSets)
        assertEquals(12, dash.weeklyVolume[2].actualSets)
        assertEquals(9, dash.weeklyVolume[3].actualSets)
        assertEquals(9, dash.weeklyVolume[4].actualSets)
        assertEquals(0, dash.weeklyVolume[5].actualSets)

        // Calendar grid: 28 cells ending on Sunday 2026-12-13
        assertEquals(28, dash.calendarDays.size)
        assertEquals(1, dash.calendarDays.first().dayOfWeekIso) // Monday
        assertEquals(7, dash.calendarDays.last().dayOfWeekIso)  // Sunday
        assertEquals(1, dash.calendarDays.count { it.isToday })
        assertTrue(dash.calendarDays.any { it.isToday && it.workoutIndices == listOf(1) })
        assertEquals(3, dash.calendarDays.count { it.isFuture }) // Fri 11, Sat 12, Sun 13
    }

    @Test
    fun computeDashboardHandlesEmptyLogsCleanly() {
        val now = millisAt("2026-12-10", 12)
        val dash = WorkoutAnalyticsEngine.computeDashboard(BackupMigrator.createEmptySnapshot(), now, zone)
        assertEquals(0, dash.sessionsThisWeek)
        assertEquals(0, dash.streakWeeks)
        assertNull(dash.averageDurationMin)
        assertEquals(0.0, dash.volume7DaysKg, 0.001)
        assertEquals(28, dash.calendarDays.size)
        assertTrue(dash.weeklyVolume.all { it.actualSets == 0 })
    }

    @Test
    fun computeWidgetSummaryHandlesInactiveAtRiskSecuredAndInProgressStates() {
        val now = millisAt("2026-12-10", 12) // Thursday

        // 1. Empty -> INACTIVE, next PUSH (0)
        val emptySummary = WorkoutAnalyticsEngine.computeWidgetSummary(
            snapshot = BackupMigrator.createEmptySnapshot(),
            nowMs = now,
            zoneId = zone
        )
        assertEquals(0, emptySummary.nextWorkoutIdx)
        assertEquals("PUSH", emptySummary.nextWorkoutShortTab)
        assertEquals(StreakStatus.INACTIVE, emptySummary.streakStatus)
        assertEquals(0, emptySummary.streakWeeks)
        assertEquals(false, emptySummary.isSessionInProgress)

        // 2. Trained last week (2026-12-03), nothing yet this week -> AT_RISK
        val lastWeekLog = WorkoutSessionLog(
            id = "0_last",
            workoutIdx = 0,
            completedAtMs = millisAt("2026-12-03", 18),
            dateLabel = "03/12/26",
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6
        )
        val atRiskSummary = WorkoutAnalyticsEngine.computeWidgetSummary(
            snapshot = BackupMigrator.createEmptySnapshot().copy(sessionLogs = listOf(lastWeekLog)),
            nowMs = now,
            zoneId = zone
        )
        assertEquals(1, atRiskSummary.nextWorkoutIdx)
        assertEquals("PULL", atRiskSummary.nextWorkoutShortTab)
        assertEquals(1, atRiskSummary.streakWeeks)
        assertEquals(StreakStatus.AT_RISK, atRiskSummary.streakStatus)
        assertEquals(0, atRiskSummary.sessionsThisWeek)

        // 3. Trained this week (2026-12-08) AND active session on LEGS (2) -> SECURED_THIS_WEEK + in progress
        val thisWeekLog = WorkoutSessionLog(
            id = "1_this",
            workoutIdx = 1,
            completedAtMs = millisAt("2026-12-08", 18), // Tuesday (ISO 2)
            dateLabel = "08/12/26",
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6,
            totalVolumeKg = 5400.0
        )
        val securedInProgress = WorkoutAnalyticsEngine.computeWidgetSummary(
            snapshot = BackupMigrator.createEmptySnapshot().copy(
                sessionLogs = listOf(thisWeekLog, lastWeekLog),
                sessionStartTimes = mapOf("2" to (now - 15 * 60_000L)),
                records = mapOf(
                    "2_0_0" to ExerciseRecord(
                        currentSets = listOf(
                            CurrentSetEntry("100", "8", true),
                            CurrentSetEntry("100", "8", true),
                            CurrentSetEntry("100", "8", false)
                        )
                    )
                )
            ),
            nowMs = now,
            zoneId = zone
        )
        assertEquals(2, securedInProgress.nextWorkoutIdx)
        assertEquals("LEGS", securedInProgress.nextWorkoutShortTab)
        assertEquals("7 Exos • 21 S.", securedInProgress.nextWorkoutSubTab)
        assertEquals(true, securedInProgress.isSessionInProgress)
        assertEquals(2, securedInProgress.inProgressDoneSets)
        assertEquals(2, securedInProgress.streakWeeks)
        assertEquals(StreakStatus.SECURED_THIS_WEEK, securedInProgress.streakStatus)
        assertEquals(setOf(1), securedInProgress.completedWorkoutIndicesThisWeek)
        assertEquals(5400.0, securedInProgress.volume7DaysKg, 0.01)
        assertEquals(setOf(2), securedInProgress.trainedWeekdaysThisWeek)
        assertEquals(4, securedInProgress.todayDayOfWeekIso)
    }

    @Test
    fun evaluateDeloadCompletionSuggestsExitAfter4DeloadSessionsOr7Days() {
        val activatedAt = millisAt("2026-12-01", 10)
        val dayMs = 24L * 60L * 60L * 1000L

        // Disabled -> false
        val disabled = WorkoutAnalyticsEngine.evaluateDeloadCompletion(
            snapshot = BackupMigrator.createEmptySnapshot(),
            deload = DeloadConfig(enabled = false, activatedAtMs = activatedAt),
            nowMs = activatedAt + 10 * dayMs
        )
        assertFalse(disabled.shouldSuggestExit)

        // Pre-activation & non-deload logs must be ignored; 3 deload logs + 5 days -> false
        val logs = listOf(
            WorkoutSessionLog(id = "pre", workoutIdx = 0, completedAtMs = activatedAt - 1000L, isDeload = true),
            WorkoutSessionLog(id = "normal", workoutIdx = 1, completedAtMs = activatedAt + dayMs, isDeload = false),
            WorkoutSessionLog(id = "d1", workoutIdx = 0, completedAtMs = activatedAt + dayMs, isDeload = true),
            WorkoutSessionLog(id = "d2", workoutIdx = 1, completedAtMs = activatedAt + 2 * dayMs, isDeload = true),
            WorkoutSessionLog(id = "d3", workoutIdx = 2, completedAtMs = activatedAt + 3 * dayMs, isDeload = true)
        )
        val snap3 = BackupMigrator.createEmptySnapshot().copy(sessionLogs = logs)
        val deload = DeloadConfig(enabled = true, activatedAtMs = activatedAt)

        val midCycle = WorkoutAnalyticsEngine.evaluateDeloadCompletion(snap3, deload, activatedAt + 5 * dayMs)
        assertFalse(midCycle.shouldSuggestExit)
        assertEquals(3, midCycle.deloadSessionsCount)
        assertEquals(5, midCycle.elapsedDays)

        // 4th deload session -> suggest exit
        val snap4 = snap3.copy(
            sessionLogs = logs + WorkoutSessionLog(
                id = "d4",
                workoutIdx = 3,
                completedAtMs = activatedAt + 5 * dayMs,
                isDeload = true
            )
        )
        val after4Sessions = WorkoutAnalyticsEngine.evaluateDeloadCompletion(snap4, deload, activatedAt + 5 * dayMs)
        assertTrue(after4Sessions.shouldSuggestExit)
        assertEquals(4, after4Sessions.deloadSessionsCount)

        // 7 days elapsed even with 0 sessions -> suggest exit
        val after7Days = WorkoutAnalyticsEngine.evaluateDeloadCompletion(
            snapshot = BackupMigrator.createEmptySnapshot(),
            deload = deload,
            nowMs = activatedAt + 7 * dayMs
        )
        assertTrue(after7Days.shouldSuggestExit)
        assertEquals(7, after7Days.elapsedDays)
    }
}
