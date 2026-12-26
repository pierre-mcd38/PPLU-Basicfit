package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.EffortFeeling
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSnapshotMergerTest {

    @Test
    fun safeMergeDraftsPreservesOrAdoptsFeelingAndRejectsInvalidInput() {
        assertTrue(BackupMigrator.parseAndPrepareImport("").isFailure)
        assertTrue(BackupMigrator.parseAndPrepareImport("not json").isFailure)

        val local = BackupMigrator.parseAndPrepareImport(
            """
            {
              "version": 9,
              "updatedAt": 100,
              "exercisePerformances": {},
              "sessionDrafts": {
                "0_0_0": {
                  "currentSets": [{"kg": "80", "reps": "8", "done": true}],
                  "currentFeeling": "EASY"
                },
                "0_1_0": {
                  "currentSets": [{"kg": "30", "reps": "10", "done": false}]
                }
              }
            }
            """.trimIndent()
        ).getOrThrow().snapshot

        val incoming = BackupMigrator.parseAndPrepareImport(
            """
            {
              "version": 9,
              "updatedAt": 200,
              "exercisePerformances": {},
              "sessionDrafts": {
                "0_0_0": {
                  "currentSets": [{"kg": "85", "reps": "8", "done": true}]
                },
                "0_1_0": {
                  "currentSets": [],
                  "currentFeeling": "FAILURE"
                }
              }
            }
            """.trimIndent()
        ).getOrThrow().snapshot

        val merged = BackupMigrator.mergeSnapshots(local, incoming)
        assertEquals("85", merged.recordFor(0, 0, 0).currentSets[0].kg)
        assertEquals(EffortFeeling.EASY, merged.recordFor(0, 0, 0).currentFeeling)
        assertEquals("30", merged.recordFor(0, 1, 0).currentSets[0].kg)
        assertEquals(EffortFeeling.FAILURE, merged.recordFor(0, 1, 0).currentFeeling)
    }
}
