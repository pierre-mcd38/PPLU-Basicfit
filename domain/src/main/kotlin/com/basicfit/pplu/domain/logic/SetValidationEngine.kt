package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ArchivePreview
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.HistoryPoint
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.model.WorkoutSessionLog

/**
 * Résultat du basculement de validation d'une série (bouton ✓).
 */
data class ToggleSetResult(
    val updatedRecord: ExerciseRecord,
    val nowDone: Boolean,
    val shouldStartRestTimer: Boolean,
    val restSec: Int,
    val shouldEnsureSessionTimer: Boolean
)

/**
 * Résultat d'archivage d'une séance complète.
 */
data class ArchiveSessionResult(
    val updatedSnapshot: BackupSnapshot,
    val archivedExercisesCount: Int,
    val createdLog: WorkoutSessionLog? = null,
    val archivedRecordKeys: List<RecordKey> = emptyList(),
    val archivedExerciseIds: List<String> = emptyList()
)

/**
 * Valeurs suggérées (placeholder gris et auto-complétion sur ✓) pour une série donnée.
 */
data class SetPlaceholders(
    val kg: String,
    val reps: String
)

private fun nearestPreviousNonEmpty(
    sets: List<CurrentSetEntry>,
    setIdx: Int,
    selector: (CurrentSetEntry) -> String
): String = ((setIdx - 1) downTo 0)
    .asSequence()
    .map { sets.getOrNull(it)?.let(selector)?.trim().orEmpty() }
    .firstOrNull { it.isNotEmpty() }
    .orEmpty()

/**
 * Moteur pur de validation des séries, pré-remplissage et délégation vers
 * les moteurs d'archivage ([SessionArchiveEngine]) et de PR ([PersonalRecordsEngine]).
 */
object SetValidationEngine {

    const val SESSION_STALE_MS: Long = 12L * 60L * 60L * 1000L

    fun effectiveNumSets(
        exercise: ExerciseDefinition,
        deload: DeloadConfig = DeloadConfig()
    ): Int = if (deload.enabled && deload.mode == DeloadMode.SETS_MINUS_1) {
        (exercise.numSets - 1).coerceAtLeast(1)
    } else {
        exercise.numSets
    }

    fun normalizeRecord(record: ExerciseRecord?, numSets: Int): ExerciseRecord {
        val base = record ?: ExerciseRecord()
        val cur = base.currentSets.take(numSets).toMutableList()
        while (cur.size < numSets) cur.add(CurrentSetEntry())
        val last = base.lastSets.take(numSets).toMutableList()
        while (last.size < numSets) last.add(ArchivedSetEntry())
        return base.copy(
            currentSets = cur,
            lastSets = last
        )
    }

    fun hasAnyCurrentSetData(sets: List<CurrentSetEntry>): Boolean =
        sets.any { it.kg.trim().isNotEmpty() || it.reps.trim().isNotEmpty() || it.done }

    fun stepWeightValue(currentRaw: String, placeholderRaw: String, deltaKg: Double): String {
        val base = MetricFormatters.parseDecimalInput(currentRaw)
            ?: MetricFormatters.parseDecimalInput(placeholderRaw)
            ?: 0.0
        val next = (base + deltaKg).coerceAtLeast(0.0)
        return PlateCalculator.formatPreciseWeight(next)
    }

    fun stepRepsValue(currentRaw: String, placeholderRaw: String, deltaReps: Int): String {
        val base = currentRaw.trim().toIntOrNull()
            ?: placeholderRaw.trim().toIntOrNull()
            ?: 0
        val next = (base + deltaReps).coerceAtLeast(0)
        return next.toString()
    }

    fun resolveSetPlaceholders(
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        setIdx: Int
    ): SetPlaceholders {
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1
        val kg = nearestPreviousNonEmpty(record.currentSets, setIdx) { it.kg }.ifEmpty {
            val rawLastKg = record.lastSets.getOrNull(setIdx)?.kg?.trim().orEmpty()
            if (isPulley) PulleyCalculator.convertPulleyWeight(rawLastKg, lastRatio, curRatio) else rawLastKg
        }
        val reps = nearestPreviousNonEmpty(record.currentSets, setIdx) { it.reps }
            .ifEmpty { record.lastSets.getOrNull(setIdx)?.reps?.trim().orEmpty() }
        return SetPlaceholders(kg = kg, reps = reps)
    }

