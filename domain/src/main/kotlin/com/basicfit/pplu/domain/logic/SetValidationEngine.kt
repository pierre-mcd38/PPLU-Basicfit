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
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.HistoryPoint
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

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
    val createdLog: WorkoutSessionLog? = null
)

/**
 * Moteur pur de validation des séries, pré-remplissage, archivage, stats séance et records PR.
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
        val base = currentRaw.replace(',', '.').trim().toDoubleOrNull()
            ?: placeholderRaw.replace(',', '.').trim().toDoubleOrNull()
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

    fun toggleSetDone(
        exercise: ExerciseDefinition,
        variant: ExerciseVariant?,
        record: ExerciseRecord,
        setIdx: Int
    ): ToggleSetResult {
        val norm = normalizeRecord(record, exercise.numSets)
        val curSet = norm.currentSets.getOrNull(setIdx)
            ?: return ToggleSetResult(norm, nowDone = false, shouldStartRestTimer = false, restSec = exercise.restSec, shouldEnsureSessionTimer = false)

        if (!curSet.done) {
            val isPulley = PulleyCalculator.isPulleyVariant(variant)
            val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.pulleyRatio) else 1
            val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(norm.lastPulleyRatio) else 1

            var nextKg = curSet.kg
            if (nextKg.trim().isEmpty()) {
                val prevSetKg = if (setIdx > 0) norm.currentSets.getOrNull(setIdx - 1)?.kg?.trim().orEmpty() else ""
                val rawLastKg = norm.lastSets.getOrNull(setIdx)?.kg?.trim()
                    ?.ifEmpty { norm.lastSets.firstOrNull()?.kg?.trim().orEmpty() }
                    .orEmpty()
                val lastSetKg = if (isPulley) {
                    PulleyCalculator.convertPulleyWeight(rawLastKg, lastRatio, curRatio)
                } else {
                    rawLastKg
                }
                nextKg = prevSetKg.ifEmpty { lastSetKg }
            }

            var nextReps = curSet.reps
            if (nextReps.trim().isEmpty()) {
                val lastSetReps = norm.lastSets.getOrNull(setIdx)?.reps?.trim().orEmpty()
                val prevSetReps = if (setIdx > 0) norm.currentSets.getOrNull(setIdx - 1)?.reps?.trim().orEmpty() else ""
                nextReps = lastSetReps.ifEmpty { prevSetReps }.ifEmpty { exercise.repMin.toString() }
            }

            val updatedSets = norm.currentSets.toMutableList()
            updatedSets[setIdx] = curSet.copy(kg = nextKg, reps = nextReps, done = true)

            return ToggleSetResult(
                updatedRecord = norm.copy(currentSets = updatedSets),
                nowDone = true,
                shouldStartRestTimer = true,
                restSec = exercise.restSec,
                shouldEnsureSessionTimer = true
            )
        }

        val updatedSets = norm.currentSets.toMutableList()
        updatedSets[setIdx] = curSet.copy(done = false)
        return ToggleSetResult(
            updatedRecord = norm.copy(currentSets = updatedSets),
            nowDone = false,
            shouldStartRestTimer = false,
            restSec = exercise.restSec,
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
                val last = norm.lastSets.getOrNull(idx)
                val lastKgConverted = if (isPulley) {
                    PulleyCalculator.convertPulleyWeight(last?.kg, lastRatio, curRatio).trim()
                } else {
                    last?.kg?.trim().orEmpty()
                }
                val fallbackKg = lastKgConverted.ifEmpty { firstConvertedLastKg }
                val lastReps = last?.reps?.trim()?.toIntOrNull()

                when (advice) {
                    is ProgressionAdvice.UpWeight -> {
                        val targetKg = advice.nextKg?.let { PlateCalculator.formatPreciseWeight(it) } ?: fallbackKg
                        CurrentSetEntry(
                            kg = targetKg,
                            reps = advice.targetRepMin.toString(),
                            done = false
                        )
                    }
                    is ProgressionAdvice.UpReps -> {
                        val targetReps = if (lastReps != null && lastReps > 0) {
                            minOf(lastReps + advice.repDelta, advice.targetRepMax).toString()
                        } else {
                            exercise.repMin.toString()
                        }
                        CurrentSetEntry(
                            kg = fallbackKg,
                            reps = targetReps,
                            done = false
                        )
                    }
                    is ProgressionAdvice.Maintain -> {
                        val targetKg = advice.targetKg?.let { PlateCalculator.formatPreciseWeight(it) } ?: fallbackKg
                        val targetReps = advice.targetReps?.toString()
                            ?: lastReps?.takeIf { it > 0 }?.toString()
                            ?: exercise.repMin.toString()
                        CurrentSetEntry(
                            kg = targetKg,
                            reps = targetReps,
                            done = false
                        )
                    }
                    is ProgressionAdvice.Deload -> {
                        val targetKg = advice.targetKg?.let { PlateCalculator.formatPreciseWeight(it) } ?: fallbackKg
                        val targetReps = lastReps?.takeIf { it > 0 }?.toString() ?: exercise.repMin.toString()
                        CurrentSetEntry(
                            kg = targetKg,
                            reps = targetReps,
                            done = false
                        )
                    }
                }
            }
        }
        return norm.copy(currentSets = updatedSets) to converted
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
    ): SessionStats {
        val workout = PpluProgram.workouts.getOrNull(workoutIdx)
            ?: return SessionStats(doneSets = 0, totalSets = 0, pct = 0, elapsedMin = null)

        var doneSets = 0
        var totalSets = 0
        var hasAnyActivity = false

        workout.exercises.forEachIndexed { origIdx, ex ->
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val rec = normalizeRecord(
                snapshot.records[RecordKey(workoutIdx, origIdx, vIdx).toStorageKey()],
                ex.numSets
            )
            val activeNumSets = effectiveNumSets(ex, deload)
            totalSets += activeNumSets
            for (i in 0 until activeNumSets) {
                val s = rec.currentSets[i]
                if (s.done || s.kg.trim().isNotEmpty() || s.reps.trim().isNotEmpty()) {
                    hasAnyActivity = true
                }
                if (s.done) {
                    doneSets++
                }
            }
        }

        val pct = if (totalSets > 0) ((doneSets * 100.0) / totalSets).let { kotlin.math.round(it).toInt() }.coerceIn(0, 100) else 0
        val startTs = snapshot.sessionStartTimes[workoutIdx.toString()]
        val elapsedMin = if (hasAnyActivity && startTs != null && startTs > 0L) {
            val elapsedMs = nowMs - startTs
            if (elapsedMs in 0L..SESSION_STALE_MS) {
                max(1, floor(elapsedMs / 60000.0).toInt())
            } else {
                null
            }
        } else {
            null
        }

        return SessionStats(doneSets = doneSets, totalSets = totalSets, pct = pct, elapsedMin = elapsedMin)
    }

    fun computeArchivePreview(
        snapshot: BackupSnapshot,
        workoutIdx: Int,
        deload: DeloadConfig = DeloadConfig()
    ): ArchivePreview {
        val workout = PpluProgram.workouts.getOrNull(workoutIdx)
            ?: return ArchivePreview(0, 0, 0)

        var filledExercises = 0
        var doneSets = 0
        var totalSets = 0

        workout.exercises.forEachIndexed { origIdx, ex ->
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val rec = normalizeRecord(
                snapshot.records[RecordKey(workoutIdx, origIdx, vIdx).toStorageKey()],
                ex.numSets
            )
            val activeNumSets = effectiveNumSets(ex, deload)
            totalSets += activeNumSets
            var exHasFilled = false
            rec.currentSets.take(activeNumSets).forEach { s ->
                if (s.kg.trim().isNotEmpty() || s.reps.trim().isNotEmpty()) {
                    exHasFilled = true
                }
                if (s.done) doneSets++
            }
            if (exHasFilled) filledExercises++
        }

        return ArchivePreview(filledExercises = filledExercises, doneSets = doneSets, totalSets = totalSets)
    }

    fun archiveWorkoutSession(
        snapshot: BackupSnapshot,
        workoutIdx: Int,
        todayDateLabel: String,
        nowMs: Long,
        deload: DeloadConfig = DeloadConfig()
    ): ArchiveSessionResult {
        val workout = PpluProgram.workouts.getOrNull(workoutIdx)
            ?: return ArchiveSessionResult(snapshot, 0)

        val nextRecords = snapshot.records.toMutableMap()
        var archivedCount = 0
        var completedSets = 0
        var totalSets = 0
        var totalVolumeKg = 0.0
        var prCount = 0
        val prHighlights = mutableListOf<SessionPrHighlight>()
        val setsByVolumeGroup = linkedMapOf<Int, Int>()

        val startTs = snapshot.sessionStartTimes[workoutIdx.toString()]
        val durationMin = if (startTs != null && startTs > 0L) {
            val elapsedMs = nowMs - startTs
            if (elapsedMs in 0L..SESSION_STALE_MS) {
                max(1, floor(elapsedMs / 60000.0).toInt())
            } else {
                null
            }
        } else {
            null
        }

        workout.exercises.forEachIndexed { origIdx, ex ->
            val activeNumSets = effectiveNumSets(ex, deload)
            totalSets += activeNumSets
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val key = RecordKey(workoutIdx, origIdx, vIdx).toStorageKey()
            val rec = normalizeRecord(nextRecords[key], ex.numSets)
            val activeCurrent = rec.currentSets.take(activeNumSets)
            val hasFilledSet = activeCurrent.any {
                it.kg.trim().isNotEmpty() || it.reps.trim().isNotEmpty()
            }

            if (hasFilledSet) {
                val variant = ex.variants.getOrNull(vIdx)
                val isPulley = PulleyCalculator.isPulleyVariant(variant)
                val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.pulleyRatio) else null

                if (computePrAndHistoryPoints(variant, rec).first.currentBeatsPr) {
                    prCount++
                    val bestSet = activeCurrent
                        .mapNotNull { s ->
                            val kg = s.kg.replace(',', '.').trim().toDoubleOrNull() ?: return@mapNotNull null
                            val reps = s.reps.trim().toIntOrNull() ?: return@mapNotNull null
                            if (kg <= 0.0 || reps <= 0) return@mapNotNull null
                            val e1rm = kg * (1.0 + reps / 30.0)
                            Triple(kg, reps, e1rm)
                        }
                        .maxWithOrNull(compareBy<Triple<Double, Int, Double>> { it.third }.thenBy { it.first })
                    if (bestSet != null) {
                        val ratioSuffix = if (isPulley && curRatio == 2) " (2:1)" else ""
                        val bestSetLabel = "${PlateCalculator.formatPreciseWeight(bestSet.first)} kg × ${bestSet.second}$ratioSuffix"
                        prHighlights.add(
                            SessionPrHighlight(
                                exerciseName = variant?.name ?: ex.muscle,
                                bestSetLabel = bestSetLabel
                            )
                        )
                    }
                }

                var exFilledSets = 0
                activeCurrent.forEach { s ->
                    val hasData = s.kg.trim().isNotEmpty() || s.reps.trim().isNotEmpty() || s.done
                    if (hasData) {
                        exFilledSets++
                    }
                    val kgVal = s.kg.replace(',', '.').trim().toDoubleOrNull()
                    val repsVal = s.reps.trim().toIntOrNull()
                    if (kgVal != null && kgVal > 0.0 && repsVal != null && repsVal > 0) {
                        val effectiveKg = if (isPulley && curRatio == 2) kgVal / 2.0 else kgVal
                        totalVolumeKg += effectiveKg * repsVal
                    }
                }
                completedSets += exFilledSets
                PpluProgram.volumeGroupIndexFor(workoutIdx, origIdx)?.let { groupIdx ->
                    setsByVolumeGroup[groupIdx] = (setsByVolumeGroup[groupIdx] ?: 0) + exFilledSets
                }

                val archivedSets = (0 until activeNumSets).map { sIdx ->
                    val s = activeCurrent[sIdx]
                    ArchivedSetEntry(kg = s.kg.trim(), reps = s.reps.trim())
                }

                val historyItem = HistoryEntry(
                    date = todayDateLabel,
                    sets = archivedSets,
                    pulleyRatio = curRatio,
                    feeling = rec.currentFeeling,
                    isDeload = deload.enabled
                )

                val keepPreviousReference = deload.enabled && ProgressionEngine.hasAnyArchivedSetData(rec.lastSets)
                val paddedLastSets = if (keepPreviousReference) {
                    rec.lastSets
                } else {
                    val padded = archivedSets.toMutableList()
                    while (padded.size < ex.numSets) padded.add(ArchivedSetEntry())
                    padded
                }

                val clearedCurrent = List(ex.numSets) { CurrentSetEntry() }
                nextRecords[key] = rec.copy(
                    currentSets = clearedCurrent,
                    lastSets = paddedLastSets,
                    lastDate = if (keepPreviousReference) rec.lastDate else todayDateLabel,
                    lastPulleyRatio = if (keepPreviousReference) {
                        rec.lastPulleyRatio
                    } else if (isPulley) {
                        curRatio
                    } else {
                        rec.lastPulleyRatio
                    },
                    currentFeeling = null,
                    lastFeeling = if (keepPreviousReference) rec.lastFeeling else rec.currentFeeling,
                    history = listOf(historyItem) + rec.history
                )
                archivedCount++
            }
        }

        if (archivedCount == 0) {
            return ArchiveSessionResult(snapshot, 0, null)
        }

        val createdLog = WorkoutSessionLog(
            id = "${workoutIdx}_${nowMs}",
            workoutIdx = workoutIdx,
            completedAtMs = nowMs,
            dateLabel = todayDateLabel,
            durationMin = durationMin,
            completedSets = completedSets,
            totalSets = totalSets,
            exercisesCount = archivedCount,
            totalVolumeKg = round(totalVolumeKg * 10.0) / 10.0,
            prCount = prCount,
            setsByVolumeGroup = setsByVolumeGroup,
            isDeload = deload.enabled,
            prHighlights = prHighlights
        )

        val nextStartTimes = snapshot.sessionStartTimes.toMutableMap()
        nextStartTimes.remove(workoutIdx.toString())

        val nextLogs = (listOf(createdLog) + snapshot.sessionLogs)
            .distinctBy { it.id.ifBlank { "${it.workoutIdx}_${it.completedAtMs}" } }
            .sortedByDescending { it.completedAtMs }

        return ArchiveSessionResult(
            updatedSnapshot = snapshot.copy(
                updatedAt = nowMs,
                sessionStartTimes = nextStartTimes,
                records = nextRecords,
                sessionLogs = nextLogs
            ),
            archivedExercisesCount = archivedCount,
            createdLog = createdLog
        )
    }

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

        fun normalizedSetMetrics(kgStr: String, repsStr: String, sourceRatio: Int): Pair<Double, Double>? {
            val kgNormStr = if (isPulley) {
                PulleyCalculator.convertPulleyWeight(kgStr, sourceRatio, curRatio)
            } else {
                kgStr
            }
            val kg = kgNormStr.replace(',', '.').trim().toDoubleOrNull() ?: return null
            val reps = repsStr.trim().toIntOrNull() ?: 0
            if (kg <= 0.0 || reps <= 0) return null
            val e1rm = kg * (1.0 + reps / 30.0)
            return kg to e1rm
        }

        var histBestKg = 0.0
        var histBestE1Rm = 0.0
        val pointsChrono = mutableListOf<HistoryPoint>()

        // L'historique stocké est du plus récent (0) au plus ancien ; on inverse pour tracer gauche -> droite
        record.history.asReversed().forEach { entry ->
            val entryRatio = if (isPulley) PulleyCalculator.normalizeRatio(entry.pulleyRatio) else 1
            var maxKg = 0.0
            var bestE1Rm = 0.0
            entry.sets.forEach { s ->
                val metrics = normalizedSetMetrics(s.kg, s.reps, entryRatio)
                if (metrics != null) {
                    if (metrics.first > maxKg) maxKg = metrics.first
                    if (metrics.second > bestE1Rm) bestE1Rm = metrics.second
                }
            }
            if (maxKg > 0.0) {
                if (maxKg > histBestKg) histBestKg = maxKg
                if (bestE1Rm > histBestE1Rm) histBestE1Rm = bestE1Rm
                pointsChrono.add(
                    HistoryPoint(
                        dateLabel = entry.date,
                        maxKgNormalized = maxKg,
                        bestEstimated1Rm = bestE1Rm
                    )
                )
            }
        }

        // Si l'historique est vide mais lastSets a des données
        if (histBestKg == 0.0 && record.lastSets.isNotEmpty()) {
            val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(record.lastPulleyRatio) else 1
            record.lastSets.forEach { s ->
                val metrics = normalizedSetMetrics(s.kg, s.reps, lastRatio)
                if (metrics != null) {
                    if (metrics.first > histBestKg) histBestKg = metrics.first
                    if (metrics.second > histBestE1Rm) histBestE1Rm = metrics.second
                }
            }
        }

        var currentBeatsPr = false
        if (histBestKg > 0.0) {
            record.currentSets.forEach { s ->
                val metrics = normalizedSetMetrics(s.kg, s.reps, curRatio)
                if (metrics != null && (metrics.first > histBestKg || metrics.second > histBestE1Rm + 0.25)) {
                    currentBeatsPr = true
                }
            }
        }

        return PrSummary(
            bestWeightKg = histBestKg,
            bestEstimated1Rm = histBestE1Rm,
            currentBeatsPr = currentBeatsPr
        ) to pointsChrono
    }
}
