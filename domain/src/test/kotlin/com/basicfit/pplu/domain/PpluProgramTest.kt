package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.WarmupCalculator
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.TrainingProgram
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

        val legsDef = PpluProgram.defaultOrder(2)
        assertEquals(listOf(0, 1, 3, 2, 4, 5, 6), legsDef)
        assertTrue(PpluProgram.isValidWorkoutOrder(2, legsDef))
        assertFalse(PpluProgram.canSwapPositions(2, legsDef, 0, 1))
        assertFalse(PpluProgram.canSwapPositions(2, legsDef, 1, 1))
        assertFalse(PpluProgram.canSwapPositions(2, legsDef, 2, -1))
        assertTrue(PpluProgram.canSwapPositions(2, legsDef, 2, 1))
        assertTrue(PpluProgram.canSwapPositions(2, legsDef, 3, 1))
        assertFalse(PpluProgram.canSwapPositions(2, legsDef, 4, 1))
        assertTrue(PpluProgram.canSwapPositions(2, legsDef, 5, 1))
        assertFalse(PpluProgram.canSwapPositions(2, legsDef, 5, -1))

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
    fun legsPosteriorChainVariantUsesLeverSquatGoodMorningWithThreeMinRest() {
        val posteriorEx = requireNotNull(PpluProgram.exerciseAt(2, 1))
        val goodMorning = requireNotNull(PpluProgram.variantAt(2, 1, 2))
        assertEquals("Good Morning au Squat à levier (ischios/fessiers)", goodMorning.name)
        assertEquals("Good Morning", goodMorning.shortLabel)
        assertEquals(180, posteriorEx.effectiveRestSec(goodMorning))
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

    @Test
    fun allRestLabelsMatchDurationsAndVariantOverridesAreValid() {
        val expectedLabels = mapOf(
            120 to "2 min",
            150 to "2m30",
            180 to "3 min"
        )
        PpluProgram.workouts.forEach { workout ->
            workout.exercises.forEach { ex ->
                assertEquals(
                    "Exercise ${ex.muscle} rest label must match ${ex.restSec}s",
                    expectedLabels[ex.restSec],
                    ex.rest
                )
                ex.variants.forEach { v ->
                    assertEquals(
                        "Variant ${v.name} must define both rest and restSec or neither",
                        v.rest == null,
                        v.restSec == null
                    )
                    if (v.restSec != null) {
                        assertTrue("Variant ${v.name} restSec must be in 120..180", v.restSec!! in 120..180)
                        assertEquals(
                            "Variant ${v.name} rest label must match ${v.restSec}s",
                            expectedLabels[v.restSec],
                            v.rest
                        )
                        assertTrue(
                            "Variant ${v.name} override (${v.restSec}s) must be >= base (${ex.restSec}s)",
                            v.restSec!! >= ex.restSec
                        )
                    }
                    assertEquals(
                        expectedLabels[v.restSec ?: ex.restSec],
                        ex.effectiveRest(v)
                    )
                    assertEquals(
                        v.restSec ?: ex.restSec,
                        ex.effectiveRestSec(v)
                    )
                }
            }
        }
    }

    @Test
    fun upgradedRestTimesAndVariantOverridesMatchProgram() {
        // Upgraded base exercises (Leg Curl kept at 2m30)
        assertEquals(150, PpluProgram.exerciseAt(1, 2)!!.restSec)
        assertEquals("2m30", PpluProgram.exerciseAt(1, 2)!!.rest)
        assertEquals(180, PpluProgram.exerciseAt(2, 1)!!.restSec)
        assertEquals("3 min", PpluProgram.exerciseAt(2, 1)!!.rest)
        assertEquals(150, PpluProgram.exerciseAt(2, 2)!!.restSec)
        assertEquals("2m30", PpluProgram.exerciseAt(2, 2)!!.rest)
        assertEquals(150, PpluProgram.exerciseAt(3, 3)!!.restSec)
        assertEquals("2m30", PpluProgram.exerciseAt(3, 3)!!.rest)

        // PUSH upper chest: cable fly 2 min, incline DB & Smith 2m30
        val pushIncline = PpluProgram.exerciseAt(0, 2)!!
        assertEquals(120, pushIncline.effectiveRestSec(pushIncline.variants[0]))
        assertEquals("2 min", pushIncline.effectiveRest(pushIncline.variants[0]))
        assertEquals(150, pushIncline.effectiveRestSec(pushIncline.variants[1]))
        assertEquals("2m30", pushIncline.effectiveRest(pushIncline.variants[1]))
        assertEquals(150, pushIncline.effectiveRestSec(pushIncline.variants[2]))
        assertEquals("2m30", pushIncline.effectiveRest(pushIncline.variants[2]))

        // PULL vertical pull: machine 2m30, weighted pull-ups 3 min
        val pullVertical = PpluProgram.exerciseAt(1, 0)!!
        assertEquals(150, pullVertical.effectiveRestSec(pullVertical.variants[0]))
        assertEquals(180, pullVertical.effectiveRestSec(pullVertical.variants[1]))
        assertEquals("3 min", pullVertical.effectiveRest(pullVertical.variants[1]))

        // LEGS rectus femoris: leg ext 2 min, Bulgarian split squats 3 min
        val legsRf = PpluProgram.exerciseAt(2, 3)!!
        assertEquals(120, legsRf.effectiveRestSec(legsRf.variants[0]))
        assertEquals(180, legsRf.effectiveRestSec(legsRf.variants[2]))
        assertEquals("3 min", legsRf.effectiveRest(legsRf.variants[2]))

        // LEGS adductors: machine 2 min, sumo leg press 2m30
        val legsAdd = PpluProgram.exerciseAt(2, 4)!!
        assertEquals(120, legsAdd.effectiveRestSec(legsAdd.variants[0]))
        assertEquals(150, legsAdd.effectiveRestSec(legsAdd.variants[2]))
        assertEquals("2m30", legsAdd.effectiveRest(legsAdd.variants[2]))

        // UPPER vertical pull: pulldown 2m30, weighted pull-ups 3 min
        val upperLat = PpluProgram.exerciseAt(3, 1)!!
        assertEquals(150, upperLat.effectiveRestSec(upperLat.variants[0]))
        assertEquals(180, upperLat.effectiveRestSec(upperLat.variants[1]))
        assertEquals("3 min", upperLat.effectiveRest(upperLat.variants[1]))

        // UPPER pec isolation: pec deck 2 min, weighted dips 2m30
        val upperPecIso = PpluProgram.exerciseAt(3, 2)!!
        assertEquals(120, upperPecIso.effectiveRestSec(upperPecIso.variants[0]))
        assertEquals(150, upperPecIso.effectiveRestSec(upperPecIso.variants[2]))
        assertEquals("2m30", upperPecIso.effectiveRest(upperPecIso.variants[2]))
    }

    @Test
    fun canonicalExerciseIdsAreUniquePerWorkoutAndShareExact12CrossWorkoutExercises() {
        val idRegex = Regex("^[a-z0-9_]+$")
        PpluProgram.workouts.forEachIndexed { wIdx, workout ->
            val idsInWorkout = mutableSetOf<String>()
            workout.exercises.forEachIndexed { origIdx, ex ->
                ex.variants.forEachIndexed { vIdx, variant ->
                    assertTrue(
                        "Variant ($wIdx,$origIdx,$vIdx) must have valid canonical id, got '${variant.id}'",
                        idRegex.matches(variant.id)
                    )
                    assertTrue(
                        "Duplicate canonical id '${variant.id}' inside workout $wIdx",
                        idsInWorkout.add(variant.id)
                    )
                    assertEquals(variant.id, PpluProgram.canonicalExerciseId(wIdx, origIdx, vIdx))
                }
            }
        }

        val expectedShared = mapOf(
            "incline_press_db" to listOf(RecordKey(0, 2, 1), RecordKey(3, 0, 0)),
            "incline_press_smith" to listOf(RecordKey(0, 2, 2), RecordKey(3, 0, 2)),
            "lateral_raise_cable" to listOf(RecordKey(0, 3, 0), RecordKey(3, 4, 1)),
            "lateral_raise_machine" to listOf(RecordKey(0, 3, 1), RecordKey(3, 4, 0)),
            "lateral_raise_db" to listOf(RecordKey(0, 3, 2), RecordKey(3, 4, 2)),
            "triceps_overhead_rope" to listOf(RecordKey(0, 4, 0), RecordKey(3, 6, 2)),
            "triceps_overhead_unilateral" to listOf(RecordKey(0, 4, 1), RecordKey(3, 6, 1)),
            "triceps_pushdown_bar" to listOf(RecordKey(0, 5, 0), RecordKey(3, 6, 0)),
            "pullups" to listOf(RecordKey(1, 0, 1), RecordKey(3, 1, 1)),
            "lat_pulldown_unilateral" to listOf(RecordKey(1, 0, 2), RecordKey(3, 1, 2)),
            "tbar_row_supported" to listOf(RecordKey(1, 2, 0), RecordKey(3, 3, 1)),
            "wide_cable_row" to listOf(RecordKey(1, 2, 1), RecordKey(3, 3, 0))
        )

        val actualShared = PpluProgram.allCanonicalExerciseIds()
            .filter { PpluProgram.slotsForExerciseId(it, TrainingProgram.PPL_U).size > 1 }
            .associateWith { PpluProgram.slotsForExerciseId(it, TrainingProgram.PPL_U) }

        assertEquals(66, PpluProgram.allCanonicalExerciseIds().size)
        assertEquals(expectedShared, actualShared)
    }

    @Test
    fun ululProgramMatchesExactCompositionSharesAllCanonicalIdsAndBalancesVolume() {
        val ululIndices = PpluProgram.workoutIndicesFor(TrainingProgram.UL_UL)
        val ululWorkouts = PpluProgram.workoutsFor(TrainingProgram.UL_UL)
        assertEquals(listOf(4, 5, 6, 7), ululIndices)
        assertEquals(listOf("upper_a", "lower_a", "upper_b", "lower_b"), ululWorkouts.map { it.id })
        assertEquals(listOf(7, 6, 7, 5), ululWorkouts.map { it.exercises.size })
        assertEquals(8, PpluProgram.allWorkouts.size)
        assertEquals(listOf("UA", "LA", "UB", "LB"), ululWorkouts.map { it.compactCode })

        val expectedLabels = mapOf(120 to "2 min", 150 to "2m30", 180 to "3 min")
        val ppluIds = PpluProgram.workouts.flatMap { w -> w.exercises.flatMap { e -> e.variants.map { it.id } } }.toSet()

        ululIndices.forEachIndexed { localIdx, wIdx ->
            val workout = PpluProgram.allWorkouts[wIdx]
            assertEquals(TrainingProgram.UL_UL, PpluProgram.programForWorkoutIdx(wIdx))
            assertEquals(ululIndices[(localIdx + 1) % ululIndices.size], PpluProgram.nextWorkoutIdxInProgram(TrainingProgram.UL_UL, wIdx))
            val idsInWorkout = mutableSetOf<String>()

            workout.exercises.forEach { ex ->
                assertEquals(3, ex.numSets)
                assertEquals(3, ex.variants.size)
                assertEquals(expectedLabels[ex.restSec], ex.rest)
                assertTrue(ex.repMin in 6..10)
                assertTrue(ex.repMax in 8..12)
                assertTrue(ex.variants.map { it.shortLabel }.toSet().size == 3)
                ex.variants.forEach { v ->
                    assertTrue("UL+UL variant ${v.name} must reuse canonical id from Lot 1", v.id in ppluIds)
                    assertTrue("Duplicate id '${v.id}' inside workout $wIdx", idsInWorkout.add(v.id))
                    assertTrue("shortLabel '${v.shortLabel}' <= 14 chars", v.shortLabel.length in 1..14)
                    assertEquals(v.rest == null, v.restSec == null)
                    if (v.restSec != null) {
                        assertTrue("Override restSec must be >= base", v.restSec!! >= ex.restSec)
                        assertEquals(expectedLabels[v.restSec], v.rest)
                    }
                    assertTrue(v.grip.isNotBlank() && v.bio.isNotBlank())
                }
            }
        }

        // Volume groups sum exactly to 75 sets in UL + UL
        val ululVolume = PpluProgram.volumeDataFor(TrainingProgram.UL_UL)
        assertEquals(7, ululVolume.size)
        val totals = IntArray(ululVolume.size)
        ululIndices.forEach { wIdx ->
            PpluProgram.allWorkouts[wIdx].exercises.forEachIndexed { origIdx, ex ->
                val g = requireNotNull(PpluProgram.volumeGroupIndexFor(wIdx, origIdx))
                totals[g] += ex.numSets
            }
        }
        assertEquals(75, totals.sum())
        ululVolume.forEachIndexed { idx, metric ->
            assertEquals("UL+UL group $idx (${metric.muscle}) mismatch", metric.sets, totals[idx])
        }

        // Order locks & swaps in UL + UL
        assertFalse(PpluProgram.isOrderLocked(4, 0))
        assertTrue(PpluProgram.isValidWorkoutOrder(4, listOf(1, 0, 3, 2, 6, 4, 5)))
        assertFalse(PpluProgram.isValidWorkoutOrder(4, listOf(0, 2, 1, 3, 4, 5, 6)))
        assertTrue(PpluProgram.isOrderLocked(5, 0))
        assertFalse(PpluProgram.isOrderLocked(5, 1))
        assertTrue(PpluProgram.isOrderLocked(7, 0))
        assertTrue(PpluProgram.isOrderLocked(7, 1))
        assertTrue(PpluProgram.isOrderLocked(7, 2))
        assertTrue(PpluProgram.isValidWorkoutOrder(7, listOf(0, 1, 2, 4, 3)))

        // Antagonist cold muscle warmup checks for UL + UL
        assertTrue(WarmupCalculator.isColdMuscle(4, 0, 0))
        assertTrue(WarmupCalculator.isColdMuscle(4, 1, 1))
        assertFalse(WarmupCalculator.isColdMuscle(4, 2, 2))
        assertTrue(WarmupCalculator.isColdMuscle(5, 1, 1))
        assertTrue(WarmupCalculator.isColdMuscle(6, 1, 1))
        assertTrue(WarmupCalculator.isColdMuscle(7, 1, 1))

        // Pulley & Plate calculator compatibility for renamed variant in UPPER B
        val upperBWideRow = requireNotNull(PpluProgram.variantAt(6, 3, 0))
        assertTrue(PulleyCalculator.isPulleyVariant(upperBWideRow))
        assertTrue(PlateCalculator.isPlateCompatibleVariant(PpluProgram.variantAt(7, 0, 0)))
        assertTrue(PlateCalculator.isPlateCompatibleVariant(PpluProgram.variantAt(7, 0, 2)))
    }
}
