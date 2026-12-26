package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.ArchivedSessionDetail
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CalendarDayStatus
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.PersonalRecordsSummary
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WeeklyMuscleVolume
import com.basicfit.pplu.domain.model.WeeklyTrendBucket
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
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
 * - Délégation vers [SessionArchiveEngine] (détail séance) et [PersonalRecordsEngine] (PR)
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
        val activeWorkoutIdx = findActiveProgramWorkoutIdx(snapshot.sessionStartTimes, programIndices, nowMs)
        if (activeWorkoutIdx != null) {
            return programIndices.indexOf(activeWorkoutIdx)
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
            log to Instant.ofEpochMilli(log.completedAtMs).atZone(zoneId).toLocalDate()
        }

        val sessionsThisWeek = logsWithDate.count { (_, date) ->
            !date.isBefore(currentWeekMonday) && !date.isAfter(today)
        }

        val weeksWithSessions = logsWithDate
            .map { (_, date) -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
            .toHashSet()

        val durations = logsSorted.mapNotNull { it.durationMin }.filter { it > 0 }
        val recent7DaysLogs = logsWithDate.filter { (_, date) ->
            !date.isBefore(sevenDaysStart) && !date.isAfter(today)
        }

        return AnalyticsDashboard(
            sessionsThisWeek = sessionsThisWeek,
            streakWeeks = computeStreakWeeks(currentWeekMonday, weeksWithSessions),
            averageDurationMin = if (durations.isNotEmpty()) durations.average().roundToInt() else null,
            volume7DaysKg = recent7DaysLogs.sumOf { (log, _) -> log.totalVolumeKg },
            calendarDays = buildCalendarDays(today, logsWithDate),
            weeklyVolume = buildWeeklyVolume(recent7DaysLogs, activeProgram),
            recentLogs = logsSorted,
            logsByEpochDay = logsWithDate.groupBy(
                keySelector = { it.second.toEpochDay() },
                valueTransform = { it.first }
            ),
            weeklyTrend = computeWeeklyTrend(currentWeekMonday, logsWithDate)
        )
    }

    fun buildSessionDetail(
        snapshot: BackupSnapshot,
        log: WorkoutSessionLog
    ): ArchivedSessionDetail = SessionArchiveEngine.buildSessionDetail(snapshot, log)

    fun computePersonalRecords(
        snapshot: BackupSnapshot,
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): PersonalRecordsSummary = PersonalRecordsEngine.computePersonalRecords(snapshot, activeProgram)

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

    private fun buildWeeklyVolume(
        recent7DaysLogs: List<Pair<WorkoutSessionLog, LocalDate>>,
        activeProgram: TrainingProgram
    ): List<WeeklyMuscleVolume> {
        val volumeMetrics = PpluProgram.volumeDataFor(activeProgram)
        val actualSetsByGroup = IntArray(volumeMetrics.size)
        recent7DaysLogs.forEach { (log, _) ->
            log.setsByVolumeGroup.forEach { (groupIdx, count) ->
                if (groupIdx in actualSetsByGroup.indices && count > 0) {
                    actualSetsByGroup[groupIdx] += count
                }
            }
        }
        return volumeMetrics.mapIndexed { idx, metric ->
            WeeklyMuscleVolume(
                groupIndex = idx,
                muscle = metric.muscle,
                actualSets = actualSetsByGroup[idx],
                targetSets = metric.sets,
                targetLabel = metric.target
            )
        }
    }

    private fun buildCalendarDays(
        today: LocalDate,
        logsWithDate: List<Pair<WorkoutSessionLog, LocalDate>>
    ): List<CalendarDayStatus> {
        val workoutsByDate = logsWithDate.groupBy(
            keySelector = { it.second },
            valueTransform = { it.first.workoutIdx }
        )
        val endSunday = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
        val startMonday = endSunday.minusDays(27)
        return (0L until 28L).map { offset ->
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
