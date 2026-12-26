package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.ExercisePerformanceMerger
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.TrainingProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMigratorMultiProgramTest {

    @Test
    fun legacyBackupsDefaultToPplUAndUlUlRoundTripsWithSharedPerformances() {
        val legacyV9NoProgram = """
            {
              "version": 9,
              "updatedAt": 1234,
              "exercisePerformances": {
                "chest_press_machine": {
                  "lastSets": [{"kg": "85", "reps": "8"}],
                  "lastDate": "20/12/26"
                }
              }
            }
        """.trimIndent()
        val legacyPrepared = BackupMigrator.parseAndPrepareImport(legacyV9NoProgram).getOrThrow()
        assertEquals(TrainingProgram.PPL_U, legacyPrepared.preview.activeProgram)
        assertEquals(TrainingProgram.PPL_U, legacyPrepared.snapshot.resolvedActiveProgram())

        val ululV9 = """
            {
              "version": 9,
              "updatedAt": 5678,
              "activeProgram": "ul_ul",
              "selectedVariants": {
                "4_0": 1,
                "7_0": 2
              },
              "exerciseOrder": {
                "4": [1, 0, 3, 2, 4, 5, 6],
                "7": [0, 1, 2, 4, 3]
              },
              "exercisePerformances": {
                "chest_press_machine": {
                  "lastSets": [{"kg": "90", "reps": "8"}],
                  "lastDate": "24/12/26",
                  "note": "Siège cran 2"
                }
              },
              "sessionDrafts": {
                "4_0_0": {
                  "currentSets": [{"kg": "92.5", "reps": "6", "done": true}]
                }
              },
              "sessionLogs": [
                {
                  "id": "4_5678",
                  "workoutIdx": 4,
                  "completedAtMs": 5678,
                  "dateLabel": "24/12/26",
                  "completedSets": 21,
                  "totalSets": 21,
                  "exercisesCount": 7
                }
              ]
            }
        """.trimIndent()
        val preparedUlUl = BackupMigrator.parseAndPrepareImport(ululV9).getOrThrow()
        assertEquals(TrainingProgram.UL_UL, preparedUlUl.preview.activeProgram)
        assertEquals(TrainingProgram.UL_UL, preparedUlUl.snapshot.resolvedActiveProgram())
        assertEquals(listOf(1, 0, 3, 2, 4, 5, 6), preparedUlUl.snapshot.exerciseOrder["4"])
        assertEquals(listOf(0, 1, 2, 4, 3), preparedUlUl.snapshot.exerciseOrder["7"])
        assertEquals(1, preparedUlUl.snapshot.selectedVariants["4_0"])
        assertEquals(2, preparedUlUl.snapshot.selectedVariants["7_0"])
        assertEquals(1, preparedUlUl.snapshot.sessionLogs.size)
        assertEquals("90", preparedUlUl.snapshot.recordFor(0, 0, 0).lastSets[0].kg)
        assertEquals("92.5", preparedUlUl.snapshot.recordFor(4, 0, 0).currentSets[0].kg)
        assertTrue(preparedUlUl.snapshot.recordFor(0, 0, 0).currentSets.isEmpty())

        val reEncoded = BackupMigrator.encodeToJson(preparedUlUl.snapshot)
        assertTrue(reEncoded.contains("\"activeProgram\": \"ul_ul\""))
        val reParsed = BackupMigrator.parseAndPrepareImport(reEncoded).getOrThrow()
        assertEquals(preparedUlUl.snapshot, reParsed.snapshot)
    }

    @Test
    fun migrateV8ToV9TagsLegacyHistoryEntriesWithOriginWorkoutIdx() {
        val v8Json = """
            {
              "version": 8,
              "updatedAt": 4200,
              "records": {
                "0_2_1": {
                  "lastSets": [{"kg": "32", "reps": "10"}],
                  "lastDate": "10/12/26",
                  "history": [
                    {"date": "10/12/26", "sets": [{"kg": "32", "reps": "10"}]}
                  ]
                },
                "3_0_0": {
                  "lastSets": [{"kg": "34", "reps": "8"}],
                  "lastDate": "12/12/26",
                  "history": [
                    {"date": "12/12/26", "sets": [{"kg": "34", "reps": "8"}]}
                  ]
                }
              }
            }
        """.trimIndent()
        val prepared = BackupMigrator.parseAndPrepareImport(v8Json).getOrThrow()
        val history = prepared.snapshot.exercisePerformances["incline_press_db"]?.history.orEmpty()
        assertEquals(2, history.size)
        assertEquals(3, history[0].workoutIdx)
        assertEquals("12/12/26", history[0].date)
        assertEquals(0, history[1].workoutIdx)
        assertEquals("10/12/26", history[1].date)
    }

    @Test
    fun mergeHistoryListsKeepsSameDayIdenticalSetsFromDistinctWorkoutsAndDeduplicatesMatching() {
        val sharedSets = listOf(ArchivedSetEntry("80", "8"), ArchivedSetEntry("80", "8"))
        val pushEntry = HistoryEntry(
            date = "20/12/26",
            sets = sharedSets,
            feeling = EffortFeeling.TARGET,
            workoutIdx = 0
        )
        val upperAEntry = HistoryEntry(
            date = "20/12/26",
            sets = sharedSets,
            feeling = EffortFeeling.TARGET,
            workoutIdx = 4
        )
        val legacyNullEntry = HistoryEntry(
            date = "20/12/26",
            sets = sharedSets,
            feeling = EffortFeeling.TARGET,
            workoutIdx = null
        )

        val distinctMerged = ExercisePerformanceMerger.mergeHistoryLists(
            primary = listOf(upperAEntry),
            secondary = listOf(pushEntry)
        )
        assertEquals(2, distinctMerged.size)
        assertEquals(setOf(0, 4), distinctMerged.map { it.workoutIdx }.toSet())

        val nullToTagged = ExercisePerformanceMerger.mergeHistoryLists(
            primary = listOf(legacyNullEntry),
            secondary = listOf(pushEntry)
        )
        assertEquals(1, nullToTagged.size)
        assertEquals(0, nullToTagged.single().workoutIdx)

        val taggedToNull = ExercisePerformanceMerger.mergeHistoryLists(
            primary = listOf(pushEntry),
            secondary = listOf(legacyNullEntry)
        )
        assertEquals(1, taggedToNull.size)
        assertEquals(0, taggedToNull.single().workoutIdx)

        val duplicateSameWorkout = ExercisePerformanceMerger.mergeHistoryLists(
            primary = listOf(pushEntry),
            secondary = listOf(pushEntry)
        )
        assertEquals(1, duplicateSameWorkout.size)
        assertEquals(0, duplicateSameWorkout.single().workoutIdx)

        val duplicateNulls = ExercisePerformanceMerger.mergeHistoryLists(
            primary = listOf(legacyNullEntry),
            secondary = listOf(legacyNullEntry)
        )
        assertEquals(1, duplicateNulls.size)
        assertEquals(null, duplicateNulls.single().workoutIdx)
    }

    @Test
    fun legacyV5V6V7V8DefaultToPplUAndMergeCleanlyIntoUlUlSnapshot() {
        val localUlUl = BackupMigrator.parseAndPrepareImport(
            """
            {
              "version": 9,
              "updatedAt": 2000,
              "activeProgram": "ul_ul",
              "selectedVariants": {"4_0": 1},
              "exerciseOrder": {"4": [1, 0, 2, 3, 4, 5, 6]},
              "exercisePerformances": {
                "chest_press_machine": {
                  "lastSets": [{"kg": "90", "reps": "8"}],
                  "lastDate": "24/12/26",
                  "history": [{"date": "24/12/26", "sets": [{"kg": "90", "reps": "8"}], "workoutIdx": 4}]
                }
              },
              "sessionDrafts": {
                "4_0_1": {"currentSets": [{"kg": "40", "reps": "8", "done": true}]}
              },
              "sessionLogs": [
                {"id": "4_2000", "workoutIdx": 4, "completedAtMs": 2000, "dateLabel": "24/12/26", "completedSets": 21, "totalSets": 21, "exercisesCount": 7}
              ]
            }
            """.trimIndent()
        ).getOrThrow().snapshot

        val legacyBackups = listOf(
            """{"version": 5, "updatedAt": 1100, "selectedVariants": {"0_1": 1}, "records": {"0_1_1": {"note": "v5"}}}""",
            """{"version": 6, "updatedAt": 1200, "records": {"0_4_0": {"history": [{"date": "05/12/26", "sets": [{"kg": "35", "reps": "10"}]}]}}}""",
            """{"version": 7, "updatedAt": 1300, "records": {"3_6_2": {"history": [{"date": "10/12/26", "sets": [{"kg": "37.5", "reps": "10"}]}]}}}""",
            """{"version": 8, "updatedAt": 2100, "records": {"0_0_0": {"history": [{"date": "15/12/26", "sets": [{"kg": "82.5", "reps": "8"}]}]}}, "sessionDrafts": {}, "sessionLogs": [{"id": "0_2100", "workoutIdx": 0, "completedAtMs": 2100, "dateLabel": "15/12/26", "completedSets": 18, "totalSets": 18, "exercisesCount": 6}]}"""
        )

        var merged = localUlUl
        legacyBackups.forEach { raw ->
            val prepared = BackupMigrator.parseAndPrepareImport(raw).getOrThrow()
            assertEquals(TrainingProgram.PPL_U, prepared.preview.activeProgram)
            merged = BackupMigrator.mergeSnapshots(merged, prepared.snapshot)
        }

        assertEquals(TrainingProgram.UL_UL, merged.resolvedActiveProgram())
        assertEquals(1, merged.selectedVariants["4_0"])
        assertEquals(0, merged.selectedVariants["0_2"])
        assertEquals(listOf(1, 0, 2, 3, 4, 5, 6), merged.exerciseOrder["4"])
        assertEquals("40", merged.recordFor(4, 0, 1).currentSets[0].kg)
        assertEquals(listOf("24/12/26", "15/12/26"), merged.recordFor(0, 0, 0).history.map { it.date })
        assertEquals(listOf("10/12/26", "05/12/26"), merged.recordFor(0, 5, 0).history.map { it.date })
        assertEquals(setOf("4_2000", "0_2100"), merged.sessionLogs.map { it.id }.toSet())
    }
}
