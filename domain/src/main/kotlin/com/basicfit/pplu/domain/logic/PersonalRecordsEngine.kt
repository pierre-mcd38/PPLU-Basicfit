package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.HistoryPoint
import com.basicfit.pplu.domain.model.PersonalRecordsSummary
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VariantPersonalRecord
import com.basicfit.pplu.domain.model.WorkoutPersonalRecordsGroup
import com.basicfit.pplu.domain.program.PpluProgram
import kotlin.math.max

/**
 * Moteur interne de calcul des records personnels (PR), points d'évolution
 * et regroupement multi-programmes sans doublons.
 */
internal object PersonalRecordsEngine {

    /**
     * Calcule le PR historique et la série de points chronologiques (du plus ancien au plus récent)
     * pour le badge PR et le mini graphique d'évolution.
     */
    fun computePrAndHistoryPoints(
        variant: ExerciseVariant?,
        record: ExerciseRecord
    ): Pair<PrSummary, List<HistoryPoint>> {
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1

        var histBestKg = 0.0
        var histBestE1Rm = 0.0
        val pointsChrono = mutableListOf<HistoryPoint>()

        // L'historique stocké est du plus récent (0) au plus ancien ; on inverse pour tracer gauche -> droite
        record.history.asReversed().forEach { entry ->
            val entryRatio = if (isPulley) PulleyCalculator.normalizeRatio(entry.pulleyRatio) else 1
            val (maxKg, bestE1Rm) = evaluateArchivedSetsBest(entry.sets, isPulley, entryRatio, curRatio)
            if (maxKg > 0.0) {
                histBestKg = max(histBestKg, maxKg)
                histBestE1Rm = max(histBestE1Rm, bestE1Rm)
                pointsChrono.add(HistoryPoint(entry.date, maxKg, bestE1Rm))
            }
        }

        if (histBestKg == 0.0 && record.lastSets.isNotEmpty()) {
            val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1
            val (lastMax, lastE1Rm) = evaluateArchivedSetsBest(record.lastSets, isPulley, lastRatio, curRatio)
            histBestKg = lastMax
            histBestE1Rm = lastE1Rm
        }

        if (histBestKg == 0.0) {
            return computeBodyweightPrAndPoints(record)
        }

        val currentBeatsPr = record.currentSets.any { s ->
            val metrics = normalizedSetMetrics(s.kg, s.reps, isPulley, curRatio, curRatio)
            metrics != null && (metrics.first > histBestKg || metrics.second > histBestE1Rm + 0.25)
        }

        return PrSummary(
            bestWeightKg = histBestKg,
            bestEstimated1Rm = histBestE1Rm,
            currentBeatsPr = currentBeatsPr
        ) to pointsChrono
    }

    fun computePersonalRecords(
        snapshot: BackupSnapshot,
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): PersonalRecordsSummary {
        val norm = if (snapshot.records.isNotEmpty()) BackupMigrator.normalize(snapshot) else snapshot
        val recordsByWorkout = linkedMapOf<Int, MutableList<VariantPersonalRecord>>()

        norm.exercisePerformances.forEach { (exerciseId, perf) ->
            val key = pickRepresentativeSlot(exerciseId, perf, norm.selectedVariants, activeProgram)
                ?: return@forEach
            val ex = PpluProgram.exerciseAt(key.workoutIdx, key.exerciseOrigIdx) ?: return@forEach
            val variant = ex.variants.getOrNull(key.variantIdx) ?: return@forEach
            val rec = ExerciseRecord.compose(perf, null)
            buildVariantPersonalRecord(exerciseId, key, ex, variant, rec)?.let { pr ->
                recordsByWorkout.getOrPut(key.workoutIdx) { mutableListOf() }.add(pr)
            }
        }

        val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
        val orderedWorkoutIndices = programIndices + PpluProgram.allWorkouts.indices.filterNot { it in programIndices }

        val groups = orderedWorkoutIndices.mapNotNull { wIdx ->
            val workout = PpluProgram.workoutAt(wIdx) ?: return@mapNotNull null
            val records = recordsByWorkout[wIdx]
                ?.sortedWith(compareBy<VariantPersonalRecord> { it.exerciseOrigIdx }.thenBy { it.variantIdx })
                .orEmpty()
            if (records.isEmpty()) {
                null
            } else {
                WorkoutPersonalRecordsGroup(
                    workoutIdx = wIdx,
                    workoutShortTab = workout.shortTab,
                    workoutTitle = workout.title,
                    records = records
                )
            }
        }
        return PersonalRecordsSummary(
            totalRecords = groups.sumOf { it.records.size },
            groups = groups
        )
    }

