package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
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
}
