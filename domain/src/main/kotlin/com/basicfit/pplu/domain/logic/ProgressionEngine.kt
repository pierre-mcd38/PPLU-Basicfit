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
 * - Palier standard (+2,5 kg en 1:1, +5 kg en 2:1)
 * - Mode Semaine Deload temporaire (-15 % charge ou -1 série)
 * - Ressenti rapide (Facile / Cible / Échec) affinant les conseils
 * - Détection de stagnation après 3 séances normales sans progression
 */
object ProgressionEngine {

    fun resolveWeightStepKg(variant: ExerciseVariant?, record: ExerciseRecord): Double {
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
        val activeLastSets = record.lastSets.take(exercise.numSets)
        if (!hasAnyArchivedSetData(activeLastSets)) return null

        val validReps = activeLastSets.mapNotNull { s -> s.reps.trim().toIntOrNull()?.takeIf { it > 0 } }
        if (validReps.isEmpty()) return null

        val firstKg = resolveFirstKg(variant, record, activeLastSets)
        val stepKg = resolveWeightStepKg(variant, record)

        if (deload.enabled) {
            val activeNumSets = SetValidationEngine.effectiveNumSets(exercise, deload)
            return buildDeloadAdvice(deload, firstKg, stepKg, activeNumSets)
        }

        val allHitMax = validReps.size >= exercise.numSets && validReps.all { it >= exercise.repMax }
        return if (allHitMax) {
            buildAllHitMaxAdvice(exercise, record.lastFeeling, firstKg, stepKg, validReps.max())
        } else {
            buildSubMaxAdvice(exercise.repMax, record.lastFeeling, firstKg)
        }
    }