    private fun computeBodyweightPrAndPoints(record: ExerciseRecord): Pair<PrSummary, List<HistoryPoint>> {
        var histBestReps = 0
        val pointsChrono = mutableListOf<HistoryPoint>()
        record.history.asReversed().forEach { entry ->
            val maxReps = entry.sets.mapNotNull { it.reps.trim().toIntOrNull()?.takeIf { r -> r > 0 } }.maxOrNull() ?: 0
            if (maxReps > 0) {
                histBestReps = max(histBestReps, maxReps)
                pointsChrono.add(HistoryPoint(entry.date, 0.0, 0.0, maxReps = maxReps))
            }
        }
        if (histBestReps == 0 && record.lastSets.isNotEmpty()) {
            histBestReps = record.lastSets.mapNotNull { it.reps.trim().toIntOrNull()?.takeIf { r -> r > 0 } }.maxOrNull() ?: 0
        }
        if (histBestReps <= 0) {
            return PrSummary(0.0, 0.0, currentBeatsPr = false) to emptyList()
        }
        val currentBeatsPr = record.currentSets.any { (it.reps.trim().toIntOrNull() ?: 0) > histBestReps }
        return PrSummary(
            bestWeightKg = 0.0,
            bestEstimated1Rm = 0.0,
            currentBeatsPr = currentBeatsPr,
            bestReps = histBestReps,
            isBodyweightMode = true
        ) to pointsChrono
    }

    private fun evaluateArchivedSetsBest(
        sets: List<ArchivedSetEntry>,
        isPulley: Boolean,
        sourceRatio: Int,
        targetRatio: Int
    ): Pair<Double, Double> {
        var maxKg = 0.0
        var bestE1Rm = 0.0
        sets.forEach { s ->
            val metrics = normalizedSetMetrics(s.kg, s.reps, isPulley, sourceRatio, targetRatio)
            if (metrics != null) {
                maxKg = max(maxKg, metrics.first)
                bestE1Rm = max(bestE1Rm, metrics.second)
            }
        }
        return maxKg to bestE1Rm
    }

    private fun normalizedSetMetrics(
        kgStr: String,
        repsStr: String,
        isPulley: Boolean,
        sourceRatio: Int,
        targetRatio: Int
    ): Pair<Double, Double>? {
        val kgNormStr = if (isPulley) PulleyCalculator.convertPulleyWeight(kgStr, sourceRatio, targetRatio) else kgStr
        val kg = MetricFormatters.parseDecimalInput(kgNormStr) ?: return null
        val reps = repsStr.trim().toIntOrNull() ?: 0
        if (kg <= 0.0 || reps <= 0) return null
        return kg to (kg * (1.0 + reps / 30.0))
    }

    private fun pickRepresentativeSlot(
        exerciseId: String,
        perf: ExercisePerformance,
        selectedVariants: Map<String, Int>,
        activeProgram: TrainingProgram
    ): RecordKey? {
        val programSlots = PpluProgram.slotsForExerciseId(exerciseId, activeProgram)
        val slots = programSlots.ifEmpty { PpluProgram.slotsForExerciseId(exerciseId) }
        if (slots.isEmpty()) return null
        if (slots.size == 1) return slots.first()

        perf.history.firstNotNullOfOrNull { entry ->
            entry.workoutIdx?.let { wIdx -> slots.firstOrNull { it.workoutIdx == wIdx } }
        }?.let { return it }
        slots.firstOrNull { slot ->
            selectedVariants["${slot.workoutIdx}_${slot.exerciseOrigIdx}"] == slot.variantIdx
        }?.let { return it }
        return slots.firstOrNull { it.variantIdx == 0 } ?: slots.first()
    }

    private fun buildVariantPersonalRecord(
        exerciseId: String,
        key: RecordKey,
        ex: ExerciseDefinition,
        variant: ExerciseVariant,
        rec: ExerciseRecord
    ): VariantPersonalRecord? {
        val (prSummary, points) = computePrAndHistoryPoints(variant, rec)
        val hasWeightedPr = !prSummary.isBodyweightMode && prSummary.bestWeightKg > 0.0
        val hasBodyweightPr = prSummary.isBodyweightMode && prSummary.bestReps > 0
        if (!hasWeightedPr && !hasBodyweightPr) return null

        val sessionsCount = if (points.isNotEmpty()) points.size else 1
        val bestWeightDate: String?
        val best1RmDate: String?
        when {
            points.isNotEmpty() && prSummary.isBodyweightMode -> {
                bestWeightDate = points.lastOrNull { it.maxReps >= prSummary.bestReps }?.dateLabel ?: rec.lastDate
                best1RmDate = null
            }
            points.isNotEmpty() -> {
                bestWeightDate = points.lastOrNull {
                    it.maxKgNormalized >= prSummary.bestWeightKg - 0.001
                }?.dateLabel ?: rec.lastDate
                best1RmDate = points.lastOrNull {
                    it.bestEstimated1Rm >= prSummary.bestEstimated1Rm - 0.001
                }?.dateLabel ?: rec.lastDate
            }
            else -> {
                bestWeightDate = rec.lastDate
                best1RmDate = if (prSummary.isBodyweightMode) null else rec.lastDate
            }
        }

        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val pulleyRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.pulleyRatio) else null

        return VariantPersonalRecord(
            workoutIdx = key.workoutIdx,
            exerciseOrigIdx = key.exerciseOrigIdx,
            variantIdx = key.variantIdx,
            muscle = ex.muscle,
            variantName = variant.name,
            bestWeightKg = prSummary.bestWeightKg,
            bestEstimated1Rm = prSummary.bestEstimated1Rm,
            bestReps = prSummary.bestReps,
            isBodyweightMode = prSummary.isBodyweightMode,
            isPulley = isPulley,
            pulleyRatio = pulleyRatio,
            bestWeightDate = bestWeightDate,
            best1RmDate = best1RmDate,
            sessionsCount = sessionsCount,
            exerciseId = exerciseId
        )
    }
}
