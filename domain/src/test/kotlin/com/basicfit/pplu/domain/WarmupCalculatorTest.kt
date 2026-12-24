package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.WarmupCalculator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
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
        val pulleyVariant = PpluProgram.variantAt(1, 0, 2) // Tirage vertical poulie unilatéral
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

    @Test
    fun roundsDoublePulleyWarmupWeightsTo5KgAbove20KgAndStandardTo2Point5Kg() {
        assertEquals(18.0, WarmupCalculator.roundGymWeight(17.8, isDoublePulley = false), 0.001)
        assertEquals(18.0, WarmupCalculator.roundGymWeight(17.8, isDoublePulley = true), 0.001)
        assertEquals(42.5, WarmupCalculator.roundGymWeight(42.0, isDoublePulley = false), 0.001)
        assertEquals(40.0, WarmupCalculator.roundGymWeight(42.0, isDoublePulley = true), 0.001)
        assertEquals(45.0, WarmupCalculator.roundGymWeight(43.0, isDoublePulley = true), 0.001)
    }

    @Test
    fun appliesMinus15PercentDeloadFromLastSessionOnlyWhenS1IsEmpty() {
        val bench = PpluProgram.variantAt(0, 0, 0)
        val recLastOnly = ExerciseRecord(
            lastSets = listOf(ArchivedSetEntry("100", "8"))
        )
        val deloadPlan = WarmupCalculator.computeWarmupPlan(
            workoutIdx = 0,
            exerciseOrigIdx = 0,
            positionIdx = 0,
            variant = bench,
            record = recLastOnly,
            deloadConfig = DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        )
        // 100 * 0.85 = 85 -> 50% = 42.5 kg, 80% = 67.5 kg
        assertTrue(deloadPlan.subtitle.contains("Deload (-15 %)"))
        assertTrue(deloadPlan.subtitle.contains("85 kg"))
        assertEquals("42.5 kg × 6-8 reps", deloadPlan.steps[0].load)
        assertEquals("67.5 kg × 2-3 reps MAX", deloadPlan.steps[1].load)

        // When S1 is already filled, do not apply -15% a second time
        val recWithS1 = recLastOnly.copy(
            currentSets = listOf(CurrentSetEntry("80", "8", false))
        )
        val s1Plan = WarmupCalculator.computeWarmupPlan(
            workoutIdx = 0,
            exerciseOrigIdx = 0,
            positionIdx = 0,
            variant = bench,
            record = recWithS1,
            deloadConfig = DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        )
        assertTrue(s1Plan.subtitle.contains("80 kg"))
        assertEquals("40 kg × 6-8 reps", s1Plan.steps[0].load)
        assertEquals("65 kg × 2-3 reps MAX", s1Plan.steps[1].load)

        // SETS_MINUS_1 deload keeps full reference load
        val setsMinusOnePlan = WarmupCalculator.computeWarmupPlan(
            workoutIdx = 0,
            exerciseOrigIdx = 0,
            positionIdx = 0,
            variant = bench,
            record = recLastOnly,
            deloadConfig = DeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1)
        )
        assertTrue(setsMinusOnePlan.subtitle.contains("100 kg"))
        assertEquals("50 kg × 6-8 reps", setsMinusOnePlan.steps[0].load)

        // Double pulley 2:1 deload rounds to 5 kg above 20 kg
        val pulleyVariant = PpluProgram.variantAt(1, 0, 2)
        val pulleyRec = ExerciseRecord(
            lastSets = listOf(ArchivedSetEntry("90", "10")),
            pulleyRatio = 2,
            lastPulleyRatio = 2
        )
        val pulleyDeload = WarmupCalculator.computeWarmupPlan(
            workoutIdx = 1,
            exerciseOrigIdx = 0,
            positionIdx = 0,
            variant = pulleyVariant,
            record = pulleyRec,
            deloadConfig = DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        )
        // 90 * 0.85 = 76.5 -> rounded 2:1 = 75 kg; 50% = 37.5 -> 40 kg; 80% = 60 kg
        assertTrue(pulleyDeload.subtitle.contains("75 kg"))
        assertEquals("40 kg × 6-8 reps", pulleyDeload.steps[0].load)
        assertEquals("60 kg × 2-3 reps MAX", pulleyDeload.steps[1].load)
    }
}