    fun toggleSetDone(
        exercise: ExerciseDefinition,
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        setIdx: Int
    ): ToggleSetResult {
        val restSec = exercise.effectiveRestSec(variant)
        val norm = normalizeRecord(record, exercise.numSets)
        val curSet = norm.currentSets.getOrNull(setIdx)
            ?: return ToggleSetResult(norm, nowDone = false, shouldStartRestTimer = false, restSec = restSec, shouldEnsureSessionTimer = false)

        if (!curSet.done) {
            val isPulley = PulleyCalculator.isPulleyVariant(variant)
            val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.pulleyRatio) else 1
            val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.lastPulleyRatio) else 1
            val placeholders = resolveSetPlaceholders(variant, norm, setIdx)

            val nextKg = curSet.kg.ifBlank {
                val rawFirstLastKg = norm.lastSets.firstOrNull()?.kg?.trim().orEmpty()
                val firstLastKg = if (isPulley) {
                    PulleyCalculator.convertPulleyWeight(rawFirstLastKg, lastRatio, curRatio)
                } else {
                    rawFirstLastKg
                }
                placeholders.kg.ifEmpty { firstLastKg }
            }
            val nextReps = curSet.reps.ifBlank { placeholders.reps.ifEmpty { exercise.repMin.toString() } }

