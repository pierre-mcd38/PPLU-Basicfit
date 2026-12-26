package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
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
        val latPulldownMachine = PpluProgram.variantAt(1, 0, 0)
        val latPulldownUnilateral = PpluProgram.variantAt(1, 0, 2)
        val upperLatPulldown = PpluProgram.variantAt(3, 1, 0)
        val cableFacepull = PpluProgram.variantAt(1, 3, 2)

        assertFalse(PulleyCalculator.isPulleyVariant(chestPress))
        assertTrue(PulleyCalculator.isPulleyVariant(cableFly))
        assertFalse(PulleyCalculator.isPulleyVariant(latPulldownMachine))
        assertTrue(PulleyCalculator.isPulleyVariant(latPulldownUnilateral))
        assertTrue(PulleyCalculator.isPulleyVariant(upperLatPulldown))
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

    @Test
    fun formatsBodyweightSetsAsPdcWhenWeightIsEmptyOrZero() {
        assertTrue(PulleyCalculator.isBodyweightSet("", "10"))
        assertTrue(PulleyCalculator.isBodyweightSet("0", "12"))
        assertTrue(PulleyCalculator.isBodyweightSet("0.0", "8"))
        assertFalse(PulleyCalculator.isBodyweightSet("10", "8"))
        assertFalse(PulleyCalculator.isBodyweightSet("", "0"))

        val archived = listOf(
            ArchivedSetEntry("", "10"),
            ArchivedSetEntry("0", "12"),
            ArchivedSetEntry("10", "8"),
            ArchivedSetEntry("0", "0")
        )
        assertEquals(
            "S1: PDC×10 • S2: PDC×12 • S3: 10kg×8 • S4: 0kg×0",
            PulleyCalculator.formatSetsSummary(archived)
        )

        val current = listOf(
            CurrentSetEntry("", "15", true),
            CurrentSetEntry("0", "14", true)
        )
        assertEquals("S1: PDC×15 • S2: PDC×14", PulleyCalculator.formatCurrentSetsSummary(current))

        assertEquals(1, PulleyCalculator.normalizeRatio(null))
        assertEquals(2, PulleyCalculator.normalizeRatio(2))
        assertEquals("20", PulleyCalculator.convertPulleyWeight("20", 1, 1))
        assertEquals("10", PulleyCalculator.formatWeight(10.0))
        assertEquals("12.5", PulleyCalculator.formatWeight(12.5))
        assertEquals("S1: 20kg×10", PulleyCalculator.formatConvertedSetsSummary(listOf(ArchivedSetEntry("10", "10")), 1, 2))
        assertEquals(0, PulleyCalculator.applyPulleyRatioChange(ExerciseRecord(pulleyRatio = 2), 2).second)
    }
}
