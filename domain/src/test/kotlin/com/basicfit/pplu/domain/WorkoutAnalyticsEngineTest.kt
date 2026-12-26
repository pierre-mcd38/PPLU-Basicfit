package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.TrainingProgram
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

        val thuEpochDay = LocalDate.parse("2026-12-10").toEpochDay()
        val tueEpochDay = LocalDate.parse("2026-12-08").toEpochDay()
        assertEquals(listOf("1_thu"), dash.logsByEpochDay[thuEpochDay]?.map { it.id })
        assertEquals(listOf("0_tue"), dash.logsByEpochDay[tueEpochDay]?.map { it.id })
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

    @Test
    fun buildSessionDetailCorrelatesExercisesOrderMuscleBreakdownAndPrHighlights() {
        val customOrder = listOf(0, 2, 1, 3, 4, 5)
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            exerciseOrder = mapOf("0" to customOrder),
            records = mapOf(
                "0_0_0" to ExerciseRecord(
                    history = listOf(
                        HistoryEntry(
                            date = "10/12/26",
                            sets = listOf(ArchivedSetEntry("90", "8"), ArchivedSetEntry("90", "7")),
                            feeling = EffortFeeling.TARGET,
                            isDeload = false
                        )
                    )
                ),
                "0_2_0" to ExerciseRecord(
                    history = listOf(
                        HistoryEntry(
                            date = "10/12/26",
                            sets = listOf(ArchivedSetEntry("25", "10")),
                            pulleyRatio = 2,
                            feeling = EffortFeeling.FAILURE,
                            isDeload = false
                        )
                    )
                ),
                "0_1_1" to ExerciseRecord(
                    history = listOf(
                        HistoryEntry(
                            date = "05/12/26",
                            sets = listOf(ArchivedSetEntry("24", "10"))
                        )
                    )
                )
            )
        )
        val normalLog = WorkoutSessionLog(
            id = "0_norm",
            workoutIdx = 0,
            completedAtMs = millisAt("2026-12-10", 18),
            dateLabel = "10/12/26",
            durationMin = 48,
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6,
            totalVolumeKg = 5200.0,
            prCount = 1,
            setsByVolumeGroup = mapOf(0 to 6, 2 to 6, 4 to 6),
            isDeload = false,
            prHighlights = listOf(
                SessionPrHighlight(
                    exerciseName = "Chest Press convergente / assise",
                    bestSetLabel = "90 kg × 8"
                )
            )
        )

        val detail = WorkoutAnalyticsEngine.buildSessionDetail(snapshot, normalLog)
        assertEquals("PUSH", detail.workoutShortTab)
        assertEquals("SÉANCE 1 : PUSH", detail.workoutTitle)
        assertEquals(3, detail.muscleBreakdown.size)
        assertEquals(0, detail.muscleBreakdown[0].groupIndex)
        assertEquals(6, detail.muscleBreakdown[0].setsCount)
        assertEquals(12, detail.muscleBreakdown[0].weeklyTargetSets)
        assertEquals(2, detail.exercises.size)
        assertEquals(0, detail.exercises[0].exerciseOrigIdx)
        assertEquals(EffortFeeling.TARGET, detail.exercises[0].feeling)
        assertFalse(detail.exercises[0].isDeload)
        assertEquals("90 kg × 8", detail.exercises[0].prLabel)
        assertEquals(2, detail.exercises[1].exerciseOrigIdx)
        assertEquals(2, detail.exercises[1].pulleyRatio)
        assertEquals(EffortFeeling.FAILURE, detail.exercises[1].feeling)
    }

    @Test
    fun buildSessionDetailPrefersMatchingDeloadEntryAndHandlesUnknownWorkout() {
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            records = mapOf(
                "0_0_0" to ExerciseRecord(
                    history = listOf(
                        HistoryEntry(
                            date = "10/12/26",
                            sets = listOf(ArchivedSetEntry("70", "8")),
                            feeling = EffortFeeling.EASY,
                            isDeload = true
                        ),
                        HistoryEntry(
                            date = "10/12/26",
                            sets = listOf(ArchivedSetEntry("90", "8")),
                            feeling = EffortFeeling.TARGET,
                            isDeload = false
                        )
                    )
                )
            )
        )
        val deloadLog = WorkoutSessionLog(
            id = "0_deload",
            workoutIdx = 0,
            completedAtMs = millisAt("2026-12-10", 18),
            dateLabel = "10/12/26",
            isDeload = true
        )
        val deloadDetail = WorkoutAnalyticsEngine.buildSessionDetail(snapshot, deloadLog)
        assertTrue(deloadDetail.exercises.single().isDeload)
        assertEquals("70", deloadDetail.exercises.single().sets.first().kg)

        val invalidLog = WorkoutSessionLog(id = "bad", workoutIdx = 99, dateLabel = "10/12/26")
        val invalidDetail = WorkoutAnalyticsEngine.buildSessionDetail(snapshot, invalidLog)
        assertEquals("SÉANCE", invalidDetail.workoutShortTab)
        assertTrue(invalidDetail.exercises.isEmpty())
        assertTrue(invalidDetail.muscleBreakdown.isEmpty())
    }

    @Test
    fun computePersonalRecordsAggregatesWeightedPulleyBodyweightAndLegacyRecords() {
        val emptySummary = WorkoutAnalyticsEngine.computePersonalRecords(BackupMigrator.createEmptySnapshot())
        assertEquals(0, emptySummary.totalRecords)
        assertTrue(emptySummary.groups.isEmpty())

        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            records = mapOf(
                // PUSH ex 0 v0: weighted with distinct bestWeightDate (10/12/26: 100x5, e1RM 116.7) vs best1RmDate (01/12/26: 95x10, e1RM 126.7)
                "0_0_0" to ExerciseRecord(
                    history = listOf(
                        HistoryEntry(date = "10/12/26", sets = listOf(ArchivedSetEntry("100", "5"))),
                        HistoryEntry(date = "01/12/26", sets = listOf(ArchivedSetEntry("95", "10")))
                    )
                ),
                // PUSH ex 2 v0 (pulley): curRatio=1, history entry recorded in 2:1 -> normalized /2 (40kg in 2:1 = 20kg in 1:1)
                "0_2_0" to ExerciseRecord(
                    pulleyRatio = 1,
                    history = listOf(
                        HistoryEntry(date = "08/12/26", sets = listOf(ArchivedSetEntry("40", "10")), pulleyRatio = 2)
                    )
                ),
                // PULL ex 0 v1 (Tractions PDC): bodyweight reps only
                "1_0_1" to ExerciseRecord(
                    history = listOf(
                        HistoryEntry(date = "09/12/26", sets = listOf(ArchivedSetEntry("", "14"))),
                        HistoryEntry(date = "02/12/26", sets = listOf(ArchivedSetEntry("0", "11")))
                    )
                ),
                // UPPER ex 0 v0: legacy record with empty history, only lastSets + lastDate
                "3_0_0" to ExerciseRecord(
                    lastDate = "04/12/26",
                    lastSets = listOf(ArchivedSetEntry("32", "9"))
                )
            )
        )

        val summary = WorkoutAnalyticsEngine.computePersonalRecords(snapshot)
        assertEquals(4, summary.totalRecords)
        assertEquals(listOf("PUSH", "PULL", "UPPER"), summary.groups.map { it.workoutShortTab })

        val pushBenchPr = summary.groups[0].records.first { it.exerciseOrigIdx == 0 }
        assertEquals(100.0, pushBenchPr.bestWeightKg, 0.01)
        assertEquals("10/12/26", pushBenchPr.bestWeightDate)
        assertEquals("01/12/26", pushBenchPr.best1RmDate)
        assertEquals(2, pushBenchPr.sessionsCount)
        assertFalse(pushBenchPr.isPulley)

        val pushPulleyPr = summary.groups[0].records.first { it.exerciseOrigIdx == 2 }
        assertTrue(pushPulleyPr.isPulley)
        assertEquals(1, pushPulleyPr.pulleyRatio)
        assertEquals(20.0, pushPulleyPr.bestWeightKg, 0.01)
        assertEquals("08/12/26", pushPulleyPr.bestWeightDate)

        val pullPdcPr = summary.groups[1].records.single()
        assertTrue(pullPdcPr.isBodyweightMode)
        assertEquals(14, pullPdcPr.bestReps)
        assertEquals("09/12/26", pullPdcPr.bestWeightDate)
        assertNull(pullPdcPr.best1RmDate)
        assertEquals(2, pullPdcPr.sessionsCount)

        val upperLegacyPr = summary.groups[2].records.single()
        assertEquals(32.0, upperLegacyPr.bestWeightKg, 0.01)
        assertEquals("04/12/26", upperLegacyPr.bestWeightDate)
        assertEquals("04/12/26", upperLegacyPr.best1RmDate)
        assertEquals(1, upperLegacyPr.sessionsCount)
    }

    @Test
    fun computeDashboardBuildsChronologicalEightWeekTrendWithEmptyAndActiveWeeks() {
        // Thursday 2026-12-10 -> current week Monday = 2026-12-07
        // 8 weeks window: 2026-10-19 .. 2026-12-07
        val now = millisAt("2026-12-10", 20)
        val logs = listOf(
            // Current week (2026-12-07): 2 sessions, 7500 kg
            WorkoutSessionLog(
                id = "cur_1",
                workoutIdx = 0,
                completedAtMs = millisAt("2026-12-08", 18),
                totalVolumeKg = 3500.0
            ),
            WorkoutSessionLog(
                id = "cur_2",
                workoutIdx = 1,
                completedAtMs = millisAt("2026-12-10", 19),
                totalVolumeKg = 4000.0
            ),
            // 2 weeks ago (week of 2026-11-23): 1 session, 2800 kg
            WorkoutSessionLog(
                id = "w2_1",
                workoutIdx = 2,
                completedAtMs = millisAt("2026-11-25", 17),
                totalVolumeKg = 2800.0
            ),
            // 7 weeks ago (oldest bucket, week of 2026-10-19): 1 session, 2100 kg
            WorkoutSessionLog(
                id = "w7_1",
                workoutIdx = 3,
                completedAtMs = millisAt("2026-10-21", 18),
                totalVolumeKg = 2100.0
            ),
            // 9 weeks ago (outside 8-week window): ignored
            WorkoutSessionLog(
                id = "old_out",
                workoutIdx = 0,
                completedAtMs = millisAt("2026-10-08", 18),
                totalVolumeKg = 9999.0
            )
        )
        val snapshot = BackupMigrator.createEmptySnapshot().copy(sessionLogs = logs)
        val dashboard = WorkoutAnalyticsEngine.computeDashboard(snapshot, now, zone)
        val trend = dashboard.weeklyTrend

        assertEquals(WorkoutAnalyticsEngine.WEEKLY_TREND_WEEKS, trend.size)
        assertEquals("19/10", trend.first().weekLabel)
        assertEquals(1, trend.first().sessionsCount)
        assertEquals(2100.0, trend.first().totalVolumeKg, 0.01)
        assertFalse(trend.first().isCurrentWeek)

        // Week of 2026-11-23 is index 5
        assertEquals("23/11", trend[5].weekLabel)
        assertEquals(1, trend[5].sessionsCount)
        assertEquals(2800.0, trend[5].totalVolumeKg, 0.01)

        // Empty week (e.g. 2026-11-30 at index 6)
        assertEquals("30/11", trend[6].weekLabel)
        assertEquals(0, trend[6].sessionsCount)
        assertEquals(0.0, trend[6].totalVolumeKg, 0.01)
        assertFalse(trend[6].isCurrentWeek)

        // Current week at index 7
        assertEquals("07/12", trend.last().weekLabel)
        assertEquals(2, trend.last().sessionsCount)
        assertEquals(7500.0, trend.last().totalVolumeKg, 0.01)
        assertTrue(trend.last().isCurrentWeek)
    }

    @Test
    fun computePersonalRecordsDeduplicatesSharedExercisesAndSessionDetailFiltersByWorkoutIdx() {
        val snapshot = BackupMigrator.normalize(
            BackupMigrator.createEmptySnapshot().copy(
                selectedVariants = mapOf("0_2" to 1, "3_0" to 0),
                records = mapOf(
                    "0_2_1" to ExerciseRecord(
                        history = listOf(
                            HistoryEntry(
                                date = "12/12/26",
                                sets = listOf(ArchivedSetEntry("32", "10")),
                                workoutIdx = 0
                            )
                        )
                    ),
                    "3_0_0" to ExerciseRecord(
                        history = listOf(
                            HistoryEntry(
                                date = "12/12/26",
                                sets = listOf(ArchivedSetEntry("34", "8")),
                                workoutIdx = 3
                            )
                        )
                    )
                )
            )
        )

        // PR list contains ONE deduplicated entry for incline_press_db (not 2)
        val prSummary = WorkoutAnalyticsEngine.computePersonalRecords(snapshot)
        assertEquals(1, prSummary.totalRecords)
        assertEquals(1, prSummary.groups.sumOf { it.records.size })

        // Same-day PUSH and UPPER logs show only their own sets
        val pushDetail = WorkoutAnalyticsEngine.buildSessionDetail(
            snapshot,
            WorkoutSessionLog(id = "p", workoutIdx = 0, dateLabel = "12/12/26")
        )
        assertEquals("32", pushDetail.exercises.single().sets.first().kg)

        val upperDetail = WorkoutAnalyticsEngine.buildSessionDetail(
            snapshot,
            WorkoutSessionLog(id = "u", workoutIdx = 3, dateLabel = "12/12/26")
        )
        assertEquals("34", upperDetail.exercises.single().sets.first().kg)
    }

    @Test
    fun ululRotationDashboardAndWidgetKeepStreakAcrossProgramSwitch() {
        val now = millisAt("2026-12-10", 19)
        val ppluLog = WorkoutSessionLog(
            id = "pplu_0",
            workoutIdx = 0,
            completedAtMs = millisAt("2026-12-03", 18),
            dateLabel = "03/12/26",
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6,
            totalVolumeKg = 4500.0,
            setsByVolumeGroup = mapOf(0 to 6, 2 to 6, 4 to 6)
        )
        val snapOnlyPplu = BackupMigrator.createEmptySnapshot().copy(sessionLogs = listOf(ppluLog))

        // Switching to UL + UL with no UL + UL logs opens tab 0 (UPPER A) and preserves streak
        assertEquals(
            0,
            WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(snapOnlyPplu, lastSavedTab = 2, nowMs = now, activeProgram = TrainingProgram.UL_UL)
        )
        val ululWidgetFromPplu = WorkoutAnalyticsEngine.computeWidgetSummary(
            snapshot = snapOnlyPplu,
            nowMs = now,
            zoneId = zone,
            activeProgram = TrainingProgram.UL_UL
        )
        assertEquals(4, ululWidgetFromPplu.nextWorkoutIdx)
        assertEquals("UPPER A", ululWidgetFromPplu.nextWorkoutShortTab)
        assertEquals("ul_ul", ululWidgetFromPplu.activeProgramId)
        assertEquals(4, ululWidgetFromPplu.weeklySessionsTarget)
        assertEquals(1, ululWidgetFromPplu.streakWeeks)
        assertEquals(StreakStatus.AT_RISK, ululWidgetFromPplu.streakStatus)
        assertTrue(ululWidgetFromPplu.completedWorkoutIndicesThisWeek.isEmpty())

        // Add UL + UL UPPER A (4) log this week -> next is LOWER A (5, local tab 1), streak secured
        val ululLog = WorkoutSessionLog(
            id = "ulul_4",
            workoutIdx = 4,
            completedAtMs = millisAt("2026-12-08", 18),
            dateLabel = "08/12/26",
            completedSets = 21,
            totalSets = 21,
            exercisesCount = 7,
            totalVolumeKg = 5200.0,
            setsByVolumeGroup = mapOf(0 to 6, 1 to 6, 2 to 3, 3 to 3, 4 to 3)
        )
        val mixedSnap = snapOnlyPplu.copy(sessionLogs = listOf(ululLog, ppluLog))
        assertEquals(
            1,
            WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(mixedSnap, lastSavedTab = 0, nowMs = now, activeProgram = TrainingProgram.UL_UL)
        )
        val ululDash = WorkoutAnalyticsEngine.computeDashboard(mixedSnap, now, zone, activeProgram = TrainingProgram.UL_UL)
        assertEquals(2, ululDash.streakWeeks)
        assertEquals(1, ululDash.sessionsThisWeek)
        assertEquals(9, ululDash.weeklyVolume[0].targetSets)
        assertEquals(6, ululDash.weeklyVolume[0].actualSets)
        assertEquals(75, ululDash.weeklyVolume.sumOf { it.targetSets })

        // Active LOWER B (7) session wins in UL + UL
        val activeLowerB = mixedSnap.copy(sessionStartTimes = mapOf("7" to (now - 10 * 60_000L)))
        assertEquals(
            3,
            WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(activeLowerB, lastSavedTab = 0, nowMs = now, activeProgram = TrainingProgram.UL_UL)
        )
        val ululActiveWidget = WorkoutAnalyticsEngine.computeWidgetSummary(
            snapshot = activeLowerB,
            nowMs = now,
            zoneId = zone,
            activeProgram = TrainingProgram.UL_UL
        )
        assertEquals(7, ululActiveWidget.nextWorkoutIdx)
        assertEquals("LOWER B", ululActiveWidget.nextWorkoutShortTab)
        assertTrue(ululActiveWidget.isSessionInProgress)
        assertEquals(setOf(4), ululActiveWidget.completedWorkoutIndicesThisWeek)
    }
}
