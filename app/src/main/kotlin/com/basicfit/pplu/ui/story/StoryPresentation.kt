package com.basicfit.pplu.ui.story

import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram

internal data class RecapSheetUiModel(
    val title: String,
    val subtitle: String,
    val workoutShortTab: String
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
