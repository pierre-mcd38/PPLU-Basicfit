package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ArchivePreview
import com.basicfit.pplu.domain.model.ArchivedSessionDetail
import com.basicfit.pplu.domain.model.ArchivedSessionExerciseDetail
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.SessionMuscleBreakdown
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import com.basicfit.pplu.domain.program.PpluProgram
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

/**
 * Moteur interne d'archivage de séance, calcul des statistiques en cours
 * et reconstruction du détail d'une séance archivée.
 */
internal object SessionArchiveEngine {

    private data class ArchivedExerciseOutcome(
        val updatedRecord: ExerciseRecord,
        val filledSets: Int,
        val volumeKg: Double,
        val prHighlight: SessionPrHighlight?,
        val beatPr: Boolean
    )

    fun computeSessionStats(
        snapshot: BackupSnapshot,
        workoutIdx: Int,
        nowMs: Long,
        deload: DeloadConfig = DeloadConfig()
    ): SessionStats {
        val workout = PpluProgram.workoutAt(workoutIdx)
            ?: return SessionStats(doneSets = 0, totalSets = 0, pct = 0, elapsedMin = null)

        var doneSets = 0
        var totalSets = 0
        var hasAnyActivity = false

        workout.exercises.forEachIndexed { origIdx, ex ->
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val rec = SetValidationEngine.normalizeRecord(
                snapshot.recordFor(workoutIdx, origIdx, vIdx),
                ex.numSets
            )
            val activeNumSets = SetValidationEngine.effectiveNumSets(ex, deload)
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

        val pct = if (totalSets > 0) {
            round((doneSets * 100.0) / totalSets).toInt().coerceIn(0, 100)
        } else {
            0
        }
        val elapsedMin = if (hasAnyActivity) {
            computeSessionDurationMin(snapshot.sessionStartTimes[workoutIdx.toString()], nowMs)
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
        val workout = PpluProgram.workoutAt(workoutIdx)
            ?: return ArchivePreview(0, 0, 0)

        var filledExercises = 0
        var doneSets = 0
        var totalSets = 0

        workout.exercises.forEachIndexed { origIdx, ex ->
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val rec = SetValidationEngine.normalizeRecord(
                snapshot.recordFor(workoutIdx, origIdx, vIdx),
                ex.numSets
            )
            val activeNumSets = SetValidationEngine.effectiveNumSets(ex, deload)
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
        val workout = PpluProgram.workoutAt(workoutIdx)
            ?: return ArchiveSessionResult(snapshot, 0)

        val base = if (snapshot.records.isNotEmpty()) BackupMigrator.normalize(snapshot) else snapshot
        val acc = collectArchivedExercises(workout, base, workoutIdx, todayDateLabel, deload)
        if (acc.archivedKeys.isEmpty()) {
            return ArchiveSessionResult(base, 0, null)
        }

        val createdLog = buildSessionLog(workoutIdx, nowMs, todayDateLabel, base.sessionStartTimes[workoutIdx.toString()], deload, acc)
        val nextStartTimes = base.sessionStartTimes.toMutableMap().apply { remove(workoutIdx.toString()) }
        val nextLogs = (listOf(createdLog) + base.sessionLogs)
            .distinctBy { it.id.ifBlank { "${it.workoutIdx}_${it.completedAtMs}" } }
            .sortedByDescending { it.completedAtMs }

        return ArchiveSessionResult(
            updatedSnapshot = base.copy(
                updatedAt = nowMs,
                sessionStartTimes = nextStartTimes,
                exercisePerformances = acc.nextPerformances,
                sessionDrafts = acc.nextDrafts,
                records = emptyMap(),
                sessionLogs = nextLogs
            ),
            archivedExercisesCount = acc.archivedKeys.size,
            createdLog = createdLog,
            archivedRecordKeys = acc.archivedKeys,
            archivedExerciseIds = acc.archivedExerciseIds
        )
    }

    private data class ArchiveAccumulator(
        val nextPerformances: Map<String, ExercisePerformance>,
        val nextDrafts: Map<String, WorkoutSlotDraft>,
        val archivedKeys: List<RecordKey>,
        val archivedExerciseIds: List<String>,
        val completedSets: Int,
        val totalSets: Int,
        val totalVolumeKg: Double,
        val prCount: Int,
        val setsByVolumeGroup: Map<Int, Int>,
        val prHighlights: List<SessionPrHighlight>
    )

    private fun collectArchivedExercises(
        workout: WorkoutPlan,
        base: BackupSnapshot,
        workoutIdx: Int,
        todayDateLabel: String,
        deload: DeloadConfig
    ): ArchiveAccumulator {
        val nextPerformances = base.exercisePerformances.toMutableMap()
        val nextDrafts = base.sessionDrafts.toMutableMap()
        val archivedKeys = mutableListOf<RecordKey>()
        val archivedExerciseIds = mutableListOf<String>()
        val prHighlights = mutableListOf<SessionPrHighlight>()
        val setsByVolumeGroup = linkedMapOf<Int, Int>()
        var totalSets = 0
        var completedSets = 0
        var totalVolumeKg = 0.0
        var prCount = 0

        workout.exercises.forEachIndexed { origIdx, ex ->
            val activeNumSets = SetValidationEngine.effectiveNumSets(ex, deload)
            totalSets += activeNumSets
            val vIdx = base.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val recordKey = RecordKey(workoutIdx, origIdx, vIdx)
            val slotKey = recordKey.toStorageKey()
            val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(recordKey)
            val rec = SetValidationEngine.normalizeRecord(
                ExerciseRecord.compose(nextPerformances[exerciseId], nextDrafts[slotKey]),
                ex.numSets
            )
            val outcome = archiveExerciseRecord(ex, workoutIdx, vIdx, rec, activeNumSets, todayDateLabel, deload)
                ?: return@forEachIndexed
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

        return ArchiveAccumulator(
            nextPerformances = nextPerformances,
            nextDrafts = nextDrafts,
            archivedKeys = archivedKeys,
            archivedExerciseIds = archivedExerciseIds,
            completedSets = completedSets,
            totalSets = totalSets,
            totalVolumeKg = totalVolumeKg,
            prCount = prCount,
            setsByVolumeGroup = setsByVolumeGroup,
            prHighlights = prHighlights
        )
    }

    private fun buildSessionLog(
        workoutIdx: Int,
        nowMs: Long,
        todayDateLabel: String,
        startedAtMs: Long?,
        deload: DeloadConfig,
        acc: ArchiveAccumulator
    ): WorkoutSessionLog = WorkoutSessionLog(
        id = "${workoutIdx}_${nowMs}",
        workoutIdx = workoutIdx,
        completedAtMs = nowMs,
        dateLabel = todayDateLabel,
        durationMin = computeSessionDurationMin(startedAtMs, nowMs),
        completedSets = acc.completedSets,
        totalSets = acc.totalSets,
        exercisesCount = acc.archivedKeys.size,
        totalVolumeKg = round(acc.totalVolumeKg * 10.0) / 10.0,
        prCount = acc.prCount,
        setsByVolumeGroup = acc.setsByVolumeGroup,
        isDeload = deload.enabled,
        prHighlights = acc.prHighlights
    )

    fun buildSessionDetail(
        snapshot: BackupSnapshot,
        log: WorkoutSessionLog
    ): ArchivedSessionDetail {
        val workout = PpluProgram.workoutAt(log.workoutIdx)
        val shortTab = workout?.shortTab ?: "SÉANCE"
        val title = workout?.title ?: "Séance archivée"
        return ArchivedSessionDetail(
            log = log,
            workoutShortTab = shortTab,
            workoutTitle = title,
            muscleBreakdown = buildMuscleBreakdown(log),
            exercises = buildSessionExercises(snapshot, log, workout),
            prHighlights = log.prHighlights
        )
    }

    private fun computeSessionDurationMin(startTs: Long?, nowMs: Long): Int? {
        if (startTs == null || startTs <= 0L) return null
        val elapsedMs = nowMs - startTs
        return if (elapsedMs in 0L..SetValidationEngine.SESSION_STALE_MS) {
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
        val prSummary = PersonalRecordsEngine.computePrAndHistoryPoints(variant, rec).first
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
            val kgVal = MetricFormatters.parseDecimalInput(s.kg)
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
                val kg = MetricFormatters.parseDecimalInput(s.kg) ?: return@mapNotNull null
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

    private fun buildMuscleBreakdown(log: WorkoutSessionLog): List<SessionMuscleBreakdown> {
        val volumeMetrics = PpluProgram.volumeDataFor(PpluProgram.programForWorkoutIdx(log.workoutIdx))
        return log.setsByVolumeGroup.entries
            .sortedBy { it.key }
            .mapNotNull { (groupIdx, count) ->
                val metric = volumeMetrics.getOrNull(groupIdx)
                if (count > 0 && metric != null) {
                    SessionMuscleBreakdown(
                        groupIndex = groupIdx,
                        muscle = metric.muscle,
                        setsCount = count,
                        weeklyTargetSets = metric.sets
                    )
                } else {
                    null
                }
            }
    }

    private fun buildSessionExercises(
        snapshot: BackupSnapshot,
        log: WorkoutSessionLog,
        workout: WorkoutPlan?
    ): List<ArchivedSessionExerciseDetail> {
        if (workout == null || log.dateLabel.isBlank()) return emptyList()
        val targetDate = log.dateLabel.trim()
        val storedOrder = snapshot.exerciseOrder[log.workoutIdx.toString()]
        val order = if (PpluProgram.isValidWorkoutOrder(log.workoutIdx, storedOrder)) {
            storedOrder.orEmpty()
        } else {
            PpluProgram.defaultOrder(log.workoutIdx)
        }

        val details = mutableListOf<ArchivedSessionExerciseDetail>()
        order.forEach { origIdx ->
            val ex = workout.exercises.getOrNull(origIdx) ?: return@forEach
            ex.variants.forEachIndexed { vIdx, variant ->
                val detail = matchArchivedExerciseDetail(snapshot, log, targetDate, origIdx, vIdx, ex, variant)
                if (detail != null) {
                    details.add(detail)
                }
            }
        }
        return details
    }

    private fun matchArchivedExerciseDetail(
        snapshot: BackupSnapshot,
        log: WorkoutSessionLog,
        targetDate: String,
        origIdx: Int,
        vIdx: Int,
        ex: ExerciseDefinition,
        variant: ExerciseVariant
    ): ArchivedSessionExerciseDetail? {
        val rec = snapshot.recordFor(log.workoutIdx, origIdx, vIdx)
        val sameDateEntries = rec.history.filter { it.date.trim() == targetDate }
        val exactEntries = sameDateEntries.filter { it.workoutIdx == log.workoutIdx }
        val matchingEntries = when {
            exactEntries.isNotEmpty() -> exactEntries
            PpluProgram.programForWorkoutIdx(log.workoutIdx) == TrainingProgram.PPL_U ->
                sameDateEntries.filter { it.workoutIdx == null }
            else -> emptyList()
        }
        val entry = matchingEntries.firstOrNull { it.isDeload == log.isDeload }
            ?: matchingEntries.firstOrNull()
            ?: return null
        val hasSets = entry.sets.any { it.kg.isNotBlank() || it.reps.isNotBlank() }
        if (!hasSets) return null

        val prLabel = log.prHighlights
            .firstOrNull { it.exerciseName == variant.name || it.exerciseName == ex.muscle }
            ?.bestSetLabel

        return ArchivedSessionExerciseDetail(
            exerciseOrigIdx = origIdx,
            variantIdx = vIdx,
            muscle = ex.muscle,
            variantName = variant.name,
            sets = entry.sets,
            pulleyRatio = entry.pulleyRatio,
            feeling = entry.feeling,
            isDeload = entry.isDeload,
            prLabel = prLabel,
            note = rec.note.trim()
        )
    }
}
