package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.ProgramDefinition
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VolumeMetric
import com.basicfit.pplu.domain.model.WorkoutPlan

/**
 * Fonctions de recherche, réutilisation canonique de variantes, gestion d'ordre/verrous
 * et indexation croisée entre programmes.
 */
internal object PpluCatalogQueries {

    private val canonicalVariants: Map<String, ExerciseVariant> by lazy {
        buildMap {
            PpluProgram.workouts.forEach { workout ->
                workout.exercises.forEach { ex ->
                    ex.variants.forEach { variant ->
                        if (variant.id.isNotBlank() && !containsKey(variant.id)) {
                            put(variant.id, variant.copy(rest = null, restSec = null))
                        }
                    }
                }
            }
        }
    }

    private val slotsByExerciseId: Map<String, List<RecordKey>> by lazy {
        val map = linkedMapOf<String, MutableList<RecordKey>>()
        PpluProgram.allWorkouts.forEachIndexed { wIdx, workout ->
            workout.exercises.forEachIndexed { origIdx, ex ->
                ex.variants.forEachIndexed { vIdx, variant ->
                    if (variant.id.isNotBlank()) {
                        map.getOrPut(variant.id) { mutableListOf() }.add(RecordKey(wIdx, origIdx, vIdx))
                    }
                }
            }
        }
        map
    }

    private val numSetsByExerciseId: Map<String, Int> by lazy {
        slotsByExerciseId.mapValues { (_, slots) ->
            val first = slots.firstOrNull()
            first?.let { exerciseAt(it.workoutIdx, it.exerciseOrigIdx)?.numSets } ?: 3
        }
    }

    fun reuseVariant(
        id: String,
        overrideName: String? = null,
        overrideRest: String? = null,
        overrideRestSec: Int? = null
    ): ExerciseVariant {
        val base = requireNotNull(canonicalVariants[id]) { "Identifiant canonique inconnu : $id" }
        return base.copy(
            name = overrideName ?: base.name,
            rest = overrideRest,
            restSec = overrideRestSec
        )
    }

    fun definitionFor(program: TrainingProgram): ProgramDefinition =
        PpluProgramRules.programDefinitions.getValue(program)

    fun workoutIndicesFor(program: TrainingProgram): List<Int> =
        definitionFor(program).workoutIndices

    fun workoutsFor(program: TrainingProgram): List<WorkoutPlan> =
        workoutIndicesFor(program).map { PpluProgram.allWorkouts[it] }

    fun workoutAt(workoutIdx: Int): WorkoutPlan? =
        PpluProgram.allWorkouts.getOrNull(workoutIdx)

    fun programForWorkoutIdx(workoutIdx: Int): TrainingProgram =
        PpluProgramRules.programDefinitions.values.firstOrNull { workoutIdx in it.workoutIndices }?.program
            ?: TrainingProgram.PPL_U

    fun volumeDataFor(program: TrainingProgram): List<VolumeMetric> =
        definitionFor(program).volumeData

    fun nextWorkoutIdxInProgram(program: TrainingProgram, currentWorkoutIdx: Int): Int {
        val indices = workoutIndicesFor(program)
        val pos = indices.indexOf(currentWorkoutIdx)
        return if (pos >= 0) indices[(pos + 1) % indices.size] else indices.first()
    }

    fun defaultOrder(workoutIdx: Int): List<Int> {
        val count = PpluProgram.allWorkouts.getOrNull(workoutIdx)?.exercises?.size ?: return emptyList()
        if (workoutIdx == 2 && count == 7) {
            return listOf(0, 1, 3, 2, 4, 5, 6)
        }
        return (0 until count).toList()
    }

    fun isOrderLocked(workoutIdx: Int, origIdx: Int): Boolean =
        exerciseAt(workoutIdx, origIdx)?.orderGroup == null

    fun canSwapPositions(workoutIdx: Int, order: List<Int>, posIdx: Int, delta: Int): Boolean {
        val exercises = PpluProgram.allWorkouts.getOrNull(workoutIdx)?.exercises ?: return false
        val target = posIdx + delta
        if (posIdx !in order.indices || target !in order.indices) return false
        val exA = exercises.getOrNull(order[posIdx]) ?: return false
        val exB = exercises.getOrNull(order[target]) ?: return false
        return exA.orderGroup != null && exA.orderGroup == exB.orderGroup
    }

    fun isValidWorkoutOrder(workoutIdx: Int, order: List<Int>?): Boolean {
        val exercises = PpluProgram.allWorkouts.getOrNull(workoutIdx)?.exercises ?: return false
        if (order == null || order.size != exercises.size) return false
        val seen = HashSet<Int>(exercises.size)
        for (value in order) {
            if (value !in exercises.indices || !seen.add(value)) {
                return false
            }
        }
        if (seen.size != exercises.size) return false
        for (pos in exercises.indices) {
            val defEx = exercises[pos]
            val curEx = exercises[order[pos]]
            if (defEx.orderGroup == null) {
                if (order[pos] != pos) return false
            } else if (curEx.orderGroup != defEx.orderGroup) {
                return false
            }
        }
        return true
    }

    fun exerciseAt(workoutIdx: Int, origIdx: Int): ExerciseDefinition? =
        PpluProgram.allWorkouts.getOrNull(workoutIdx)?.exercises?.getOrNull(origIdx)

    fun variantAt(workoutIdx: Int, origIdx: Int, variantIdx: Int): ExerciseVariant? =
        exerciseAt(workoutIdx, origIdx)?.variants?.getOrNull(variantIdx)

    fun canonicalExerciseId(workoutIdx: Int, origIdx: Int, variantIdx: Int): String? =
        variantAt(workoutIdx, origIdx, variantIdx)?.id?.takeIf { it.isNotBlank() }

    fun canonicalExerciseId(key: RecordKey): String? =
        canonicalExerciseId(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)

    fun canonicalExerciseIdOrFallback(key: RecordKey): String =
        canonicalExerciseId(key) ?: "legacy_${key.toStorageKey()}"

    fun slotsForExerciseId(exerciseId: String, program: TrainingProgram? = null): List<RecordKey> {
        val all = slotsByExerciseId[exerciseId].orEmpty()
        if (program == null) return all
        val indices = workoutIndicesFor(program).toSet()
        return all.filter { it.workoutIdx in indices }
    }

    fun allCanonicalExerciseIds(): Set<String> =
        slotsByExerciseId.keys

    fun defaultNumSetsForExerciseId(exerciseId: String): Int =
        numSetsByExerciseId[exerciseId] ?: 3
}
