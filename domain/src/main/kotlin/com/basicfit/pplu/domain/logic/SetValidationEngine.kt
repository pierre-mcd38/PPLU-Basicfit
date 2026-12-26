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
    ): SessionStats {
        val workout = PpluProgram.workouts.getOrNull(workoutIdx)
            ?: return SessionStats(doneSets = 0, totalSets = 0, pct = 0, elapsedMin = null)

        var doneSets = 0
        var totalSets = 0
        var hasAnyActivity = false

        workout.exercises.forEachIndexed { origIdx, ex ->
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val rec = normalizeRecord(
                snapshot.recordFor(workoutIdx, origIdx, vIdx),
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
                snapshot.recordFor(workoutIdx, origIdx, vIdx),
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

    private data class ArchivedExerciseOutcome(
        val updatedRecord: ExerciseRecord,
        val filledSets: Int,
        val volumeKg: Double,
        val prHighlight: SessionPrHighlight?,
        val beatPr: Boolean
    )

    fun archiveWorkoutSession(
        snapshot: BackupSnapshot,
        workoutIdx: Int,
        todayDateLabel: String,
        nowMs: Long,
        deload: DeloadConfig = DeloadConfig()
    ): ArchiveSessionResult {
        val workout = PpluProgram.workouts.getOrNull(workoutIdx)
            ?: return ArchiveSessionResult(snapshot, 0)

        val base = if (snapshot.records.isNotEmpty()) BackupMigrator.normalize(snapshot) else snapshot
        val nextPerformances = base.exercisePerformances.toMutableMap()
        val nextDrafts = base.sessionDrafts.toMutableMap()
        val archivedKeys = mutableListOf<RecordKey>()
        val archivedExerciseIds = mutableListOf<String>()
        var totalSets = 0
        var completedSets = 0
        var totalVolumeKg = 0.0
        var prCount = 0
        val prHighlights = mutableListOf<SessionPrHighlight>()
        val setsByVolumeGroup = linkedMapOf<Int, Int>()

        workout.exercises.forEachIndexed { origIdx, ex ->
            val activeNumSets = effectiveNumSets(ex, deload)
            totalSets += activeNumSets
            val vIdx = base.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val recordKey = RecordKey(workoutIdx, origIdx, vIdx)
            val slotKey = recordKey.toStorageKey()
            val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(recordKey)
            val rec = normalizeRecord(
                ExerciseRecord.compose(nextPerformances[exerciseId], nextDrafts[slotKey]),
                ex.numSets
            )
            val outcome = archiveExerciseRecord(ex, workoutIdx, vIdx, rec, activeNumSets, todayDateLabel, deload)
            if (outcome != null) {
                nextPerformances[exerciseId] = outcome.updatedRecord.toPerformance()
                nextDrafts.remove(slotKey)
                archivedKeys.add(recordKey)
                archivedExerciseIds.add(exerciseId)
                completedSets += outcome.filledSets
                totalVolumeKg += outcome.volumeKg
                if (outcome.beatPr) prCount++
                outcome.prHighlight?.let(prHighlights::add)
                PpluProgram.volumeGroupIndexFor(workoutIdx, origIdx)?.let { groupIdx ->
                    setsByVolumeGroup[groupIdx] = (setsByVolumeGroup[groupIdx] ?: 0) + outcome.filledSets
                }
            }
        }

        if (archivedKeys.isEmpty()) {
            return ArchiveSessionResult(base, 0, null)
        }

        val durationMin = computeSessionDurationMin(base.sessionStartTimes[workoutIdx.toString()], nowMs)
        val createdLog = WorkoutSessionLog(
            id = "${workoutIdx}_${nowMs}",
            workoutIdx = workoutIdx,
            completedAtMs = nowMs,
            dateLabel = todayDateLabel,
            durationMin = durationMin,
            completedSets = completedSets,
            totalSets = totalSets,
            exercisesCount = archivedKeys.size,
            totalVolumeKg = round(totalVolumeKg * 10.0) / 10.0,
            prCount = prCount,
            setsByVolumeGroup = setsByVolumeGroup,
            isDeload = deload.enabled,
            prHighlights = prHighlights
        )

        val nextStartTimes = base.sessionStartTimes.toMutableMap().apply { remove(workoutIdx.toString()) }
        val nextLogs = (listOf(createdLog) + base.sessionLogs)
            .distinctBy { it.id.ifBlank { "${it.workoutIdx}_${it.completedAtMs}" } }
            .sortedByDescending { it.completedAtMs }

        return ArchiveSessionResult(
            updatedSnapshot = base.copy(
                updatedAt = nowMs,
                sessionStartTimes = nextStartTimes,
                exercisePerformances = nextPerformances,
                sessionDrafts = nextDrafts,
                records = emptyMap(),
                sessionLogs = nextLogs
            ),
            archivedExercisesCount = archivedKeys.size,
            createdLog = createdLog,
            archivedRecordKeys = archivedKeys,
            archivedExerciseIds = archivedExerciseIds
        )
    }

    private fun computeSessionDurationMin(startTs: Long?, nowMs: Long): Int? {
        if (startTs == null || startTs <= 0L) return null
        val elapsedMs = nowMs - startTs
        return if (elapsedMs in 0L..SESSION_STALE_MS) {
            max(1, floor(elapsedMs / 60000.0).toInt())
        } else {
            null
        }
    }

    private fun archiveExerciseRecord(
        ex: ExerciseDefinition,
        workoutIdx: Int,
        vIdx: Int,
        rec: ExerciseRecord,
        activeNumSets: Int,
        todayDateLabel: String,
        deload: DeloadConfig
    ): ArchivedExerciseOutcome? {
        val activeCurrent = rec.currentSets.take(activeNumSets)
        if (!activeCurrent.any { it.kg.trim().isNotEmpty() || it.reps.trim().isNotEmpty() }) {
            return null
        }

        val variant = ex.variants.getOrNull(vIdx)
        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.pulleyRatio) else null
        val prSummary = computePrAndHistoryPoints(variant, rec).first
        val beatPr = prSummary.currentBeatsPr
        val prHighlight = if (beatPr) {
            computeBestPrHighlight(ex, variant, activeCurrent, isPulley, curRatio, prSummary.isBodyweightMode)
        } else {
            null
        }
        val (filledSets, volumeKg) = accumulateSetsVolumeAndCount(activeCurrent, isPulley, curRatio)

        val archivedSets = activeCurrent.map { ArchivedSetEntry(kg = it.kg.trim(), reps = it.reps.trim()) }
        val historyItem = HistoryEntry(
            date = todayDateLabel,
            sets = archivedSets,
            pulleyRatio = curRatio,
            feeling = rec.currentFeeling,
            isDeload = deload.enabled,
            workoutIdx = workoutIdx
        )
        val keepPrev = deload.enabled && ProgressionEngine.hasAnyArchivedSetData(rec.lastSets)
        val paddedLastSets = if (keepPrev) {
            rec.lastSets
        } else {
            archivedSets.toMutableList().apply { while (size < ex.numSets) add(ArchivedSetEntry()) }
        }
        val updatedRec = rec.copy(
            currentSets = List(ex.numSets) { CurrentSetEntry() },
            lastSets = paddedLastSets,
            lastDate = if (keepPrev) rec.lastDate else todayDateLabel,
            lastPulleyRatio = if (!keepPrev && isPulley) curRatio else rec.lastPulleyRatio,
            currentFeeling = null,
            lastFeeling = if (keepPrev) rec.lastFeeling else rec.currentFeeling,
            history = listOf(historyItem) + rec.history
        )
        return ArchivedExerciseOutcome(updatedRec, filledSets, volumeKg, prHighlight, beatPr)
    }

    private fun accumulateSetsVolumeAndCount(
        activeCurrent: List<CurrentSetEntry>,
        isPulley: Boolean,
        curRatio: Int?
    ): Pair<Int, Double> {
        var filledSets = 0
        var volumeKg = 0.0
        activeCurrent.forEach { s ->
            if (s.kg.trim().isNotEmpty() || s.reps.trim().isNotEmpty() || s.done) filledSets++
            val kgVal = s.kg.replace(',', '.').trim().toDoubleOrNull()
            val repsVal = s.reps.trim().toIntOrNull()
            if (kgVal != null && kgVal > 0.0 && repsVal != null && repsVal > 0) {
                val effectiveKg = if (isPulley && curRatio == 2) kgVal / 2.0 else kgVal
                volumeKg += effectiveKg * repsVal
            }
        }
        return filledSets to volumeKg
    }

    private fun computeBestPrHighlight(
        ex: ExerciseDefinition,
        variant: ExerciseVariant?,
        activeCurrent: List<CurrentSetEntry>,
        isPulley: Boolean,
        curRatio: Int?,
        isBodyweightPr: Boolean = false
    ): SessionPrHighlight? {
        val bestSet = activeCurrent
            .mapNotNull { s ->
                val kg = s.kg.replace(',', '.').trim().toDoubleOrNull() ?: return@mapNotNull null
                val reps = s.reps.trim().toIntOrNull() ?: return@mapNotNull null
                if (kg <= 0.0 || reps <= 0) return@mapNotNull null
                Triple(kg, reps, kg * (1.0 + reps / 30.0))
            }
            .maxWithOrNull(compareBy<Triple<Double, Int, Double>> { it.third }.thenBy { it.first })

        if (bestSet != null) {
            val ratioSuffix = if (isPulley && curRatio == 2) " (2:1)" else ""
            val bestSetLabel = "${PlateCalculator.formatPreciseWeight(bestSet.first)} kg × ${bestSet.second}$ratioSuffix"
            return SessionPrHighlight(exerciseName = variant?.name ?: ex.muscle, bestSetLabel = bestSetLabel)
        }

        if (isBodyweightPr) {
            val bestReps = activeCurrent.mapNotNull { it.reps.trim().toIntOrNull()?.takeIf { r -> r > 0 } }.maxOrNull()
                ?: return null
            return SessionPrHighlight(exerciseName = variant?.name ?: ex.muscle, bestSetLabel = "PDC × $bestReps reps")
        }

        return null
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
        val kg = kgNormStr.replace(',', '.').trim().toDoubleOrNull() ?: return null
        val reps = repsStr.trim().toIntOrNull() ?: 0
        if (kg <= 0.0 || reps <= 0) return null
        return kg to (kg * (1.0 + reps / 30.0))
    }
}
