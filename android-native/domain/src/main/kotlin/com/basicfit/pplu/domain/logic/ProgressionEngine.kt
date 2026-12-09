package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.ProgressionAdvice
import kotlin.math.floor

/**
 * Coach Double Progression :
 * - Si toutes les séries de la dernière séance atteignent repMax -> monter la charge (+2.5 kg en 1:1, +5 kg en 2:1) et viser repMin
 * - Sinon -> garder la charge et viser +1 rep jusqu'à repMax
 */
object ProgressionEngine {

    fun hasAnyArchivedSetData(sets: List<ArchivedSetEntry>): Boolean =
        sets.any { it.kg.trim().isNotEmpty() || it.reps.trim().isNotEmpty() }

    fun getAdvice(
        exercise: ExerciseDefinition,
        variant: ExerciseVariant?,
        record: ExerciseRecord
    ): ProgressionAdvice? {
        val activeLastSets = record.lastSets.take(exercise.numSets)
        if (!hasAnyArchivedSetData(activeLastSets)) return null

        val repMin = exercise.repMin
        val repMax = exercise.repMax
        val validReps = activeLastSets.mapNotNull { s ->
            val r = s.reps.trim().toIntOrNull()
            if (r != null && r > 0) r else null
        }
        if (validReps.isEmpty()) return null

        val allHitMax = validReps.size >= exercise.numSets && validReps.all { it >= repMax }
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1

        val firstKgRaw = if (isPulley) {
            PulleyCalculator.convertPulleyWeight(activeLastSets.firstOrNull()?.kg, lastRatio, curRatio)
        } else {
            activeLastSets.firstOrNull()?.kg.orEmpty()
        }
        val firstKg = firstKgRaw.replace(',', '.').trim().toDoubleOrNull()
        val stepKg = if (curRatio == 2) 5.0 else 2.5

        if (allHitMax) {
            val nextKgVal = if (firstKg != null && firstKg > 0.0) {
                floor((firstKg + stepKg) * 2.0 + 0.5) / 2.0
            } else {
                null
            }
            val nextKgStr = if (nextKgVal != null) {
                "${PulleyCalculator.formatWeight(nextKgVal)} kg"
            } else {
                "+${PulleyCalculator.formatWeight(stepKg)} kg"
            }
            return ProgressionAdvice.UpWeight(
                nextKg = nextKgVal,
                stepKg = stepKg,
                targetRepMin = repMin,
                text = "Objectif : Monte à $nextKgStr (vise $repMin reps)"
            )
        }

        return ProgressionAdvice.UpReps(
            targetRepMax = repMax,
            text = "Objectif : Garde la charge & vise +1 rep (cible $repMax)"
        )
    }
}
