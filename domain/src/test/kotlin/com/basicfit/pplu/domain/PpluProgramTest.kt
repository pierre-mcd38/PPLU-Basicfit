package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PpluProgramTest {

    @Test
    fun programContainsExactWorkoutsAndVariantCounts() {
        assertEquals(4, PpluProgram.workouts.size)
        assertEquals(listOf("push", "pull", "legs", "upper"), PpluProgram.workouts.map { it.id })
        assertEquals(listOf(6, 6, 7, 7), PpluProgram.workouts.map { it.exercises.size })

        PpluProgram.workouts.forEach { w ->
            w.exercises.forEach { ex ->
                assertEquals(3, ex.numSets)
                assertEquals(3, ex.variants.size)
                assertTrue(ex.repMin in 6..10)
                assertTrue(ex.repMax in 8..12)
                assertTrue(ex.restSec in 120..180)
                ex.variants.forEach { v ->
                    assertTrue(v.name.isNotBlank())
                    assertTrue(v.grip.isNotBlank())
                    assertTrue(v.bio.isNotBlank())
                }
            }
        }

        assertEquals(7, PpluProgram.volumeData.size)
        assertEquals(4, PpluProgram.biomechanicsRules.size)
    }

    @Test
    fun orderLocksAndSwappableGroupsEnforcedAcrossWorkouts() {
        // Locked anchor exercises
        assertTrue(PpluProgram.isOrderLocked(0, 0))
        assertTrue(PpluProgram.isOrderLocked(1, 0))
        assertTrue(PpluProgram.isOrderLocked(1, 5))
        assertTrue(PpluProgram.isOrderLocked(2, 0))
        assertTrue(PpluProgram.isOrderLocked(2, 1))

        // Un-locked swappable exercises
        assertFalse(PpluProgram.isOrderLocked(0, 1))
        assertFalse(PpluProgram.isOrderLocked(1, 1))
        assertFalse(PpluProgram.isOrderLocked(2, 2))
        assertFalse(PpluProgram.isOrderLocked(3, 0))
        assertFalse(PpluProgram.isOrderLocked(3, 6))

        val pushDef = PpluProgram.defaultOrder(0)
        assertFalse(PpluProgram.canSwapPositions(0, pushDef, 0, 1))
        assertFalse(PpluProgram.canSwapPositions(0, pushDef, 1, -1))
        assertTrue(PpluProgram.canSwapPositions(0, pushDef, 1, 1))
        assertFalse(PpluProgram.canSwapPositions(0, pushDef, 2, 1))
        assertTrue(PpluProgram.canSwapPositions(0, pushDef, 3, 1))

        val pullDef = PpluProgram.defaultOrder(1)
        assertFalse(PpluProgram.canSwapPositions(1, pullDef, 0, 1))
        assertTrue(PpluProgram.canSwapPositions(1, pullDef, 1, 1))
        assertFalse(PpluProgram.canSwapPositions(1, pullDef, 2, 1))
        assertTrue(PpluProgram.canSwapPositions(1, pullDef, 3, 1))
        assertFalse(PpluProgram.canSwapPositions(1, pullDef, 4, 1))
        assertFalse(PpluProgram.canSwapPositions(1, pullDef, 5, -1))

        assertTrue(PpluProgram.isValidWorkoutOrder(0, listOf(0, 2, 1, 5, 3, 4)))
        assertFalse(PpluProgram.isValidWorkoutOrder(0, listOf(0, 1, 3, 2, 4, 5)))
        assertFalse(PpluProgram.isValidWorkoutOrder(1, listOf(1, 0, 2, 3, 4, 5)))
        assertFalse(PpluProgram.isValidWorkoutOrder(2, listOf(0, 2, 1, 3, 4, 5, 6)))
        assertTrue(PpluProgram.isValidWorkoutOrder(3, listOf(1, 0, 3, 2, 6, 4, 5)))
        assertFalse(PpluProgram.isValidWorkoutOrder(3, listOf(0, 2, 1, 3, 4, 5, 6)))
    }

    @Test
    fun everyExerciseMapsToValidVolumeGroup() {
        PpluProgram.workouts.forEachIndexed { wIdx, w ->
            w.exercises.forEachIndexed { origIdx, _ ->
                val groupIdx = PpluProgram.volumeGroupIndexFor(wIdx, origIdx)
                assertTrue(
                    "Exercise ($wIdx, $origIdx) should map to valid volumeData index",
                    groupIdx != null && groupIdx in PpluProgram.volumeData.indices
                )
            }
        }
    }

    @Test
    fun backVolumeTargetAndAllWeeklyGroupSetTotalsMatchProgram() {
        val backMetric = PpluProgram.volumeData[1]
        assertEquals(15, backMetric.sets)
        assertEquals("12-16 séries (9 Pull + 6 Upper)", backMetric.target)

        val actualTotals = IntArray(PpluProgram.volumeData.size)
        PpluProgram.workouts.forEachIndexed { wIdx, workout ->
            workout.exercises.forEachIndexed { origIdx, ex ->
                val groupIdx = requireNotNull(PpluProgram.volumeGroupIndexFor(wIdx, origIdx))
                actualTotals[groupIdx] += ex.numSets
            }
        }
        PpluProgram.volumeData.forEachIndexed { idx, metric ->
            assertEquals(
                "Volume group $idx (${metric.muscle}) target sets must match programmed sets",
                metric.sets,
                actualTotals[idx]
            )
        }
    }

    @Test
    fun upperTricepsExerciseUsesPushdownAsPrincipalAndOverheadAsVariants() {
        val upper = PpluProgram.workouts[3]
        assertEquals("Alternance Pecs / Dos • Épaules • Biceps Étiré • Triceps Pushdown", upper.subtitle)
        val tricepsEx = requireNotNull(PpluProgram.exerciseAt(3, 6))
        assertEquals("Triceps (Chefs Latéral & Médial — Pushdown)", tricepsEx.muscle)
        assertEquals("Extensions poulie haute (barre V ou corde)", tricepsEx.variants[0].name)
        assertEquals("Extensions triceps Overhead poulie unilatéral", tricepsEx.variants[1].name)
        assertEquals("Extensions triceps Overhead poulie (corde)", tricepsEx.variants[2].name)
    }

    @Test
    fun pullVerticalPullUsesMachineAsPrincipalVariant() {
        val pullVertical = requireNotNull(PpluProgram.exerciseAt(1, 0))
        assertEquals(3, pullVertical.variants.size)
        assertEquals("Tirage vertical machine (convergente / guidée)", pullVertical.variants[0].name)
        assertEquals(listOf("Machine", "Tractions", "Unilatéral"), pullVertical.variants.map { it.shortLabel })
    }

    @Test
    fun everyVariantHasDistinctShortLabelWithinMaxLength() {
        PpluProgram.workouts.forEach { workout ->
            workout.exercises.forEach { ex ->
                val labels = ex.variants.map { it.shortLabel }
                labels.forEachIndexed { idx, label ->
                    assertTrue(
                        "Variant $idx of ${ex.muscle} must have non-blank shortLabel",
                        label.isNotBlank()
                    )
                    assertTrue(
                        "shortLabel '$label' should be <= 14 chars",
                        label.length <= 14
                    )
                    assertEquals(label, ex.variants[idx].displayTabLabel(idx))
                }
                assertEquals(
                    "Variants of ${ex.muscle} must have distinct shortLabels",
                    ex.variants.size,
                    labels.toSet().size
                )
            }
        }
    }
}
