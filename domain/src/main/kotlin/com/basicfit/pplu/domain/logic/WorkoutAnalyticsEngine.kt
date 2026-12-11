package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CalendarDayStatus
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.StreakStatus
import com.basicfit.pplu.domain.model.WeeklyMuscleVolume
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import com.basicfit.pplu.domain.program.PpluProgram
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

/**
 * Moteur analytique pur (Zéro dépendance Android) :
 * - Suggestion de la séance à ouvrir au lancement
 * - Statistiques d'activité, streak hebdomadaire, calendrier 28 jours et volume réel sur 7 jours
 */
object WorkoutAnalyticsEngine {

    const val DELOAD_CYCLE_SESSIONS_THRESHOLD = 4
    const val DELOAD_CYCLE_DAYS_THRESHOLD = 7
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun evaluateDeloadCompletion(
        snapshot: BackupSnapshot,
        deload: DeloadConfig,
        nowMs: Long
    ): DeloadCompletionStatus {
        val activatedAtMs = deload.activatedAtMs
        if (!deload.enabled || activatedAtMs == null || activatedAtMs <= 0L) {
            return DeloadCompletionStatus()
        }
        val deloadSessionsCount = snapshot.sessionLogs.count {
            it.isDeload && it.completedAtMs >= activatedAtMs
        }
        val elapsedDays = ((nowMs - activatedAtMs).coerceAtLeast(0L) / DAY_MS).toInt()
        val shouldSuggestExit = deloadSessionsCount >= DELOAD_CYCLE_SESSIONS_THRESHOLD ||
            elapsedDays >= DELOAD_CYCLE_DAYS_THRESHOLD
        return DeloadCompletionStatus(
            shouldSuggestExit = shouldSuggestExit,
            deloadSessionsCount = deloadSessionsCount,
            elapsedDays = elapsedDays
        )
    }

    fun suggestInitialWorkoutIdx(
        snapshot: BackupSnapshot,
        lastSavedTab: Int,
        nowMs: Long
    ): Int {
        val activeSession = snapshot.sessionStartTimes
            .mapNotNull { (k, startedAtMs) ->
                val wIdx = k.toIntOrNull() ?: return@mapNotNull null
                if (wIdx !in PpluProgram.workouts.indices) return@mapNotNull null
                val elapsed = nowMs - startedAtMs
                if (startedAtMs > 0L && elapsed in 0L..SetValidationEngine.SESSION_STALE_MS) {
                    wIdx to startedAtMs
                } else {
                    null
                }
            }
            .maxByOrNull { it.second }

        if (activeSession != null) {
            return activeSession.first
        }

        val latestLog = snapshot.sessionLogs
            .filter { it.workoutIdx in PpluProgram.workouts.indices && it.completedAtMs > 0L }
            .maxByOrNull { it.completedAtMs }

        if (latestLog != null) {
            return (latestLog.workoutIdx + 1) % PpluProgram.workouts.size
        }

        return lastSavedTab.coerceIn(0, 4)
    }

    fun computeDashboard(
        snapshot: BackupSnapshot,
        nowMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AnalyticsDashboard {
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val currentWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val sevenDaysStart = today.minusDays(6)

        val logsSorted = snapshot.sessionLogs
            .filter { it.workoutIdx in PpluProgram.workouts.indices && it.completedAtMs > 0L }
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

        val actualSetsByGroup = IntArray(PpluProgram.volumeData.size)
        recent7DaysLogs.forEach { (log, _) ->
            log.setsByVolumeGroup.forEach { (groupIdx, count) ->
                if (groupIdx in actualSetsByGroup.indices && count > 0) {
                    actualSetsByGroup[groupIdx] += count
                }
            }
        }

        val weeklyVolume = PpluProgram.volumeData.mapIndexed { idx, metric ->
            WeeklyMuscleVolume(
                groupIndex = idx,
                muscle = metric.muscle,
                actualSets = actualSetsByGroup[idx],
                targetSets = metric.sets,
                targetLabel = metric.target
            )
        }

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
            recentLogs = logsSorted
        )
    }

    fun computeWidgetSummary(
        snapshot: BackupSnapshot,
        nowMs: Long,
        deload: DeloadConfig = DeloadConfig(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): WidgetDashboardSummary {
        val dashboard = computeDashboard(snapshot, nowMs, zoneId)
        val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
        val currentWeekMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

        val activeSession = snapshot.sessionStartTimes
            .mapNotNull { (k, startedAtMs) ->
                val wIdx = k.toIntOrNull() ?: return@mapNotNull null
                if (wIdx !in PpluProgram.workouts.indices) return@mapNotNull null
                val elapsed = nowMs - startedAtMs
                if (startedAtMs > 0L && elapsed in 0L..SetValidationEngine.SESSION_STALE_MS) {
                    wIdx to startedAtMs
                } else {
                    null
                }
            }
            .maxByOrNull { it.second }

        val nextWorkoutIdx: Int
        val isSessionInProgress: Boolean
        val inProgressDoneSets: Int
        val inProgressTotalSets: Int

        if (activeSession != null) {
            nextWorkoutIdx = activeSession.first
            isSessionInProgress = true
            val stats = SetValidationEngine.computeSessionStats(snapshot, nextWorkoutIdx, nowMs, deload)
            inProgressDoneSets = stats.doneSets
            inProgressTotalSets = stats.totalSets
        } else {
            val latestLog = dashboard.recentLogs.firstOrNull()
            nextWorkoutIdx = if (latestLog != null) {
                (latestLog.workoutIdx + 1) % PpluProgram.workouts.size
            } else {
                0
            }
            isSessionInProgress = false
            inProgressDoneSets = 0
            inProgressTotalSets = 0
        }

        val workout = PpluProgram.workouts[nextWorkoutIdx]

        val logsThisWeek = dashboard.recentLogs
            .mapNotNull { log ->
                val date = Instant.ofEpochMilli(log.completedAtMs).atZone(zoneId).toLocalDate()
                if (!date.isBefore(currentWeekMonday) && !date.isAfter(today)) {
                    log to date
                } else {
                    null
                }
            }

        val completedWorkoutIndicesThisWeek = logsThisWeek
            .map { it.first.workoutIdx }
            .toSet()

        val trainedWeekdaysThisWeek = logsThisWeek
            .map { it.second.dayOfWeek.value }
            .toSet()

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
            inProgressDoneSets = inProgressDoneSets,
            inProgressTotalSets = inProgressTotalSets,
            streakWeeks = dashboard.streakWeeks,
            streakStatus = streakStatus,
            sessionsThisWeek = dashboard.sessionsThisWeek,
            completedWorkoutIndicesThisWeek = completedWorkoutIndicesThisWeek,
            lastSessionDateLabel = dashboard.recentLogs.firstOrNull()?.dateLabel,
            volume7DaysKg = dashboard.volume7DaysKg,
            trainedWeekdaysThisWeek = trainedWeekdaysThisWeek,
            todayDayOfWeekIso = today.dayOfWeek.value
        )
    }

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
