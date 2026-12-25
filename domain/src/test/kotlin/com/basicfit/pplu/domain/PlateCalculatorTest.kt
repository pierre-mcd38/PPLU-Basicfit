package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.PlateStack
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateCalculatorTest {

    @Test
    fun calculatesStandardOlympicBarbellPlatesPerSide() {
        val res100 = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 100.0, barWeightKg = 20.0)
        assertFalse(res100.isBarOnly)
        assertEquals(40.0, res100.loadPerSideKg, 0.001)
        assertEquals(100.0, res100.achievableTotalKg, 0.001)
        assertEquals(0.0, res100.remainderTotalKg, 0.001)
        assertEquals(
            listOf(PlateStack(25.0, 1), PlateStack(15.0, 1)),
            res100.platesPerSide
        )

        val res77Half = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 77.5, barWeightKg = 20.0)
        assertFalse(res77Half.isBarOnly)
        assertEquals(28.75, res77Half.loadPerSideKg, 0.001)
        assertEquals(77.5, res77Half.achievableTotalKg, 0.001)
        assertEquals(0.0, res77Half.remainderTotalKg, 0.001)
        assertEquals(
            listOf(PlateStack(25.0, 1), PlateStack(2.5, 1), PlateStack(1.25, 1)),
            res77Half.platesPerSide
        )
    }

    @Test
    fun calculatesSmithMatrixEzBarAndPressWeights() {
        // Smith Matrix 12.5 kg -> target 52.5 kg => 20 kg per side
        val smithRes = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 52.5, barWeightKg = 12.5)
        assertFalse(smithRes.isBarOnly)
        assertEquals(20.0, smithRes.loadPerSideKg, 0.001)
        assertEquals(52.5, smithRes.achievableTotalKg, 0.001)
        assertEquals(listOf(PlateStack(20.0, 1)), smithRes.platesPerSide)

        // Smith 15 kg -> target 65 kg => 25 kg per side
        val smith15Res = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 65.0, barWeightKg = 15.0)
        assertEquals(25.0, smith15Res.loadPerSideKg, 0.001)
        assertEquals(listOf(PlateStack(25.0, 1)), smith15Res.platesPerSide)

        // EZ bar 10 kg -> target 35 kg => 12.5 kg per side
        val ezRes = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 35.0, barWeightKg = 10.0)
        assertEquals(12.5, ezRes.loadPerSideKg, 0.001)
        assertEquals(listOf(PlateStack(10.0, 1), PlateStack(2.5, 1)), ezRes.platesPerSide)

        // Press 0 kg -> target 160 kg => 80 kg per side
        val pressRes = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 160.0, barWeightKg = 0.0)
        assertEquals(80.0, pressRes.loadPerSideKg, 0.001)
        assertEquals(listOf(PlateStack(25.0, 3), PlateStack(5.0, 1)), pressRes.platesPerSide)
    }

    @Test
    fun handlesBarOnlyAndUnachievableRemainderCleanly() {
        val barOnly = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 15.0, barWeightKg = 20.0)
        assertTrue(barOnly.isBarOnly)
        assertTrue(barOnly.platesPerSide.isEmpty())
        assertEquals(20.0, barOnly.achievableTotalKg, 0.001)

        val exactBar = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 20.0, barWeightKg = 20.0)
        assertTrue(exactBar.isBarOnly)
        assertTrue(exactBar.platesPerSide.isEmpty())

        // 61 kg on 20 kg bar -> 20.5 kg per side -> max achievable is 20 kg/side (60 kg total), remainder 1.0 kg
        val remainder = PlateCalculator.calculatePlatesPerSide(targetTotalKg = 61.0, barWeightKg = 20.0)
        assertFalse(remainder.isBarOnly)
        assertEquals(60.0, remainder.achievableTotalKg, 0.001)
        assertEquals(1.0, remainder.remainderTotalKg, 0.001)
        assertEquals(listOf(PlateStack(20.0, 1)), remainder.platesPerSide)
    }

    @Test
    fun detectsCompatibleVariantsAndBarCategoriesAcrossProgram() {
        // Push 0 V2: Cadre guidé plat -> compatible, SMITH
        val smithChest = PpluProgram.variantAt(0, 0, 2)!!
        assertTrue(PlateCalculator.isPlateCompatibleVariant(smithChest))
        assertEquals(EquipmentBarCategory.SMITH, PlateCalculator.barCategoryFor(smithChest))

        // Push 0 V1: Développé couché haltères -> not compatible
        val dbChest = PpluProgram.variantAt(0, 0, 1)!!
        assertFalse(PlateCalculator.isPlateCompatibleVariant(dbChest))

        // Push 2 V0: Écarté poulie basse -> not compatible
        val pulleyFly = PpluProgram.variantAt(0, 2, 0)!!
        assertFalse(PlateCalculator.isPlateCompatibleVariant(pulleyFly))

        // Pull 0 V0: Tirage vertical machine (convergente / guidée) -> compatible, PRESS_MACHINE
        val latPulldownMachine = PpluProgram.variantAt(1, 0, 0)!!
        assertTrue(PlateCalculator.isPlateCompatibleVariant(latPulldownMachine))
        assertEquals(EquipmentBarCategory.PRESS_MACHINE, PlateCalculator.barCategoryFor(latPulldownMachine))

        // Pull 0 V1: Tractions lestées / barre fixe -> excluded
        val pullUps = PpluProgram.variantAt(1, 0, 1)!!
        assertFalse(PlateCalculator.isPlateCompatibleVariant(pullUps))

        // Pull 2 V0: Rowing T-Bar appui poitrine -> compatible, PRESS_MACHINE
        val tBar = PpluProgram.variantAt(1, 2, 0)!!
        assertTrue(PlateCalculator.isPlateCompatibleVariant(tBar))
        assertEquals(EquipmentBarCategory.PRESS_MACHINE, PlateCalculator.barCategoryFor(tBar))

        // Pull 4 V0: Curl au pupitre (barre EZ) -> compatible, EZ_BAR
        val ezCurl = PpluProgram.variantAt(1, 4, 0)!!
        assertTrue(PlateCalculator.isPlateCompatibleVariant(ezCurl))
        assertEquals(EquipmentBarCategory.EZ_BAR, PlateCalculator.barCategoryFor(ezCurl))

        // Legs 0 V1: Presse à cuisses 45° -> compatible, PRESS_MACHINE
        val legPress = PpluProgram.variantAt(2, 0, 1)!!
        assertTrue(PlateCalculator.isPlateCompatibleVariant(legPress))
        assertEquals(EquipmentBarCategory.PRESS_MACHINE, PlateCalculator.barCategoryFor(legPress))

        // Legs 1 V2: Good Morning au Squat à levier -> compatible, PRESS_MACHINE
        val leverGoodMorning = PpluProgram.variantAt(2, 1, 2)!!
        assertTrue(PlateCalculator.isPlateCompatibleVariant(leverGoodMorning))
        assertEquals(EquipmentBarCategory.PRESS_MACHINE, PlateCalculator.barCategoryFor(leverGoodMorning))
    }

    @Test
    fun resolvesWorkingWeightFromCurrentOrLastSets() {
        val fromCurrent = ExerciseRecord(
            currentSets = listOf(CurrentSetEntry("", "8"), CurrentSetEntry("82.5", "8")),
            lastSets = listOf(ArchivedSetEntry("80", "8"))
        )
        assertEquals(82.5, PlateCalculator.resolveWorkingWeightKg(fromCurrent), 0.001)

        val fromLast = ExerciseRecord(
            currentSets = listOf(CurrentSetEntry("", "")),
            lastSets = listOf(ArchivedSetEntry("75", "8"))
        )
        assertEquals(75.0, PlateCalculator.resolveWorkingWeightKg(fromLast), 0.001)

        val fallback = ExerciseRecord()
        assertEquals(60.0, PlateCalculator.resolveWorkingWeightKg(fallback), 0.001)
    }
}
