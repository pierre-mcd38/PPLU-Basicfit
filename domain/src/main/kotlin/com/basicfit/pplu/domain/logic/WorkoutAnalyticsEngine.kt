package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.ArchivedSessionDetail
import com.basicfit.pplu.domain.model.ArchivedSessionExerciseDetail
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CalendarDayStatus
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.PersonalRecordsSummary
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.SessionMuscleBreakdown
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VariantPersonalRecord
import com.basicfit.pplu.domain.model.WeeklyMuscleVolume
import com.basicfit.pplu.domain.model.WeeklyTrendBucket
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.model.WorkoutPersonalRecordsGroup
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Moteur analytique pur (Zéro dépendance Android) :
 * - Suggestion de la séance à ouvrir au lancement
 * - Statistiques d'activité, streak hebdomadaire, calendrier 28 jours et volume réel sur 7 jours
 */
object WorkoutAnalyticsEngine {

    const val DELOAD_CYCLE_SESSIONS_THRESHOLD = 4
    const val DELOAD_CYCLE_DAYS_THRESHOLD = 7
    const val WEEKLY_TREND_WEEKS = 8
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun evaluateDeloadCompletion(
        snapshot: BackupSnapshot,
        deload: DeloadConfig,
        nowMs: Long,
        cycleSessionsThreshold: Int = DELOAD_CYCLE_SESSIONS_THRESHOLD
    ): DeloadCompletionStatus {
        val threshold = cycleSessionsThreshold.coerceAtLeast(1)
        val activatedAtMs = deload.activatedAtMs
        if (!deload.enabled || activatedAtMs == null || activatedAtMs <= 0L) {
            return DeloadCompletionStatus(cycleSessionsThreshold = threshold)
        }
        val deloadSessionsCount = snapshot.sessionLogs.count {
            it.workoutIdx in PpluProgram.allWorkouts.indices &&
                it.isDeload &&
                it.completedAtMs >= activatedAtMs
        }
        val elapsedDays = ((nowMs - activatedAtMs).coerceAtLeast(0L) / DAY_MS).toInt()
        val shouldSuggestExit = deloadSessionsCount >= threshold ||
            elapsedDays >= DELOAD_CYCLE_DAYS_THRESHOLD
        return DeloadCompletionStatus(
            shouldSuggestExit = shouldSuggestExit,
            deloadSessionsCount = deloadSessionsCount,
            elapsedDays = elapsedDays,
            cycleSessionsThreshold = threshold
        )
    }

    /**
     * Suggère l'index d'onglet local (0..N-1 pour les séances du programme actif, N pour Système).
     */
    fun suggestInitialWorkoutIdx(
        snapshot: BackupSnapshot,
        lastSavedTab: Int,
        nowMs: Long,
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): Int {
        val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
        val activeSession = snapshot.sessionStartTimes
            .mapNotNull { (k, startedAtMs) ->
                val wIdx = k.toIntOrNull() ?: return@mapNotNull null
                if (wIdx !in programIndices) return@mapNotNull null
                val elapsed = nowMs - startedAtMs
                if (startedAtMs > 0L && elapsed in 0L..SetValidationEngine.SESSION_STALE_MS) {
                    wIdx to startedAtMs
                } else {
                    null
                }
            }
            .maxByOrNull { it.second }

        if (activeSession != null) {
            return programIndices.indexOf(activeSession.first)
        }

        val latestLog = snapshot.sessionLogs
            .filter { it.workoutIdx in programIndices && it.completedAtMs > 0L }
            .maxByOrNull { it.completedAtMs }

        if (latestLog != null) {
            val nextGlobalIdx = PpluProgram.nextWorkoutIdxInProgram(activeProgram, latestLog.workoutIdx)
            return programIndices.indexOf(nextGlobalIdx)
        }

        if (snapshot.sessionLogs.any { it.workoutIdx in PpluProgram.allWorkouts.indices && it.completedAtMs > 0L }) {
            return 0
        }

        return lastSavedTab.coerceIn(0, programIndices.size)
    }

