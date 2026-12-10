package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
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
}
