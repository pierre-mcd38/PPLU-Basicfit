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
        val ex = PpluProgram.exerciseAt(1, 0)!! // 3 x 8-10, Tirage vertical poulie unilatéral
        val v = ex.variants[2]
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

    @Test
    fun handlesPureBodyweightAdviceAndStagnationWithoutWeight() {
        val ex = PpluProgram.exerciseAt(1, 0)!! // 3 x 8-10
        val pullup = ex.variants[1] // Tractions lestées / poids de corps

        // Sub-max bodyweight
        val subMaxRec = ExerciseRecord(
            lastSets = listOf(
                ArchivedSetEntry("", "9"),
                ArchivedSetEntry("0", "8"),
                ArchivedSetEntry("", "8")
            )
        )
        val subAdvice = ProgressionEngine.getAdvice(ex, pullup, subMaxRec) as ProgressionAdvice.UpReps
        assertEquals(10, subAdvice.targetRepMax)
        assertTrue(subAdvice.text.contains("PDC"))

        // Hit repMax bodyweight -> UpReps (+1 rep) instead of UpWeight without kg
        val maxRec = ExerciseRecord(
            lastSets = listOf(
                ArchivedSetEntry("", "10"),
                ArchivedSetEntry("", "10"),
                ArchivedSetEntry("", "10")
            )
        )
        val hitMaxAdvice = ProgressionEngine.getAdvice(ex, pullup, maxRec) as ProgressionAdvice.UpReps
        assertEquals(11, hitMaxAdvice.targetRepMax)
        assertEquals(1, hitMaxAdvice.repDelta)
        assertTrue(hitMaxAdvice.text.contains("PDC"))

        // Hit repMax + FAILURE -> Maintain PDC
        val failureAdvice = ProgressionEngine.getAdvice(
            ex,
            pullup,
            maxRec.copy(lastFeeling = EffortFeeling.FAILURE)
        ) as ProgressionAdvice.Maintain
        assertNull(failureAdvice.targetKg)
        assertTrue(failureAdvice.text.contains("PDC"))

        // Deload PDC
        val deloadAdvice = ProgressionEngine.getAdvice(
            ex,
            pullup,
            maxRec,
            DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        ) as ProgressionAdvice.Deload
        assertNull(deloadAdvice.targetKg)
        assertTrue(deloadAdvice.text.contains("PDC"))

        // Stagnation detection on pure bodyweight (flat vs progressed maxReps)
        val flatBw = listOf(ArchivedSetEntry("", "10"), ArchivedSetEntry("", "9"), ArchivedSetEntry("", "9"))
        val stagnatingBw = ExerciseRecord(
            history = listOf(
                HistoryEntry("10/12/26", flatBw),
                HistoryEntry("05/12/26", flatBw),
                HistoryEntry("01/12/26", flatBw)
            )
        )
        val stagStatus = ProgressionEngine.detectStagnation(pullup, stagnatingBw)
        assertTrue(stagStatus.isStagnating)
        assertEquals(3, stagStatus.plateauSessions)

        val improvedMaxBw = ExerciseRecord(
            history = listOf(
                HistoryEntry("10/12/26", listOf(ArchivedSetEntry("", "11"), ArchivedSetEntry("", "9"), ArchivedSetEntry("", "8"))),
                HistoryEntry("05/12/26", flatBw),
                HistoryEntry("01/12/26", flatBw)
            )
        )
        assertFalse(ProgressionEngine.detectStagnation(pullup, improvedMaxBw).isStagnating)
    }
}
