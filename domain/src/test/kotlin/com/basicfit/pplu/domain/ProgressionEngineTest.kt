package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionEngineTest {

    @Test
    fun suggestsWeightIncreaseWhenAllSetsReachRepMax() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 x 6-8
        val v = ex.variants[0] // non-pulley
        val rec = ExerciseRecord(
            lastSets = listOf(
                ArchivedSetEntry("80", "8"),
                ArchivedSetEntry("80", "8"),
                ArchivedSetEntry("80", "8")
            )
        )
        val advice = ProgressionEngine.getAdvice(ex, v, rec)
        assertTrue(advice is ProgressionAdvice.UpWeight)
        val up = advice as ProgressionAdvice.UpWeight
        assertEquals(82.5, up.nextKg!!, 0.001)
        assertEquals(2.5, up.stepKg, 0.001)
        assertEquals(6, up.targetRepMin)
    }

    @Test
    fun suggestsPlus5KgOnDoublePulleyRatio() {
        val ex = PpluProgram.exerciseAt(1, 0)!! // 3 x 8-10, Tirage vertical (poulie)
        val v = ex.variants[0]
        val rec = ExerciseRecord(
            lastSets = listOf(
                ArchivedSetEntry("25", "10"),
                ArchivedSetEntry("25", "10"),
                ArchivedSetEntry("25", "10")
            ),
            pulleyRatio = 2,
            lastPulleyRatio = 1
        )
        val advice = ProgressionEngine.getAdvice(ex, v, rec) as ProgressionAdvice.UpWeight
        // 25 kg in 1:1 converts to 50 kg in 2:1, + 5 kg = 55 kg
        assertEquals(55.0, advice.nextKg!!, 0.001)
        assertEquals(5.0, advice.stepKg, 0.001)
    }

    @Test
    fun suggestsUpRepsWhenBelowRepMaxOrNullWhenEmpty() {
        val ex = PpluProgram.exerciseAt(0, 0)!!
        val v = ex.variants[0]
        assertNull(ProgressionEngine.getAdvice(ex, v, ExerciseRecord()))

        val rec = ExerciseRecord(
            lastSets = listOf(
                ArchivedSetEntry("80", "8"),
                ArchivedSetEntry("80", "7"),
                ArchivedSetEntry("80", "7")
            )
        )
        val advice = ProgressionEngine.getAdvice(ex, v, rec)
        assertTrue(advice is ProgressionAdvice.UpReps)
        assertEquals(8, (advice as ProgressionAdvice.UpReps).targetRepMax)
    }

    @Test
    fun usesCustomWeightIncrementPerVariantOverDefault() {
        val ex = PpluProgram.exerciseAt(0, 0)!!
        val v = ex.variants[0]
        val rec7 = ExerciseRecord(
            weightIncrementKg = 7.0,
            lastSets = listOf(
                ArchivedSetEntry("49", "8"),
                ArchivedSetEntry("49", "8"),
                ArchivedSetEntry("49", "8")
            )
        )
        val advice7 = ProgressionEngine.getAdvice(ex, v, rec7) as ProgressionAdvice.UpWeight
        assertEquals(56.0, advice7.nextKg!!, 0.001)
        assertEquals(7.0, advice7.stepKg, 0.001)

        val rec125 = rec7.copy(
            weightIncrementKg = 1.25,
            lastSets = listOf(
                ArchivedSetEntry("20", "8"),
                ArchivedSetEntry("20", "8"),
                ArchivedSetEntry("20", "8")
            )
        )
        val advice125 = ProgressionEngine.getAdvice(ex, v, rec125) as ProgressionAdvice.UpWeight
        assertEquals(21.25, advice125.nextKg!!, 0.001)
        assertEquals(1.25, advice125.stepKg, 0.001)
    }

    @Test
    fun refinesAdviceBasedOnEffortFeeling() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 x 6-8
        val v = ex.variants[0]

        // All hit repMax + FAILURE -> Maintain instead of UpWeight
        val hitMaxFailure = ExerciseRecord(
            lastFeeling = EffortFeeling.FAILURE,
            lastSets = listOf(
                ArchivedSetEntry("80", "8"),
                ArchivedSetEntry("80", "8"),
                ArchivedSetEntry("80", "8")
            )
        )
        val adviceMaintain = ProgressionEngine.getAdvice(ex, v, hitMaxFailure)
        assertTrue(adviceMaintain is ProgressionAdvice.Maintain)
        assertEquals(80.0, (adviceMaintain as ProgressionAdvice.Maintain).targetKg!!, 0.001)
        assertEquals(8, adviceMaintain.targetReps)

        // Below repMax + EASY -> UpReps with repDelta = 2
        val belowMaxEasy = ExerciseRecord(
            lastFeeling = EffortFeeling.EASY,
            lastSets = listOf(
                ArchivedSetEntry("80", "7"),
                ArchivedSetEntry("80", "6"),
                ArchivedSetEntry("80", "6")
            )
        )
        val adviceEasyReps = ProgressionEngine.getAdvice(ex, v, belowMaxEasy) as ProgressionAdvice.UpReps
        assertEquals(2, adviceEasyReps.repDelta)

        // Below repMax + FAILURE -> Maintain
        val belowMaxFailure = belowMaxEasy.copy(lastFeeling = EffortFeeling.FAILURE)
        assertTrue(ProgressionEngine.getAdvice(ex, v, belowMaxFailure) is ProgressionAdvice.Maintain)
    }

    @Test
    fun computesDeloadAdviceForMinus15PercentAndMinus1Set() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 sets
        val v = ex.variants[0]
        val rec = ExerciseRecord(
            weightIncrementKg = 5.0,
            lastSets = listOf(
                ArchivedSetEntry("100", "8"),
                ArchivedSetEntry("100", "8"),
                ArchivedSetEntry("100", "8")
            )
        )

        val loadDeload = ProgressionEngine.getAdvice(
            ex,
            v,
            rec,
            DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        ) as ProgressionAdvice.Deload
        assertEquals(85.0, loadDeload.targetKg!!, 0.001)
        assertNull(loadDeload.reducedSets)

        val setsDeload = ProgressionEngine.getAdvice(
            ex,
            v,
            rec,
            DeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1)
        ) as ProgressionAdvice.Deload
        assertEquals(100.0, setsDeload.targetKg!!, 0.001)
        assertEquals(2, setsDeload.reducedSets)
    }

    @Test
    fun detectsStagnationAfter3NonProgressingNormalSessionsAndIgnoresDeload() {
        val ex = PpluProgram.exerciseAt(0, 0)!!
        val v = ex.variants[0]
        val flatSets = listOf(
            ArchivedSetEntry("80", "7"),
            ArchivedSetEntry("80", "7"),
            ArchivedSetEntry("80", "6")
        )

        // 3 consecutive flat sessions (plus 1 deload in between that must be ignored) -> stagnating
        val stagnatingRec = ExerciseRecord(
            history = listOf(
                HistoryEntry("10/12/26", flatSets),
                HistoryEntry("07/12/26", listOf(ArchivedSetEntry("67.5", "7")), isDeload = true),
                HistoryEntry("03/12/26", flatSets),
                HistoryEntry("26/11/26", flatSets)
            )
        )
        val status = ProgressionEngine.detectStagnation(v, stagnatingRec)
        assertTrue(status.isStagnating)
        assertEquals(3, status.plateauSessions)

        // Session 0 progressed vs session 1 -> not stagnating
        val progressingRec = ExerciseRecord(
            history = listOf(
                HistoryEntry("10/12/26", listOf(ArchivedSetEntry("80", "8"), ArchivedSetEntry("80", "7"), ArchivedSetEntry("80", "7"))),
                HistoryEntry("03/12/26", flatSets),
                HistoryEntry("26/11/26", flatSets)
            )
        )
        assertFalse(ProgressionEngine.detectStagnation(v, progressingRec).isStagnating)
    }
}