    fun computeDashboard(
        snapshot: BackupSnapshot,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): AnalyticsDashboard {
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val currentWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sevenDaysStart = today.minusDays(6)

        val logsSorted = snapshot.sessionLogs
            .filter { it.workoutIdx in PpluProgram.allWorkouts.indices && it.completedAtMs > 0L }
            .sortedByDescending { it.completedAtMs }

        val logsWithDate = logsSorted.map { log ->
            val date = Instant.ofEpochMilli(log.completedAtMs).atZone(zoneId).toLocalDate()
            log to date
        }

        val sessionsThisWeek = logsWithDate.count { (_, date) ->
            !date.isBefore(currentWeekMonday) && !date.isAfter(today)
        }

        val weeksWithSessions = logsWithDate
            .map { (_, date) -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .toHashSet()

        val streakWeeks = computeStreakWeeks(currentWeekMonday, weeksWithSessions)

        val durations = logsSorted.mapNotNull { it.durationMin }.filter { it > 0 }
        val averageDurationMin = if (durations.isNotEmpty()) {
            durations.average().roundToInt()
        } else {
            null
        }

        val recent7DaysLogs = logsWithDate.filter { (_, date) ->
            !date.isBefore(sevenDaysStart) && !date.isAfter(today)
        }

        val volume7DaysKg = recent7DaysLogs.sumOf { (log, _) -> log.totalVolumeKg }

        val volumeMetrics = PpluProgram.volumeDataFor(activeProgram)
        val actualSetsByGroup = IntArray(volumeMetrics.size)
        recent7DaysLogs.forEach { (log, _) ->
            log.setsByVolumeGroup.forEach { (groupIdx, count) ->
                if (groupIdx in actualSetsByGroup.indices && count > 0) {
                    actualSetsByGroup[groupIdx] += count
                }
            }
        }

        val weeklyVolume = volumeMetrics.mapIndexed { idx, metric ->
            WeeklyMuscleVolume(
                groupIndex = idx,
                muscle = metric.muscle,
                actualSets = actualSetsByGroup[idx],
                targetSets = metric.sets,
                targetLabel = metric.target
            )
        }

        val logsByEpochDay = logsWithDate
            .groupBy(keySelector = { it.second.toEpochDay() }, valueTransform = { it.first })

        val workoutsByDate = logsWithDate
            .groupBy(keySelector = { it.second }, valueTransform = { it.first.workoutIdx })

        val endSunday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val startMonday = endSunday.minusDays(27)
        val calendarDays = (0L until 28L).map { offset ->
            val date = startMonday.plusDays(offset)
            CalendarDayStatus(
                epochDay = date.toEpochDay(),
                dayOfMonth = date.dayOfMonth,
                dayOfWeekIso = date.dayOfWeek.value,
                isToday = date == today,
                isFuture = date.isAfter(today),
                workoutIndices = workoutsByDate[date].orEmpty().distinct()
            )
        }

        return AnalyticsDashboard(
            sessionsThisWeek = sessionsThisWeek,
            streakWeeks = streakWeeks,
            averageDurationMin = averageDurationMin,
            volume7DaysKg = volume7DaysKg,
            calendarDays = calendarDays,
            weeklyVolume = weeklyVolume,
            recentLogs = logsSorted,
            logsByEpochDay = logsByEpochDay,
            weeklyTrend = computeWeeklyTrend(currentWeekMonday, logsWithDate)
        )
    }

    private fun computeWeeklyTrend(
        currentWeekMonday: LocalDate,
        logsWithDate: List<Pair<WorkoutSessionLog, LocalDate>>
    ): List<WeeklyTrendBucket> {
        val groupedByWeek = logsWithDate.groupBy { (_, date) ->
            date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        return (WEEKLY_TREND_WEEKS - 1 downTo 0).map { weeksAgo ->
            val weekMonday = currentWeekMonday.minusWeeks(weeksAgo.toLong())
            val weekLogs = groupedByWeek[weekMonday].orEmpty()
            WeeklyTrendBucket(
                weekStartEpochDay = weekMonday.toEpochDay(),
                weekLabel = String.format(Locale.FRANCE, "%02d/%02d", weekMonday.dayOfMonth, weekMonday.monthValue),
                sessionsCount = weekLogs.size,
                totalVolumeKg = weekLogs.sumOf { (log, _) -> log.totalVolumeKg },
                isCurrentWeek = weeksAgo == 0
            )
        }
    }

    fun buildSessionDetail(
        snapshot: BackupSnapshot,
        log: WorkoutSessionLog
    ): ArchivedSessionDetail {
        val workout = PpluProgram.workoutAt(log.workoutIdx)
        val shortTab = workout?.shortTab ?: "SÉANCE"
        val title = workout?.title ?: "Séance archivée"
        val muscleBreakdown = buildMuscleBreakdown(log)
        val exercises = buildSessionExercises(snapshot, log, workout)
        return ArchivedSessionDetail(
            log = log,
            workoutShortTab = shortTab,
            workoutTitle = title,
            muscleBreakdown = muscleBreakdown,
            exercises = exercises,
            prHighlights = log.prHighlights
        )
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
        val (prSummary, points) = SetValidationEngine.computePrAndHistoryPoints(variant, rec)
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

    fun computeWidgetSummary(
        snapshot: BackupSnapshot,
        nowMs: Long,
        deload: DeloadConfig = DeloadConfig(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): WidgetDashboardSummary {
        val dashboard = computeDashboard(snapshot, nowMs, zoneId, activeProgram)
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val currentWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val programIndices = PpluProgram.workoutIndicesFor(activeProgram)

        val activeWorkoutIdx = findActiveProgramWorkoutIdx(snapshot.sessionStartTimes, programIndices, nowMs)
        val isSessionInProgress = activeWorkoutIdx != null
        val nextWorkoutIdx = activeWorkoutIdx
            ?: dashboard.recentLogs.firstOrNull { it.workoutIdx in programIndices }
                ?.let { PpluProgram.nextWorkoutIdxInProgram(activeProgram, it.workoutIdx) }
            ?: programIndices.first()
        val inProgressStats = if (isSessionInProgress) {
            SetValidationEngine.computeSessionStats(snapshot, nextWorkoutIdx, nowMs, deload)
        } else {
            null
        }
        val workout = PpluProgram.workoutAt(nextWorkoutIdx) ?: PpluProgram.allWorkouts.first()

        val logsThisWeek = dashboard.recentLogs.mapNotNull { log ->
            val date = Instant.ofEpochMilli(log.completedAtMs).atZone(zoneId).toLocalDate()
            if (!date.isBefore(currentWeekMonday) && !date.isAfter(today)) log to date else null
        }

        val streakStatus = when {
            dashboard.streakWeeks > 0 && dashboard.sessionsThisWeek > 0 -> StreakStatus.SECURED_THIS_WEEK
            dashboard.streakWeeks > 0 && dashboard.sessionsThisWeek == 0 -> StreakStatus.AT_RISK
            else -> StreakStatus.INACTIVE
        }

        return WidgetDashboardSummary(
            nextWorkoutIdx = nextWorkoutIdx,
            nextWorkoutShortTab = workout.shortTab,
            nextWorkoutTitle = workout.title,
            nextWorkoutSubTab = workout.subTab,
            isSessionInProgress = isSessionInProgress,
            inProgressDoneSets = inProgressStats?.doneSets ?: 0,
            inProgressTotalSets = inProgressStats?.totalSets ?: 0,
            streakWeeks = dashboard.streakWeeks,
            streakStatus = streakStatus,
            sessionsThisWeek = dashboard.sessionsThisWeek,
            completedWorkoutIndicesThisWeek = logsThisWeek
                .map { it.first.workoutIdx }
                .filter { it in programIndices }
                .toSet(),
            lastSessionDateLabel = dashboard.recentLogs.firstOrNull()?.dateLabel,
            volume7DaysKg = dashboard.volume7DaysKg,
            trainedWeekdaysThisWeek = logsThisWeek.map { it.second.dayOfWeek.value }.toSet(),
            todayDayOfWeekIso = today.dayOfWeek.value,
            activeProgramId = activeProgram.id,
            weeklySessionsTarget = programIndices.size
        )
    }

    private fun findActiveProgramWorkoutIdx(
        sessionStartTimes: Map<String, Long>,
        programIndices: List<Int>,
        nowMs: Long
    ): Int? = sessionStartTimes
        .mapNotNull { (k, startedAtMs) ->
            val wIdx = k.toIntOrNull() ?: return@mapNotNull null
            if (wIdx !in programIndices) return@mapNotNull null
            val elapsed = nowMs - startedAtMs
            if (startedAtMs > 0L && elapsed in 0L..SetValidationEngine.SESSION_STALE_MS) {
                wIdx to startedAtMs
            } else {
                null
            }
        }
        .maxByOrNull { it.second }
        ?.first

    private fun computeStreakWeeks(
        currentWeekMonday: LocalDate,
        weeksWithSessions: Set<LocalDate>
    ): Int {
        if (weeksWithSessions.isEmpty()) return 0
        var cursor = when {
            weeksWithSessions.contains(currentWeekMonday) -> currentWeekMonday
            weeksWithSessions.contains(currentWeekMonday.minusWeeks(1)) -> currentWeekMonday.minusWeeks(1)
            else -> return 0
        }
        var streak = 0
        while (weeksWithSessions.contains(cursor)) {
            streak++
            cursor = cursor.minusWeeks(1)
        }
        return streak
    }
}
