package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetValidationEngineTest {

    @Test
    fun toggleSetDoneAutoFillsFromPreviousOrLastAndRequestsTimer() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 x 6-8, rest 180
        val v = ex.variants[0]
        val rec = ExerciseRecord(
            currentSets = listOf(
                CurrentSetEntry("80", "8", true),
                CurrentSetEntry("", "", false),
                CurrentSetEntry("", "", false)
            ),
            lastSets = listOf(
                ArchivedSetEntry("77.5", "8"),
                ArchivedSetEntry("77.5", "7"),
                ArchivedSetEntry("77.5", "6")
            )
        )

        val res = SetValidationEngine.toggleSetDone(ex, v, rec, 1)
        assertTrue(res.nowDone)
        assertTrue(res.shouldStartRestTimer)
        assertEquals(180, res.restSec)
        // S2 takes S1's kg ("80") and lastSets[1].reps ("7")
        assertEquals("80", res.updatedRecord.currentSets[1].kg)
        assertEquals("7", res.updatedRecord.currentSets[1].reps)
        assertTrue(res.updatedRecord.currentSets[1].done)

        // Toggling again unchecks without timer
        val unchecked = SetValidationEngine.toggleSetDone(ex, v, res.updatedRecord, 1)
        assertFalse(unchecked.nowDone)
        assertFalse(unchecked.shouldStartRestTimer)
        assertFalse(unchecked.updatedRecord.currentSets[1].done)
    }

    @Test
    fun archiveWorkoutSessionMovesCurrentToLastAndHistory() {
        val empty = BackupMigrator.createEmptySnapshot()
        val withData = empty.copy(
            sessionStartTimes = mapOf("1" to 1000L),
            records = mapOf(
                "1_0_0" to ExerciseRecord(
                    currentSets = listOf(
                        CurrentSetEntry("60", "10", true),
                        CurrentSetEntry("60", "9", true),
                        CurrentSetEntry("60", "8", true)
                    ),
                    pulleyRatio = 2
                )
            )
        )

        val result = SetValidationEngine.archiveWorkoutSession(
            snapshot = withData,
            workoutIdx = 1,
            todayDateLabel = "09/12/26",
            nowMs = 5000L
        )
        assertEquals(1, result.archivedExercisesCount)
        assertNull(result.updatedSnapshot.sessionStartTimes["1"])
        val rec = requireNotNull(result.updatedSnapshot.records["1_0_0"])
        assertEquals("09/12/26", rec.lastDate)
        assertEquals(2, rec.lastPulleyRatio)
        assertEquals(1, rec.history.size)
        assertEquals("60", rec.lastSets[0].kg)
        assertTrue(rec.currentSets.all { it.kg.isEmpty() && it.reps.isEmpty() && !it.done })
    }

    @Test
    fun computesPrAndChronologicalHistoryPoints() {
        val v = PpluProgram.variantAt(1, 0, 0) // pulley
        val rec = ExerciseRecord(
            pulleyRatio = 2,
            history = listOf(
                HistoryEntry("08/12/26", listOf(ArchivedSetEntry("50", "8")), pulleyRatio = 2),
                HistoryEntry("01/12/26", listOf(ArchivedSetEntry("22.5", "8")), pulleyRatio = 1)
            ),
            currentSets = listOf(CurrentSetEntry("55", "8", true))
        )
        val (pr, points) = SetValidationEngine.computePrAndHistoryPoints(v, rec)
        assertEquals(2, points.size)
        // Chronological order: 01/12/26 (22.5 * 2 = 45kg) -> 08/12/26 (50kg)
        assertEquals("01/12/26", points[0].dateLabel)
        assertEquals(45.0, points[0].maxKgNormalized, 0.001)
        assertEquals("08/12/26", points[1].dateLabel)
        assertEquals(50.0, points[1].maxKgNormalized, 0.001)
        assertTrue(pr.currentBeatsPr)
    }
}
