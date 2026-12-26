package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.BiomechanicsRule
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.ProgramDefinition
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VolumeMetric
import com.basicfit.pplu.domain.model.WorkoutPlan

/**
 * Catalogue statique complet multi-programmes Basic-Fit (PPL + U et UL + UL).
 * Façade rétrocompatible déléguant les séances, règles et recherches aux modules dédiés.
 */
object PpluProgram {

    val workouts: List<WorkoutPlan> = listOf(
        ppluPushWorkout,
        ppluPullWorkout,
        ppluLegsWorkout,
        ppluUpperWorkout
    )

    private val ululWorkouts: List<WorkoutPlan> by lazy {
        listOf(
            ululUpperAWorkout,
            ululLowerAWorkout,
            ululUpperBWorkout,
            ululLowerBWorkout
        )
    }

    val allWorkouts: List<WorkoutPlan> by lazy { workouts + ululWorkouts }

    val volumeData: List<VolumeMetric> = PpluProgramRules.ppluVolumeData

    val biomechanicsRules: List<BiomechanicsRule> = PpluProgramRules.biomechanicsRules

    fun definitionFor(program: TrainingProgram): ProgramDefinition =
        PpluCatalogQueries.definitionFor(program)

    fun workoutIndicesFor(program: TrainingProgram): List<Int> =
        PpluCatalogQueries.workoutIndicesFor(program)

    fun workoutsFor(program: TrainingProgram): List<WorkoutPlan> =
        PpluCatalogQueries.workoutsFor(program)

    fun workoutAt(workoutIdx: Int): WorkoutPlan? =
        PpluCatalogQueries.workoutAt(workoutIdx)

    fun programForWorkoutIdx(workoutIdx: Int): TrainingProgram =
        PpluCatalogQueries.programForWorkoutIdx(workoutIdx)

    fun volumeDataFor(program: TrainingProgram): List<VolumeMetric> =
        PpluCatalogQueries.volumeDataFor(program)

    fun nextWorkoutIdxInProgram(program: TrainingProgram, currentWorkoutIdx: Int): Int =
        PpluCatalogQueries.nextWorkoutIdxInProgram(program, currentWorkoutIdx)

    fun defaultOrder(workoutIdx: Int): List<Int> =
        PpluCatalogQueries.defaultOrder(workoutIdx)

    fun isOrderLocked(workoutIdx: Int, origIdx: Int): Boolean =
        PpluCatalogQueries.isOrderLocked(workoutIdx, origIdx)

    fun canSwapPositions(workoutIdx: Int, order: List<Int>, posIdx: Int, delta: Int): Boolean =
        PpluCatalogQueries.canSwapPositions(workoutIdx, order, posIdx, delta)

    fun isValidWorkoutOrder(workoutIdx: Int, order: List<Int>?): Boolean =
        PpluCatalogQueries.isValidWorkoutOrder(workoutIdx, order)

    fun exerciseAt(workoutIdx: Int, origIdx: Int): ExerciseDefinition? =
        PpluCatalogQueries.exerciseAt(workoutIdx, origIdx)

    fun variantAt(workoutIdx: Int, origIdx: Int, variantIdx: Int): ExerciseVariant? =
        PpluCatalogQueries.variantAt(workoutIdx, origIdx, variantIdx)

    /**
     * Associe chaque exercice (tous programmes confondus) à son index de volume musculaire (0..6).
     */
    fun volumeGroupIndexFor(workoutIdx: Int, origIdx: Int): Int? =
        PpluProgramRules.volumeGroupIndexFor(workoutIdx, origIdx)

    fun canonicalExerciseId(workoutIdx: Int, origIdx: Int, variantIdx: Int): String? =
        PpluCatalogQueries.canonicalExerciseId(workoutIdx, origIdx, variantIdx)

    fun canonicalExerciseId(key: RecordKey): String? =
        PpluCatalogQueries.canonicalExerciseId(key)

    fun canonicalExerciseIdOrFallback(key: RecordKey): String =
        PpluCatalogQueries.canonicalExerciseIdOrFallback(key)

    fun slotsForExerciseId(exerciseId: String, program: TrainingProgram? = null): List<RecordKey> =
        PpluCatalogQueries.slotsForExerciseId(exerciseId, program)

    fun allCanonicalExerciseIds(): Set<String> =
        PpluCatalogQueries.allCanonicalExerciseIds()

    fun defaultNumSetsForExerciseId(exerciseId: String): Int =
        PpluCatalogQueries.defaultNumSetsForExerciseId(exerciseId)
}
