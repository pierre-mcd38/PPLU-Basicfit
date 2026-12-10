package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.StagnationStatus
import kotlin.math.abs
import kotlin.math.round

/**
 * Coach Double Progression :
 * - Palier personnalisable par variante (ex. 2 kg haltères, 5 ou 7 kg machines Matrix)
 * - Mode Semaine Deload temporaire (-15 % charge ou -1 série)
 * - Ressenti rapide (Facile / Cible / Échec) affinant les conseils
 * - Détection de stagnation après 3 séances normales sans progression
 */
object ProgressionEngine {

    val WEIGHT_INCREMENT_PRESETS_KG: List<Double> = listOf(1.0, 1.25, 2.0, 2.5, 5.0, 7.0, 10.0)

    fun sanitizeWeightIncrement(value: Double?): Double? {
        if (value == null || !value.isFinite() || value <= 0.0) return null
        val clamped = value.coerceIn(0.25, 50.0)
        return round(clamped * 100.0) / 100.0
    }

    fun resolveWeightStepKg(variant: ExerciseVariant?, record: ExerciseRecord): Double {
        sanitizeWeightIncrement(record.weightIncrementKg)?.let { return it }
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        return if (curRatio == 2) 5.0 else 2.5
    }

    fun hasAnyArchivedSetData(sets: List<ArchivedSetEntry>): Boolean =
        sets.any { it.kg.trim().isNotEmpty() || it.reps.trim().isNotEmpty() }

    fun getAdvice(
        exercise: ExerciseDefinition,
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        deload: DeloadConfig = DeloadConfig()
    ): ProgressionAdvice? {
        val activeNumSets = SetValidationEngine.effectiveNumSets(exercise, deload)
        val activeLastSets = record.lastSets.take(exercise.numSets)
        if (!hasAnyArchivedSetData(activeLastSets)) return null

        val repMin = exercise.repMin
        val repMax = exercise.repMax
        val validReps = activeLastSets.mapNotNull { s ->
            val r = s.reps.trim().toIntOrNull()
            if (r != null && r > 0) r else null
        }
        if (validReps.isEmpty()) return null

        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1

        val firstKgRaw = if (isPulley) {
            PulleyCalculator.convertPulleyWeight(activeLastSets.firstOrNull()?.kg, lastRatio, curRatio)
        } else {
            activeLastSets.firstOrNull()?.kg.orEmpty()
        }
        val firstKg = firstKgRaw.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0.0 }
        val stepKg = resolveWeightStepKg(variant, record)

        if (deload.enabled) {
            return when (deload.mode) {
                DeloadMode.LOAD_MINUS_15 -> {
                    val targetKg = firstKg?.let { base ->
                        val raw = base * 0.85
                        var snapped = (round(raw / stepKg) * stepKg).coerceAtLeast(0.0)
                        if (snapped >= base && base > stepKg) {
                            snapped = (base - stepKg).coerceAtLeast(0.0)
                        }
                        round(snapped * 100.0) / 100.0
                    }
                    val targetText = targetKg?.let { "${PlateCalculator.formatPreciseWeight(it)} kg" } ?: "-15 %"
                    ProgressionAdvice.Deload(
                        targetKg = targetKg,
                        reducedSets = null,
                        mode = DeloadMode.LOAD_MINUS_15,
                        text = "Deload -15 % : travaille à $targetText (technique propre)"
                    )
                }
                DeloadMode.SETS_MINUS_1 -> {
                    ProgressionAdvice.Deload(
                        targetKg = firstKg,
                        reducedSets = activeNumSets,
                        mode = DeloadMode.SETS_MINUS_1,
                        text = "Deload -1 série : garde la charge sur $activeNumSets série(s)"
                    )
                }
            }
        }

        val allHitMax = validReps.size >= exercise.numSets && validReps.all { it >= repMax }
        val lastFeeling = record.lastFeeling

