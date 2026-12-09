package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PulleyCalculatorTest {

    @Test
    fun detectsPulleyVariantsAccurately() {
        val chestPress = PpluProgram.variantAt(0, 0, 0)
        val cableFly = PpluProgram.variantAt(0, 2, 0)
        val latPulldown = PpluProgram.variantAt(1, 0, 0)
        val cableFacepull = PpluProgram.variantAt(1, 3, 2)

        assertFalse(PulleyCalculator.isPulleyVariant(chestPress))
        assertTrue(PulleyCalculator.isPulleyVariant(cableFly))
        assertTrue(PulleyCalculator.isPulleyVariant(latPulldown))
        assertTrue(PulleyCalculator.isPulleyVariant(cableFacepull))
    }

    @Test
    fun convertsWeightsWithHalfKgRoundingAndCommaHandling() {
        assertEquals("50", PulleyCalculator.convertPulleyWeight("25", 1, 2))
        assertEquals("25", PulleyCalculator.convertPulleyWeight("50", 2, 1))
        assertEquals("11.5", PulleyCalculator.convertPulleyWeight("22,5", 2, 1))
        assertEquals("", PulleyCalculator.convertPulleyWeight("", 1, 2))
        assertEquals("abc", PulleyCalculator.convertPulleyWeight("abc", 1, 2))
    }

    @Test
    fun applyPulleyRatioChangeConvertsCurrentSets() {
        val rec = ExerciseRecord(
            currentSets = listOf(
                CurrentSetEntry("25", "10", true),
                CurrentSetEntry("27.5", "10", false),
                CurrentSetEntry("", "", false)
            ),
            pulleyRatio = 1
        )
        val (updated, count) = PulleyCalculator.applyPulleyRatioChange(rec, 2)
        assertEquals(2, updated.pulleyRatio)
        assertEquals(2, count)
        assertEquals("50", updated.currentSets[0].kg)
        assertEquals("55", updated.currentSets[1].kg)
        assertEquals("", updated.currentSets[2].kg)
    }
}