    private fun resolveFirstKg(
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        activeLastSets: List<ArchivedSetEntry>
    ): Double? {
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1
        val firstKgRaw = if (isPulley) {
            PulleyCalculator.convertPulleyWeight(activeLastSets.firstOrNull()?.kg, lastRatio, curRatio)
        } else {
            activeLastSets.firstOrNull()?.kg.orEmpty()
        }
        return firstKgRaw.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    private fun buildDeloadAdvice(
        deload: DeloadConfig,
        firstKg: Double?,
        stepKg: Double,
        activeNumSets: Int
    ): ProgressionAdvice.Deload = when (deload.mode) {
        DeloadMode.LOAD_MINUS_15 -> {
            if (firstKg == null) {
                ProgressionAdvice.Deload(
                    targetKg = null,
                    reducedSets = null,
                    mode = DeloadMode.LOAD_MINUS_15,
                    text = "Deload PDC : réduis de 2-3 reps par série (technique propre)"
                )
            } else {
                val targetKg = firstKg.let { base ->
                    var snapped = (round((base * 0.85) / stepKg) * stepKg).coerceAtLeast(0.0)
                    if (snapped >= base && base > stepKg) {
                        snapped = (base - stepKg).coerceAtLeast(0.0)
                    }
                    round(snapped * 100.0) / 100.0
                }
                val targetText = "${PlateCalculator.formatPreciseWeight(targetKg)} kg"
                ProgressionAdvice.Deload(
                    targetKg = targetKg,
                    reducedSets = null,
                    mode = DeloadMode.LOAD_MINUS_15,
                    text = "Deload -15 % : travaille à $targetText (technique propre)"
                )
            }
        }
        DeloadMode.SETS_MINUS_1 -> ProgressionAdvice.Deload(
            targetKg = firstKg,
            reducedSets = activeNumSets,
            mode = DeloadMode.SETS_MINUS_1,
            text = if (firstKg == null) {
                "Deload -1 série : garde le rythme PDC sur $activeNumSets série(s)"
            } else {
                "Deload -1 série : garde la charge sur $activeNumSets série(s)"
            }
        )
    }

    private fun buildAllHitMaxAdvice(
        exercise: ExerciseDefinition,
        lastFeeling: EffortFeeling?,
        firstKg: Double?,
        stepKg: Double,
        maxValidReps: Int
    ): ProgressionAdvice {
        val repMin = exercise.repMin
        val repMax = exercise.repMax
        if (firstKg == null) {
            return buildBodyweightHitMaxAdvice(repMax, maxValidReps, lastFeeling, stepKg)
        }
        if (lastFeeling == EffortFeeling.FAILURE) {
            val kgPrefix = "${PlateCalculator.formatPreciseWeight(firstKg)} kg "
            return ProgressionAdvice.Maintain(
                targetKg = firstKg,
                targetReps = repMax,
                text = "Échec atteint : consolide ${kgPrefix}à $repMax reps (RIR 1-2)"
            )
        }
        val nextKgVal = round((firstKg + stepKg) * 100.0) / 100.0
        val nextKgStr = "${PlateCalculator.formatPreciseWeight(nextKgVal)} kg"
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

    private fun buildBodyweightHitMaxAdvice(
        repMax: Int,
        maxValidReps: Int,
        lastFeeling: EffortFeeling?,
        stepKg: Double
    ): ProgressionAdvice {
        if (lastFeeling == EffortFeeling.FAILURE) {
            return ProgressionAdvice.Maintain(
                targetKg = null,
                targetReps = repMax,
                text = "Échec atteint : consolide au PDC à $repMax reps (RIR 1-2)"
            )
        }
        val repDelta = if (lastFeeling == EffortFeeling.EASY) 2 else 1
        val nextTargetReps = maxOf(repMax, maxValidReps) + repDelta
        val stepStr = PlateCalculator.formatPreciseWeight(stepKg)
        val text = if (lastFeeling == EffortFeeling.EASY) {
            "Ressenti facile (PDC) : vise +2 reps (cible $nextTargetReps) ou leste (+$stepStr kg)"
        } else {
            "Objectif PDC : vise +1 rep (cible $nextTargetReps) ou leste (+$stepStr kg)"
        }
        return ProgressionAdvice.UpReps(
            targetRepMax = nextTargetReps,
            repDelta = repDelta,
            text = text
        )
    }

    private fun buildSubMaxAdvice(
        repMax: Int,
        lastFeeling: EffortFeeling?,
        firstKg: Double?
    ): ProgressionAdvice {
        if (firstKg == null) {
            return when (lastFeeling) {
                EffortFeeling.FAILURE -> ProgressionAdvice.Maintain(
                    targetKg = null,
                    targetReps = null,
                    text = "Échec atteint : stabilise tes reps au PDC (RIR 1-2)"
                )
                EffortFeeling.EASY -> ProgressionAdvice.UpReps(
                    targetRepMax = repMax,
                    repDelta = 2,
                    text = "Ressenti facile (PDC) : vise +2 reps (cible $repMax)"
                )
                EffortFeeling.TARGET, null -> ProgressionAdvice.UpReps(
                    targetRepMax = repMax,
                    repDelta = 1,
                    text = "Objectif PDC : vise +1 rep (cible $repMax)"
                )
            }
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
        val totalReps: Int,
        val maxReps: Int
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
            .mapNotNull { extractSessionMetrics(it.sets, isPulley, it.pulleyRatio) }
            .toList()

        if (metrics.size < safeThreshold) {
            return StagnationStatus(isStagnating = false, plateauSessions = 0)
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

    private fun extractSessionMetrics(
        sets: List<ArchivedSetEntry>,
        isPulley: Boolean,
        pulleyRatio: Int?
    ): SessionMetrics? {
        val entryRatio = if (isPulley) PulleyCalculator.normalizeRatio(pulleyRatio) else 1
        var maxKg = 0.0
        var bestE1Rm = 0.0
        var totalReps = 0
        var maxReps = 0
        var validCount = 0
        sets.forEach { s ->
            val reps = s.reps.trim().toIntOrNull() ?: 0
            if (reps <= 0) return@forEach
            val kgRaw = if (isPulley) PulleyCalculator.convertPulleyWeight(s.kg, entryRatio, 1) else s.kg
            val kg = kgRaw.replace(',', '.').trim().toDoubleOrNull() ?: 0.0
            validCount++
            totalReps += reps
            if (reps > maxReps) maxReps = reps
            if (kg > maxKg) maxKg = kg
            val e1rm = if (kg > 0.0) kg * (1.0 + reps / 30.0) else 0.0
            if (e1rm > bestE1Rm) bestE1Rm = e1rm
        }
        return if (validCount > 0) SessionMetrics(maxKg, bestE1Rm, totalReps, maxReps) else null
    }

    private fun didProgress(newer: SessionMetrics, older: SessionMetrics): Boolean {
        if (newer.maxKg <= 0.01 && older.maxKg <= 0.01) {
            return newer.maxReps > older.maxReps || newer.totalReps > older.totalReps
        }
        return newer.maxKg > older.maxKg + 0.01 ||
            (abs(newer.maxKg - older.maxKg) <= 0.01 && newer.totalReps > older.totalReps) ||
            newer.bestE1Rm > older.bestE1Rm + 0.25
    }
}