            val updatedSets = norm.currentSets.toMutableList()
            updatedSets[setIdx] = curSet.copy(kg = nextKg, reps = nextReps, done = true)
            return ToggleSetResult(
                updatedRecord = norm.copy(currentSets = updatedSets),
                nowDone = true,
                shouldStartRestTimer = true,
                restSec = restSec,
                shouldEnsureSessionTimer = true
            )
        }

        val updatedSets = norm.currentSets.toMutableList()
        updatedSets[setIdx] = curSet.copy(done = false)
        return ToggleSetResult(
            updatedRecord = norm.copy(currentSets = updatedSets),
            nowDone = false,
            shouldStartRestTimer = false,
            restSec = restSec,
            shouldEnsureSessionTimer = false
        )
    }

    fun prefillFromLastSession(
        exercise: ExerciseDefinition,
        variant: ExerciseVariant?,
        record: ExerciseRecord
    ): Pair<ExerciseRecord, Boolean> {
        val norm = normalizeRecord(record, exercise.numSets)
        if (!ProgressionEngine.hasAnyArchivedSetData(norm.lastSets)) {
            return norm to false
        }
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.lastPulleyRatio) else 1
        val converted = isPulley && curRatio != lastRatio

        val updatedSets = (0 until exercise.numSets).map { idx ->
            val last = norm.lastSets.getOrNull(idx) ?: ArchivedSetEntry()
            val prevDone = norm.currentSets.getOrNull(idx)?.done ?: false
            val kgVal = if (isPulley) {
                PulleyCalculator.convertPulleyWeight(last.kg, lastRatio, curRatio)
            } else {
                last.kg
            }
            CurrentSetEntry(kg = kgVal, reps = last.reps, done = prevDone)
        }
        return norm.copy(currentSets = updatedSets) to converted
    }

    /**
     * Applique l'objectif conseillé par le coach Double Progression aux séries non encore validées.
     */
    fun applyProgressionTarget(
        exercise: ExerciseDefinition,
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        advice: ProgressionAdvice,
        deload: DeloadConfig = DeloadConfig()
    ): Pair<ExerciseRecord, Boolean> {
        val norm = normalizeRecord(record, exercise.numSets)
        val activeNumSets = effectiveNumSets(exercise, deload)
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.lastPulleyRatio) else 1
        val converted = isPulley && curRatio != lastRatio

        val firstConvertedLastKg = norm.lastSets
            .asSequence()
            .map { last ->
                if (isPulley) PulleyCalculator.convertPulleyWeight(last.kg, lastRatio, curRatio)
                else last.kg.trim()
            }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

        val updatedSets = (0 until exercise.numSets).map { idx ->
            val existing = norm.currentSets[idx]
            if (idx >= activeNumSets || existing.done) {
                existing
            } else {
                buildProgressionSet(
                    exercise = exercise,
                    advice = advice,
                    last = norm.lastSets.getOrNull(idx),
                    firstConvertedLastKg = firstConvertedLastKg,
                    isPulley = isPulley,
                    lastRatio = lastRatio,
                    curRatio = curRatio
                )
            }
        }
        return norm.copy(currentSets = updatedSets) to converted
    }

    private fun buildProgressionSet(
        exercise: ExerciseDefinition,
        advice: ProgressionAdvice,
        last: ArchivedSetEntry?,
        firstConvertedLastKg: String,
        isPulley: Boolean,
        lastRatio: Int,
        curRatio: Int
    ): CurrentSetEntry {
        val lastKgConverted = if (isPulley) {
            PulleyCalculator.convertPulleyWeight(last?.kg, lastRatio, curRatio).trim()
        } else {
            last?.kg?.trim().orEmpty()
        }
        val fallbackKg = lastKgConverted.ifEmpty { firstConvertedLastKg }
        val lastReps = last?.reps?.trim()?.toIntOrNull()

        return when (advice) {
            is ProgressionAdvice.UpWeight -> CurrentSetEntry(
                kg = advice.nextKg?.let { PlateCalculator.formatPreciseWeight(it) } ?: fallbackKg,
                reps = advice.targetRepMin.toString(),
                done = false
            )
            is ProgressionAdvice.UpReps -> CurrentSetEntry(
                kg = fallbackKg,
                reps = if (lastReps != null && lastReps > 0) {
                    minOf(lastReps + advice.repDelta, advice.targetRepMax).toString()
                } else {
                    exercise.repMin.toString()
                },
                done = false
            )
            is ProgressionAdvice.Maintain -> CurrentSetEntry(
                kg = advice.targetKg?.let { PlateCalculator.formatPreciseWeight(it) } ?: fallbackKg,
                reps = advice.targetReps?.toString()
                    ?: lastReps?.takeIf { it > 0 }?.toString()
                    ?: exercise.repMin.toString(),
                done = false
            )
            is ProgressionAdvice.Deload -> CurrentSetEntry(
                kg = advice.targetKg?.let { PlateCalculator.formatPreciseWeight(it) } ?: fallbackKg,
                reps = lastReps?.takeIf { it > 0 }?.toString() ?: exercise.repMin.toString(),
                done = false
            )
        }
    }

    fun restoreHistoryEntry(
        exercise: ExerciseDefinition,
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        historyIdx: Int
    ): Pair<ExerciseRecord, Boolean> {
        val norm = normalizeRecord(record, exercise.numSets)
        val entry = norm.history.getOrNull(historyIdx) ?: return norm to false
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.pulleyRatio) else 1
        val entryRatio = if (isPulley) PulleyCalculator.normalizeRatio(entry.pulleyRatio) else 1
        val converted = isPulley && curRatio != entryRatio

        val updatedSets = norm.currentSets.mapIndexed { idx, existing ->
            val histSet = entry.sets.getOrNull(idx)
            if (histSet != null) {
                val kgVal = if (isPulley) {
                    PulleyCalculator.convertPulleyWeight(histSet.kg, entryRatio, curRatio)
                } else {
                    histSet.kg
                }
                CurrentSetEntry(kg = kgVal, reps = histSet.reps, done = false)
            } else {
                existing
            }
        }
        return norm.copy(currentSets = updatedSets) to converted
    }

    fun computeSessionStats(
        snapshot: BackupSnapshot,
        workoutIdx: Int,
        nowMs: Long,
        deload: DeloadConfig = DeloadConfig()
    ): SessionStats = SessionArchiveEngine.computeSessionStats(snapshot, workoutIdx, nowMs, deload)

    fun computeArchivePreview(
        snapshot: BackupSnapshot,
        workoutIdx: Int,
        deload: DeloadConfig = DeloadConfig()
    ): ArchivePreview = SessionArchiveEngine.computeArchivePreview(snapshot, workoutIdx, deload)

    fun archiveWorkoutSession(
        snapshot: BackupSnapshot,
        workoutIdx: Int,
        todayDateLabel: String,
        nowMs: Long,
        deload: DeloadConfig = DeloadConfig()
    ): ArchiveSessionResult = SessionArchiveEngine.archiveWorkoutSession(
        snapshot = snapshot,
        workoutIdx = workoutIdx,
        todayDateLabel = todayDateLabel,
        nowMs = nowMs,
        deload = deload
    )

    fun computePrAndHistoryPoints(
        variant: ExerciseVariant?,
        record: ExerciseRecord
    ): Pair<PrSummary, List<HistoryPoint>> = PersonalRecordsEngine.computePrAndHistoryPoints(variant, record)
}
