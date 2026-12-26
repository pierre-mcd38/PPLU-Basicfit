package com.basicfit.pplu.ui.story

import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram

internal data class RecapSheetUiModel(
    val title: String,
    val subtitle: String,
    val workoutShortTab: String
)

internal data class RecapHighlightStat(
    val label: String,
    val value: String
)

internal data class RecapVictoryUiModel(
    val badgeLabel: String,
    val headline: String,
    val stats: List<RecapHighlightStat>,
    val prHighlights: List<SessionPrHighlight>,
    val showCelebration: Boolean
)

internal data class StoryPreviewUiModel(
    val sheetTitle: String,
    val programIndices: List<Int>,
    val resolvedWorkoutIdx: Int,
    val latestLogForWorkout: WorkoutSessionLog?,
    val useScrollableTabs: Boolean,
    val canSharePrimary: Boolean,
    val primaryShareLabel: String,
    val packShareLabel: String,
    val emptyRecapMessage: String
)

internal fun buildRecapSheetUiModel(
    log: WorkoutSessionLog,
    isJustArchived: Boolean
): RecapSheetUiModel {
    val workoutShortTab = PpluProgram.workoutAt(log.workoutIdx)?.shortTab ?: "SÉANCE"
    val logProgram = PpluProgram.programForWorkoutIdx(log.workoutIdx)
    val title = if (isJustArchived) {
        "Séance $workoutShortTab archivée !"
    } else {
        "Recap $workoutShortTab • ${log.dateLabel}"
    }
    val subtitle = buildList {
        add(logProgram.shortBadge)
        log.durationMin?.takeIf { it > 0 }?.let { add("$it min") }
        if (log.totalVolumeKg > 0.0) {
            add(MetricFormatters.formatTonnage(log.totalVolumeKg))
        }
        add("${log.completedSets}/${log.totalSets} séries")
        if (log.prCount > 0) add("${log.prCount} PR")
    }.joinToString(" • ")

    return RecapSheetUiModel(
        title = title,
        subtitle = subtitle,
        workoutShortTab = workoutShortTab
    )
}

internal fun buildRecapVictoryUiModel(
    log: WorkoutSessionLog,
    streakWeeks: Int,
    isJustArchived: Boolean
): RecapVictoryUiModel {
    val workoutShortTab = PpluProgram.workoutAt(log.workoutIdx)?.shortTab ?: "SÉANCE"
    val badgeLabel = when {
        log.prCount > 0 -> {
            val suffix = if (log.prCount > 1) "S" else ""
            "${log.prCount} RECORD$suffix BATTU$suffix"
        }
        log.isDeload -> "DELOAD TERMINÉ"
        else -> "SÉANCE TERMINÉE"
    }
    val headline = if (isJustArchived) {
        "Bravo, $workoutShortTab validée !"
    } else {
        "Recap $workoutShortTab • ${log.dateLabel}"
    }
    val usedSeriesAsFirst = log.totalVolumeKg <= 0.0
    val firstStat = if (!usedSeriesAsFirst) {
        RecapHighlightStat(label = "Tonnage", value = MetricFormatters.formatTonnage(log.totalVolumeKg))
    } else {
        RecapHighlightStat(label = "Séries", value = "${log.completedSets}/${log.totalSets}")
    }
    val secondStat = if ((log.durationMin ?: 0) > 0) {
        RecapHighlightStat(label = "Durée", value = "${log.durationMin} min")
    } else {
        RecapHighlightStat(label = "Exercices", value = "${log.exercisesCount} exos")
    }
    val thirdStat = when {
        streakWeeks > 0 -> RecapHighlightStat(label = "Flamme", value = "$streakWeeks sem.")
        log.prCount > 0 -> RecapHighlightStat(label = "Records", value = "${log.prCount} PR")
        !usedSeriesAsFirst -> RecapHighlightStat(label = "Séries", value = "${log.completedSets}/${log.totalSets}")
        else -> RecapHighlightStat(label = "Exercices", value = "${log.exercisesCount} exos")
    }
    return RecapVictoryUiModel(
        badgeLabel = badgeLabel,
        headline = headline,
        stats = listOf(firstStat, secondStat, thirdStat),
        prHighlights = log.prHighlights,
        showCelebration = isJustArchived || log.prCount > 0
    )
}

internal fun buildStoryPreviewUiModel(
    snapshot: BackupSnapshot,
    activeProgram: TrainingProgram,
    selectedWorkoutIdx: Int,
    isRecapMode: Boolean,
    isSharing: Boolean,
    programIndicesOverride: List<Int>? = null
): StoryPreviewUiModel {
    val programIndices = (programIndicesOverride ?: PpluProgram.workoutIndicesFor(activeProgram))
        .ifEmpty { listOf(0) }
    val resolvedIdx = if (selectedWorkoutIdx in programIndices) selectedWorkoutIdx else programIndices.first()
    val latestLog = snapshot.sessionLogs
        .filter { it.workoutIdx == resolvedIdx }
        .maxByOrNull { it.completedAtMs }
    val sheetTitle = if (isRecapMode) {
        "Recap ${activeProgram.displayName} (9:16)"
    } else {
        "Fiche Story ${activeProgram.displayName} (9:16)"
    }
    val shortTab = PpluProgram.workoutAt(resolvedIdx)?.shortTab ?: "SÉANCE"
    return StoryPreviewUiModel(
        sheetTitle = sheetTitle,
        programIndices = programIndices,
        resolvedWorkoutIdx = resolvedIdx,
        latestLogForWorkout = latestLog,
        useScrollableTabs = programIndices.size > 4,
        canSharePrimary = !isSharing && (!isRecapMode || latestLog != null),
        primaryShareLabel = if (isRecapMode) "Partager Recap" else "Partager PNG",
        packShareLabel = "Pack ${programIndices.size} PNG",
        emptyRecapMessage = "Aucune séance $shortTab archivée pour générer un recap."
    )
}
