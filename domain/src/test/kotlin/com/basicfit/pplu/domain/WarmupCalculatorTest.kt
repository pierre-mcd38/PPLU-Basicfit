package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.WarmupCalculator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmupCalculatorTest {

    @Test
    fun coldMuscleGetsTwoStepsAndWarmMuscleGetsOneStep() {
        val rec = ExerciseRecord(
            currentSets = listOf(CurrentSetEntry("100", "", false))
        )
        val coldPlan = WarmupCalculator.computeWarmupPlan(
            workoutIdx = 0,
            exerciseOrigIdx = 0,
            positionIdx = 0,
            variant = PpluProgram.variantAt(0, 0, 0),
            record = rec
        )
        assertTrue(coldPlan.isCold)
        assertEquals(2, coldPlan.steps.size)
        assertEquals("50 kg × 6-8 reps", coldPlan.steps[0].load)
        assertEquals(45, coldPlan.steps[0].restSec)
        assertEquals("80 kg × 2-3 reps MAX", coldPlan.steps[1].load)
        assertEquals(90, coldPlan.steps[1].restSec)

        // Legs index 1 (ischios) and Upper index 0/1 (pecs/dos) are cold even if moved
        assertTrue(WarmupCalculator.isColdMuscle(2, 1, 2))
        assertTrue(WarmupCalculator.isColdMuscle(3, 0, 1))
        assertTrue(WarmupCalculator.isColdMuscle(3, 1, 3))
        assertFalse(WarmupCalculator.isColdMuscle(0, 3, 3))

        val warmPlan = WarmupCalculator.computeWarmupPlan(
            workoutIdx = 0,
            exerciseOrigIdx = 3,
            positionIdx = 3,
            variant = PpluProgram.variantAt(0, 3, 1),
            record = rec
        )
        assertFalse(warmPlan.isCold)
        assertEquals(1, warmPlan.steps.size)
        assertEquals("70 kg × 3-4 reps", warmPlan.steps[0].load)
        assertEquals(60, warmPlan.steps[0].restSec)
    }

    @Test
    fun convertsLastSessionWeightForPulleyWarmup() {
        val pulleyVariant = PpluProgram.variantAt(1, 0, 0) // Tirage vertical (poulie)
        val rec = ExerciseRecord(
            lastSets = listOf(ArchivedSetEntry("50", "10")),
            pulleyRatio = 2,
            lastPulleyRatio = 1
        )
        val plan = WarmupCalculator.computeWarmupPlan(1, 0, 0, pulleyVariant, rec)
        assertTrue(plan.subtitle.contains("100 kg"))
        assertEquals("50 kg × 6-8 reps", plan.steps[0].load)
        assertEquals("80 kg × 2-3 reps MAX", plan.steps[1].load)
    }
}