        if (allHitMax) {
            if (lastFeeling == EffortFeeling.FAILURE) {
                val kgPrefix = firstKg?.let { "${PlateCalculator.formatPreciseWeight(it)} kg " } ?: ""
                return ProgressionAdvice.Maintain(
                    targetKg = firstKg,
                    targetReps = repMax,
                    text = "Échec atteint : consolide ${kgPrefix}à $repMax reps (RIR 1-2)"
                )
            }
            val nextKgVal = firstKg?.let { round((it + stepKg) * 100.0) / 100.0 }
            val nextKgStr = if (nextKgVal != null) {
                "${PlateCalculator.formatPreciseWeight(nextKgVal)} kg"
            } else {
                "+${PlateCalculator.formatPreciseWeight(stepKg)} kg"
            }
            val text = if (lastFeeling == EffortFeeling.EASY) {
                "Séance facile : monte à $nextKgStr (vise $repMin reps)"
            } else {
                "Objectif : Monte à $nextKgStr (vise $repMin reps)"
            }
            return ProgressionAdvice.UpWeight(
                nextKg = nextKgVal,
                stepKg = stepKg,
                targetRepMin = repMin,
                text = text
            )
        }

        return when (lastFeeling) {
            EffortFeeling.FAILURE -> ProgressionAdvice.Maintain(
                targetKg = firstKg,
                targetReps = null,
                text = "Échec atteint : maintiens la charge & stabilise tes reps"
            )
            EffortFeeling.EASY -> ProgressionAdvice.UpReps(
                targetRepMax = repMax,
                repDelta = 2,
                text = "Ressenti facile : garde la charge & vise +2 reps (cible $repMax)"
            )
            EffortFeeling.TARGET, null -> ProgressionAdvice.UpReps(
                targetRepMax = repMax,
                repDelta = 1,
                text = "Objectif : Garde la charge & vise +1 rep (cible $repMax)"
            )
        }
    }

    private data class SessionMetrics(
        val maxKg: Double,
        val bestE1Rm: Double,
        val totalReps: Int
    )

    fun detectStagnation(
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        thresholdSessions: Int = 3
    ): StagnationStatus {
        val safeThreshold = thresholdSessions.coerceAtLeast(2)
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val metrics = record.history
            .asSequence()
            .filter { !it.isDeload }
            .mapNotNull { entry ->
                val entryRatio = if (isPulley) PulleyCalculator.normalizeRatio(entry.pulleyRatio) else 1
                var maxKg = 0.0
                var bestE1Rm = 0.0
                var totalReps = 0
                var validCount = 0
                entry.sets.forEach { s ->
                    val reps = s.reps.trim().toIntOrNull() ?: 0
                    if (reps <= 0) return@forEach
                    val kgRaw = if (isPulley) {
                        PulleyCalculator.convertPulleyWeight(s.kg, entryRatio, 1)
                    } else {
                        s.kg
                    }
                    val kg = kgRaw.replace(',', '.').trim().toDoubleOrNull() ?: 0.0
                    validCount++
                    totalReps += reps
                    if (kg > maxKg) maxKg = kg
                    val e1rm = if (kg > 0.0) kg * (1.0 + reps / 30.0) else 0.0
                    if (e1rm > bestE1Rm) bestE1Rm = e1rm
                }
                if (validCount > 0) SessionMetrics(maxKg, bestE1Rm, totalReps) else null
            }
            .toList()

        if (metrics.size < safeThreshold) {
            return StagnationStatus(isStagnating = false, plateauSessions = 0)
        }

        fun didProgress(newer: SessionMetrics, older: SessionMetrics): Boolean {
            if (newer.maxKg > older.maxKg + 0.01) return true
            if (abs(newer.maxKg - older.maxKg) <= 0.01 && newer.totalReps > older.totalReps) return true
            if (newer.bestE1Rm > older.bestE1Rm + 0.25) return true
            return false
        }

        var plateauCount = 1
        for (i in 0 until metrics.lastIndex) {
            if (!didProgress(metrics[i], metrics[i + 1]) && !didProgress(metrics[0], metrics[i + 1])) {
                plateauCount++
            } else {
                break
            }
        }

        val stagnating = plateauCount >= safeThreshold
        return StagnationStatus(
            isStagnating = stagnating,
            plateauSessions = if (stagnating) plateauCount else 0
        )
    }
}
