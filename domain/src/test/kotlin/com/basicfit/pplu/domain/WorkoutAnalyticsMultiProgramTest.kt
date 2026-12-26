package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class WorkoutAnalyticsMultiProgramTest {

    private val zone = ZoneId.of("Europe/Paris")

    private fun millisAt(date: String, hour: Int = 18): Long {
        return LocalDate.parse(date).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    }

    @Test
    fun dashboardStreakCalendarTrendDurationAndTonnageAreIdenticalAcrossProgramSwitch() {
        val now = millisAt("2026-12-10", 20)
        val logs = listOf(
            // Current week mixed: PPL+U PUSH (Tue) + UL+UL UPPER A (Thu)
            WorkoutSessionLog(
                id = "ulul_ua_thu",
                workoutIdx = 4,
                completedAtMs = millisAt("2026-12-10", 19),
                dateLabel = "10/12/26",
                durationMin = 55,
                completedSets = 21,
                totalSets = 21,
                exercisesCount = 7,
                totalVolumeKg = 5200.0,
                setsByVolumeGroup = mapOf(0 to 6, 1 to 6, 2 to 3, 3 to 3, 4 to 3)
            ),
            WorkoutSessionLog(
                id = "pplu_push_tue",
                workoutIdx = 0,
                completedAtMs = millisAt("2026-12-08", 18),
                dateLabel = "08/12/26",
                durationMin = 45,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 4000.0,
                setsByVolumeGroup = mapOf(0 to 6, 2 to 6, 4 to 6)
            ),
            // Last week within 7 days: UL+UL LOWER A (Sat 2026-12-05)
            WorkoutSessionLog(
                id = "ulul_la_sat",
                workoutIdx = 5,
                completedAtMs = millisAt("2026-12-05", 10),
                dateLabel = "05/12/26",
                durationMin = 50,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 6000.0,
                setsByVolumeGroup = mapOf(5 to 9, 6 to 9)
            ),
            // 2 weeks ago: PPL+U PULL
            WorkoutSessionLog(
                id = "pplu_pull_w2",
                workoutIdx = 1,
                completedAtMs = millisAt("2026-11-26", 18),
                dateLabel = "26/11/26",
                durationMin = 50,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 4800.0
            )
        )
        val snap = BackupMigrator.createEmptySnapshot().copy(sessionLogs = logs)

        val ppluDash = WorkoutAnalyticsEngine.computeDashboard(snap, now, zone, TrainingProgram.PPL_U)
        val ululDash = WorkoutAnalyticsEngine.computeDashboard(snap, now, zone, TrainingProgram.UL_UL)

        assertEquals(2, ppluDash.sessionsThisWeek)
        assertEquals(3, ppluDash.streakWeeks)
        assertEquals(50, ppluDash.averageDurationMin)
        assertEquals(15200.0, ppluDash.volume7DaysKg, 0.01)

        assertEquals(ppluDash.sessionsThisWeek, ululDash.sessionsThisWeek)
        assertEquals(ppluDash.streakWeeks, ululDash.streakWeeks)
        assertEquals(ppluDash.averageDurationMin, ululDash.averageDurationMin)
        assertEquals(ppluDash.volume7DaysKg, ululDash.volume7DaysKg, 0.001)
        assertEquals(ppluDash.calendarDays, ululDash.calendarDays)
        assertEquals(ppluDash.weeklyTrend, ululDash.weeklyTrend)
        assertEquals(ppluDash.recentLogs, ululDash.recentLogs)
        assertEquals(ppluDash.logsByEpochDay, ululDash.logsByEpochDay)

        // Volume 7j sums sets from both programs (Pecs: 6+6=12, Back: 6, Shoulders: 6+3=9, Biceps: 3, Triceps: 6+3=9, Quads: 9, Ischios: 9)
        assertEquals(listOf(12, 6, 9, 3, 9, 9, 9), ppluDash.weeklyVolume.map { it.actualSets })
        assertEquals(listOf(12, 6, 9, 3, 9, 9, 9), ululDash.weeklyVolume.map { it.actualSets })
        assertEquals(78, ppluDash.weeklyVolume.sumOf { it.targetSets })
        assertEquals(75, ululDash.weeklyVolume.sumOf { it.targetSets })
    }

    @Test
    fun sessionDetailIsFaithfulBothWaysIncludesNotesAndPreventsLegacyLeakIntoUlUl() {
        val snap = BackupMigrator.createEmptySnapshot().copy(
            exercisePerformances = mapOf(
                "chest_press_machine" to ExercisePerformance(
                    note = "Siège cran 2",
                    history = listOf(
                        HistoryEntry(
                            date = "10/12/26",
                            sets = listOf(ArchivedSetEntry("90", "8")),
                            feeling = EffortFeeling.TARGET,
                            workoutIdx = 4
                        ),
                        HistoryEntry(
                            date = "10/12/26",
                            sets = listOf(ArchivedSetEntry("90", "8")),
                            feeling = EffortFeeling.EASY,
                            workoutIdx = 0
                        ),
                        HistoryEntry(
                            date = "09/12/26",
                            sets = listOf(ArchivedSetEntry("85", "8")),
                            workoutIdx = null
                        )
                    )
                )
            )
        )

        val pushDetail = WorkoutAnalyticsEngine.buildSessionDetail(
            snap,
            WorkoutSessionLog(
                id = "p_10",
                workoutIdx = 0,
                dateLabel = "10/12/26",
                setsByVolumeGroup = mapOf(0 to 3)
            )
        )
        assertEquals("PUSH", pushDetail.workoutShortTab)
        assertEquals(EffortFeeling.EASY, pushDetail.exercises.single().feeling)
        assertEquals("Siège cran 2", pushDetail.exercises.single().note)

        val upperADetail = WorkoutAnalyticsEngine.buildSessionDetail(
            snap,
            WorkoutSessionLog(
                id = "ua_10",
                workoutIdx = 4,
                dateLabel = "10/12/26",
                setsByVolumeGroup = mapOf(0 to 3)
            )
        )
        assertEquals("UPPER A", upperADetail.workoutShortTab)
        assertEquals(EffortFeeling.TARGET, upperADetail.exercises.single().feeling)
        assertEquals("Siège cran 2", upperADetail.exercises.single().note)

        // Legacy null workoutIdx entry resolves for PPL+U (PUSH) but NEVER leaks into UL+UL (UPPER A)
        val legacyPushDetail = WorkoutAnalyticsEngine.buildSessionDetail(
            snap,
            WorkoutSessionLog(id = "p_09", workoutIdx = 0, dateLabel = "09/12/26")
        )
        assertEquals(1, legacyPushDetail.exercises.size)
        assertEquals("85", legacyPushDetail.exercises.single().sets.first().kg)

        val legacyUpperADetail = WorkoutAnalyticsEngine.buildSessionDetail(
            snap,
            WorkoutSessionLog(id = "ua_09", workoutIdx = 4, dateLabel = "09/12/26")
        )
        assertTrue(legacyUpperADetail.exercises.isEmpty())
    }

    @Test
    fun personalRecordsUnifySharedAndProgramSpecificExercisesAndPickRecentActiveSlot() {
        val snap = BackupMigrator.createEmptySnapshot().copy(
            exercisePerformances = mapOf(
                // Shared exercise used in PUSH (0) and UPPER A (4); latest overall is PUSH (0), earlier is UPPER A (4)
                "chest_press_machine" to ExercisePerformance(
                    history = listOf(
                        HistoryEntry(
                            date = "12/12/26",
                            sets = listOf(ArchivedSetEntry("95", "8")),
                            workoutIdx = 0
                        ),
                        HistoryEntry(
                            date = "08/12/26",
                            sets = listOf(ArchivedSetEntry("90", "8")),
                            workoutIdx = 4
                        )
                    )
                ),
                // Shared exercise used in PULL (1) and UPPER B (6)
                "wide_cable_row" to ExercisePerformance(
                    pulleyRatio = 1,
                    history = listOf(
                        HistoryEntry(
                            date = "11/12/26",
                            sets = listOf(ArchivedSetEntry("60", "10")),
                            pulleyRatio = 2,
                            workoutIdx = 1
                        ),
                        HistoryEntry(
                            date = "09/12/26",
                            sets = listOf(ArchivedSetEntry("28", "10")),
                            pulleyRatio = 1,
                            workoutIdx = 6
                        )
                    )
                ),
                // PPL+U exclusive exercise
                "pec_deck" to ExercisePerformance(
                    history = listOf(
                        HistoryEntry(
                            date = "07/12/26",
                            sets = listOf(ArchivedSetEntry("50", "12")),
                            workoutIdx = 3
                        )
                    )
                ),
                // PPL+U exclusive exercise
                "hammer_curl_cable" to ExercisePerformance(
                    pulleyRatio = 1,
                    history = listOf(
                        HistoryEntry(
                            date = "06/12/26",
                            sets = listOf(ArchivedSetEntry("25", "12")),
                            pulleyRatio = 1,
                            workoutIdx = 1
                        )
                    )
                )
            )
        )

        val ululPrs = WorkoutAnalyticsEngine.computePersonalRecords(snap, TrainingProgram.UL_UL)
        assertEquals(4, ululPrs.totalRecords)
        val allUlulRecords = ululPrs.groups.flatMap { it.records }
        assertEquals(
            setOf("chest_press_machine", "wide_cable_row", "pec_deck", "hammer_curl_cable"),
            allUlulRecords.map { it.exerciseId }.toSet()
        )
        // Shared exercises pick their most recent slot in active program (UL+UL)
        assertEquals(4, allUlulRecords.first { it.exerciseId == "chest_press_machine" }.workoutIdx)
        assertEquals(6, allUlulRecords.first { it.exerciseId == "wide_cable_row" }.workoutIdx)
        // Pulley normalization preserved (60 kg 2:1 -> 30 kg 1:1 > 28 kg 1:1)
        assertEquals(30.0, allUlulRecords.first { it.exerciseId == "wide_cable_row" }.bestWeightKg, 0.01)
        // PPL+U exclusive records remain accessible after switching to UL+UL
        assertEquals(3, allUlulRecords.first { it.exerciseId == "pec_deck" }.workoutIdx)
        assertEquals(1, allUlulRecords.first { it.exerciseId == "hammer_curl_cable" }.workoutIdx)
        // Active program groups ordered first (UPPER A, UPPER B, then PULL, UPPER)
        assertEquals(listOf("UPPER A", "UPPER B", "PULL", "UPPER"), ululPrs.groups.map { it.workoutShortTab })
    }

    @Test
    fun deloadCycleCountsSessionsAcrossBothProgramsAndRespectsCustomThreshold() {
        val activatedAt = millisAt("2026-12-01", 9)
        val dayMs = 24L * 60L * 60L * 1000L
        val mixedDeloadLogs = listOf(
            WorkoutSessionLog(id = "d_p0", workoutIdx = 0, completedAtMs = activatedAt + dayMs, isDeload = true),
            WorkoutSessionLog(id = "d_p1", workoutIdx = 1, completedAtMs = activatedAt + 2 * dayMs, isDeload = true),
            WorkoutSessionLog(id = "d_u4", workoutIdx = 4, completedAtMs = activatedAt + 3 * dayMs, isDeload = true),
            WorkoutSessionLog(id = "d_u5", workoutIdx = 5, completedAtMs = activatedAt + 4 * dayMs, isDeload = true),
            WorkoutSessionLog(id = "d_bad", workoutIdx = 99, completedAtMs = activatedAt + 4 * dayMs, isDeload = true)
        )
        val snap = BackupMigrator.createEmptySnapshot().copy(sessionLogs = mixedDeloadLogs)
        val deload = DeloadConfig(enabled = true, activatedAtMs = activatedAt)

        val status4 = WorkoutAnalyticsEngine.evaluateDeloadCompletion(
            snapshot = snap,
            deload = deload,
            nowMs = activatedAt + 4 * dayMs,
            cycleSessionsThreshold = 4
        )
        assertTrue(status4.shouldSuggestExit)
        assertEquals(4, status4.deloadSessionsCount)
        assertEquals(4, status4.cycleSessionsThreshold)

        val status3 = WorkoutAnalyticsEngine.evaluateDeloadCompletion(
            snapshot = snap,
            deload = deload,
            nowMs = activatedAt + 4 * dayMs,
            cycleSessionsThreshold = 3
        )
        assertTrue(status3.shouldSuggestExit)
        assertEquals(3, status3.cycleSessionsThreshold)

        val status5 = WorkoutAnalyticsEngine.evaluateDeloadCompletion(
            snapshot = snap,
            deload = deload,
            nowMs = activatedAt + 4 * dayMs,
            cycleSessionsThreshold = 5
        )
        assertFalse(status5.shouldSuggestExit)
        assertEquals(4, status5.deloadSessionsCount)
        assertEquals(5, status5.cycleSessionsThreshold)

        val disabled = WorkoutAnalyticsEngine.evaluateDeloadCompletion(
            snapshot = snap,
            deload = DeloadConfig(enabled = false),
            nowMs = activatedAt + 10 * dayMs,
            cycleSessionsThreshold = 5
        )
        assertFalse(disabled.shouldSuggestExit)
        assertEquals(5, disabled.cycleSessionsThreshold)
    }

    @Test
    fun widgetLabelsAndExportTagsMatchPrograms() {
        assertEquals("PPLU", TrainingProgram.PPL_U.exportTag)
        assertEquals("ULUL", TrainingProgram.UL_UL.exportTag)
        assertEquals(
            listOf("PUSH", "PULL", "LEGS", "UPPER"),
            PpluProgram.workoutsFor(TrainingProgram.PPL_U).map { it.displayWidgetLabel() }
        )
        assertEquals(
            listOf("UP A", "LOW A", "UP B", "LOW B"),
            PpluProgram.workoutsFor(TrainingProgram.UL_UL).map { it.displayWidgetLabel() }
        )
    }

    @Test
    fun widgetSummaryRotationAdaptsWhileKeepingGlobalStreak() {
        val now = millisAt("2026-12-10", 20)
        val snap = BackupMigrator.createEmptySnapshot().copy(
            sessionLogs = listOf(
                WorkoutSessionLog(
                    id = "pplu_push_tue",
                    workoutIdx = 0,
                    completedAtMs = millisAt("2026-12-08", 18),
                    dateLabel = "08/12/26",
                    durationMin = 45,
                    completedSets = 18,
                    totalSets = 18,
                    exercisesCount = 6,
                    totalVolumeKg = 4000.0
                ),
                WorkoutSessionLog(
                    id = "pplu_pull_prev_week",
                    workoutIdx = 1,
                    completedAtMs = millisAt("2026-12-02", 18),
                    dateLabel = "02/12/26",
                    durationMin = 50,
                    completedSets = 18,
                    totalSets = 18,
                    exercisesCount = 6,
                    totalVolumeKg = 4800.0
                )
            )
        )

        val ppluSummary = WorkoutAnalyticsEngine.computeWidgetSummary(snap, now, zoneId = zone, activeProgram = TrainingProgram.PPL_U)
        val ululInitial = WorkoutAnalyticsEngine.computeWidgetSummary(snap, now, zoneId = zone, activeProgram = TrainingProgram.UL_UL)

        // Global metrics stay identical across programs (zero streak loss)
        assertEquals(2, ppluSummary.streakWeeks)
        assertEquals(StreakStatus.SECURED_THIS_WEEK, ppluSummary.streakStatus)
        assertEquals(ppluSummary.streakWeeks, ululInitial.streakWeeks)
        assertEquals(ppluSummary.streakStatus, ululInitial.streakStatus)
        assertEquals(ppluSummary.sessionsThisWeek, ululInitial.sessionsThisWeek)
        assertEquals(ppluSummary.volume7DaysKg, ululInitial.volume7DaysKg, 0.001)
        assertEquals(ppluSummary.trainedWeekdaysThisWeek, ululInitial.trainedWeekdaysThisWeek)

        // Rotation follows active program
        assertEquals(1, ppluSummary.nextWorkoutIdx)
        assertEquals("PULL", ppluSummary.nextWorkoutShortTab)
        assertEquals(setOf(0), ppluSummary.completedWorkoutIndicesThisWeek)
        assertEquals(TrainingProgram.PPL_U.id, ppluSummary.activeProgramId)

        assertEquals(4, ululInitial.nextWorkoutIdx)
        assertEquals("UPPER A", ululInitial.nextWorkoutShortTab)
        assertTrue(ululInitial.completedWorkoutIndicesThisWeek.isEmpty())
        assertEquals(TrainingProgram.UL_UL.id, ululInitial.activeProgramId)

        // After logging UPPER A (4), UL+UL rotates to LOWER A (5) while keeping all sessions in global streak/volume
        val snapWithUpperA = snap.copy(
            sessionLogs = snap.sessionLogs + WorkoutSessionLog(
                id = "ulul_ua_thu",
                workoutIdx = 4,
                completedAtMs = millisAt("2026-12-10", 18),
                dateLabel = "10/12/26",
                durationMin = 55,
                completedSets = 21,
                totalSets = 21,
                exercisesCount = 7,
                totalVolumeKg = 5200.0
            )
        )
        val ululNext = WorkoutAnalyticsEngine.computeWidgetSummary(snapWithUpperA, now, zoneId = zone, activeProgram = TrainingProgram.UL_UL)
        assertEquals(5, ululNext.nextWorkoutIdx)
        assertEquals("LOWER A", ululNext.nextWorkoutShortTab)
        assertEquals(setOf(4), ululNext.completedWorkoutIndicesThisWeek)
        assertEquals(2, ululNext.sessionsThisWeek)
        assertEquals(9200.0, ululNext.volume7DaysKg, 0.001)
        assertEquals(2, ululNext.streakWeeks)

        // Active in-progress session in UL+UL takes priority for CTA
        val snapWithActive = snapWithUpperA.copy(
            sessionStartTimes = mapOf("6" to now - 10 * 60_000L)
        )
        val ululActive = WorkoutAnalyticsEngine.computeWidgetSummary(snapWithActive, now, zoneId = zone, activeProgram = TrainingProgram.UL_UL)
        assertTrue(ululActive.isSessionInProgress)
        assertEquals(6, ululActive.nextWorkoutIdx)
        assertEquals("UPPER B", ululActive.nextWorkoutShortTab)
    }

    @Test
    fun midWeekTransitionKeepsEightWeekTrend28DayCalendarStreakAnd7DayVolume() {
        // Sunday 2026-12-13 (end of current week after Mon PPL+U, Thu & Sat UL+UL)
        val now = millisAt("2026-12-13", 20)
        val previousWeeksLogs = (1..8).map { weeksAgo ->
            val date = LocalDate.parse("2026-12-07").minusWeeks(weeksAgo.toLong())
            WorkoutSessionLog(
                id = "pplu_w$weeksAgo",
                workoutIdx = (weeksAgo - 1) % 4,
                completedAtMs = millisAt(date.toString(), 18),
                dateLabel = "${date.dayOfMonth}/${date.monthValue}/26",
                durationMin = 48,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 4500.0
            )
        }
        val currentWeekMixed = listOf(
            WorkoutSessionLog(
                id = "cw_mon_push",
                workoutIdx = 0,
                completedAtMs = millisAt("2026-12-07", 18),
                dateLabel = "07/12/26",
                durationMin = 45,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 4000.0,
                setsByVolumeGroup = mapOf(0 to 6, 2 to 6, 4 to 6)
            ),
            WorkoutSessionLog(
                id = "cw_thu_upper_a",
                workoutIdx = 4,
                completedAtMs = millisAt("2026-12-10", 18),
                dateLabel = "10/12/26",
                durationMin = 55,
                completedSets = 21,
                totalSets = 21,
                exercisesCount = 7,
                totalVolumeKg = 5200.0,
                setsByVolumeGroup = mapOf(0 to 6, 1 to 6, 2 to 3, 3 to 3, 4 to 3)
            ),
            WorkoutSessionLog(
                id = "cw_sat_lower_a",
                workoutIdx = 5,
                completedAtMs = millisAt("2026-12-12", 10),
                dateLabel = "12/12/26",
                durationMin = 50,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 6000.0,
                setsByVolumeGroup = mapOf(5 to 9, 6 to 9)
            )
        )
        val snap = BackupMigrator.createEmptySnapshot().copy(sessionLogs = previousWeeksLogs + currentWeekMixed)

        val ppluDash = WorkoutAnalyticsEngine.computeDashboard(snap, now, zone, TrainingProgram.PPL_U)
        val ululDash = WorkoutAnalyticsEngine.computeDashboard(snap, now, zone, TrainingProgram.UL_UL)

        assertEquals(9, ppluDash.streakWeeks)
        assertEquals(9, ululDash.streakWeeks)
        assertEquals(8, ppluDash.weeklyTrend.size)
        assertEquals(3, ppluDash.weeklyTrend.last().sessionsCount)
        assertEquals(ppluDash.weeklyTrend, ululDash.weeklyTrend)

        assertEquals(28, ppluDash.calendarDays.size)
        assertEquals(ppluDash.calendarDays, ululDash.calendarDays)
        assertEquals(listOf(0), ppluDash.calendarDays.first { it.epochDay == LocalDate.parse("2026-12-07").toEpochDay() }.workoutIndices)
        assertEquals(listOf(4), ppluDash.calendarDays.first { it.epochDay == LocalDate.parse("2026-12-10").toEpochDay() }.workoutIndices)
        assertEquals(listOf(5), ppluDash.calendarDays.first { it.epochDay == LocalDate.parse("2026-12-12").toEpochDay() }.workoutIndices)

        assertEquals(15200.0, ppluDash.volume7DaysKg, 0.01)
        assertEquals(ppluDash.volume7DaysKg, ululDash.volume7DaysKg, 0.01)
        assertEquals(listOf(12, 6, 9, 3, 9, 9, 9), ppluDash.weeklyVolume.map { it.actualSets })
        assertEquals(listOf(12, 6, 9, 3, 9, 9, 9), ululDash.weeklyVolume.map { it.actualSets })
        assertEquals(78, ppluDash.weeklyVolume.sumOf { it.targetSets })
        assertEquals(75, ululDash.weeklyVolume.sumOf { it.targetSets })
    }

    @Test
    fun personalRecordsNeverDuplicateExerciseAcrossMultipleSharedSlots() {
        val snap = BackupMigrator.createEmptySnapshot().copy(
            exercisePerformances = mapOf(
                // Shared across 4 slots: PUSH (0_2_1), UPPER (3_0_0), UPPER A (4_2_1), UPPER B (6_0_0)
                "incline_press_db" to ExercisePerformance(
                    history = listOf(
                        HistoryEntry(date = "22/12/26", sets = listOf(ArchivedSetEntry("38", "8")), workoutIdx = 6),
                        HistoryEntry(date = "18/12/26", sets = listOf(ArchivedSetEntry("36", "8")), workoutIdx = 4),
                        HistoryEntry(date = "14/12/26", sets = listOf(ArchivedSetEntry("34", "8")), workoutIdx = 3),
                        HistoryEntry(date = "10/12/26", sets = listOf(ArchivedSetEntry("32", "8")), workoutIdx = 0)
                    )
                ),
                // Shared across 4 slots with mixed 1:1 / 2:1 pulley ratios
                "lateral_raise_cable" to ExercisePerformance(
                    pulleyRatio = 2,
                    history = listOf(
                        HistoryEntry(date = "21/12/26", sets = listOf(ArchivedSetEntry("24", "12")), pulleyRatio = 2, workoutIdx = 4),
                        HistoryEntry(date = "12/12/26", sets = listOf(ArchivedSetEntry("10", "12")), pulleyRatio = 1, workoutIdx = 0)
                    )
                )
            )
        )

        val ppluRecords = WorkoutAnalyticsEngine.computePersonalRecords(snap, TrainingProgram.PPL_U).groups.flatMap { it.records }
        val ululRecords = WorkoutAnalyticsEngine.computePersonalRecords(snap, TrainingProgram.UL_UL).groups.flatMap { it.records }

        assertEquals(2, ppluRecords.size)
        assertEquals(2, ululRecords.size)
        assertEquals(ppluRecords.size, ppluRecords.map { it.exerciseId }.distinct().size)
        assertEquals(ululRecords.size, ululRecords.map { it.exerciseId }.distinct().size)

        assertEquals(38.0, ppluRecords.first { it.exerciseId == "incline_press_db" }.bestWeightKg, 0.01)
        assertEquals(38.0, ululRecords.first { it.exerciseId == "incline_press_db" }.bestWeightKg, 0.01)
        assertEquals(3, ppluRecords.first { it.exerciseId == "incline_press_db" }.workoutIdx)
        assertEquals(6, ululRecords.first { it.exerciseId == "incline_press_db" }.workoutIdx)

        // Normalized to active pulleyRatio (2:1): 24 kg (2:1) > 10 kg (1:1 -> 20 kg 2:1)
        assertEquals(24.0, ppluRecords.first { it.exerciseId == "lateral_raise_cable" }.bestWeightKg, 0.01)
        assertEquals(24.0, ululRecords.first { it.exerciseId == "lateral_raise_cable" }.bestWeightKg, 0.01)
        assertEquals(2, ppluRecords.first { it.exerciseId == "lateral_raise_cable" }.pulleyRatio)
        assertEquals(2, ululRecords.first { it.exerciseId == "lateral_raise_cable" }.pulleyRatio)
        assertEquals(0, ppluRecords.first { it.exerciseId == "lateral_raise_cable" }.workoutIdx)
        assertEquals(4, ululRecords.first { it.exerciseId == "lateral_raise_cable" }.workoutIdx)
    }
}
