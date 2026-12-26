package com.basicfit.pplu.ui.components

import androidx.compose.ui.graphics.Color
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.StagnationStatus
import com.basicfit.pplu.platform.timer.RestTimerService
import com.basicfit.pplu.platform.timer.RestTimerState
import com.basicfit.pplu.ui.theme.ObsidianColors

internal val TIMER_PRESETS: List<Pair<String, Int>> = listOf(
    "1m30" to 90,
    "2m00" to 120,
    "2m30" to 150,
    "3m00" to 180
)

internal data class ExerciseCardComputed(
    val variant: ExerciseVariant,
    val normRecord: ExerciseRecord,
    val isPulley: Boolean,
    val isPlateCompatible: Boolean,
    val curRatio: Int,
    val lastRatio: Int,
    val isConverted: Boolean,
    val activeNumSets: Int,
    val lastSummary: String,
    val convertedSummary: String,
    val progAdvice: ProgressionAdvice?,
    val stagnationStatus: StagnationStatus,
    val hasCurData: Boolean,
    val prSummary: PrSummary,
    val doneSetsCount: Int,
    val isCompleted: Boolean
)

internal data class FloatingTimerUiModel(
    val isActive: Boolean,
    val timeText: String,
    val statusLabel: String,
    val progressFraction: Float?,
    val toggleDescription: String
)

internal fun computeExerciseCardState(state: ExerciseCardState): ExerciseCardComputed {
    val exercise = state.exercise
    val variant = exercise.variants.getOrNull(state.selectedVariantIdx) ?: exercise.variants.first()
    val normRecord = SetValidationEngine.normalizeRecord(state.record, exercise.numSets)
    val isPulley = PulleyCalculator.isPulleyVariant(variant)
    val isPlateCompatible = PlateCalculator.isPlateCompatibleVariant(variant)
    val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.pulleyRatio) else 1
    val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.lastPulleyRatio) else 1
    val isConverted = isPulley && curRatio != lastRatio
    val activeNumSets = SetValidationEngine.effectiveNumSets(exercise, state.deloadConfig)
    val lastSummary = PulleyCalculator.formatSetsSummary(normRecord.lastSets)
    val convertedSummary = if (isConverted) {
        PulleyCalculator.formatConvertedSetsSummary(normRecord.lastSets, lastRatio, curRatio)
    } else {
        lastSummary
    }
    val progAdvice = ProgressionEngine.getAdvice(exercise, variant, normRecord, state.deloadConfig)
    val stagnationStatus = ProgressionEngine.detectStagnation(variant, normRecord)
    val hasCurData = SetValidationEngine.hasAnyCurrentSetData(normRecord.currentSets)
    val prSummary = SetValidationEngine.computePrAndHistoryPoints(variant, normRecord).first
    val doneSetsCount = normRecord.currentSets.take(activeNumSets).count { it.done }
    val isCompleted = activeNumSets > 0 && doneSetsCount >= activeNumSets

    return ExerciseCardComputed(
        variant = variant,
        normRecord = normRecord,
        isPulley = isPulley,
        isPlateCompatible = isPlateCompatible,
        curRatio = curRatio,
        lastRatio = lastRatio,
        isConverted = isConverted,
        activeNumSets = activeNumSets,
        lastSummary = lastSummary,
        convertedSummary = convertedSummary,
        progAdvice = progAdvice,
        stagnationStatus = stagnationStatus,
        hasCurData = hasCurData,
        prSummary = prSummary,
        doneSetsCount = doneSetsCount,
        isCompleted = isCompleted
    )
}

internal fun formatSetLastHint(
    dispLastKg: String,
    lastReps: String,
    isConverted: Boolean,
    hasOriginalKg: Boolean
): String? = when {
    PulleyCalculator.isBodyweightSet(dispLastKg, lastReps) -> "PDC×${lastReps.trim()}"
    dispLastKg.isNotEmpty() || lastReps.isNotEmpty() -> {
        val prefix = if (isConverted && hasOriginalKg) "≈" else ""
        "$prefix${dispLastKg.ifEmpty { "0" }}×${lastReps.ifEmpty { "0" }}"
    }
    else -> null
}

internal fun formatSetsSpecChipLabel(
    exercise: ExerciseDefinition,
    activeNumSets: Int,
    deloadConfig: DeloadConfig
): Pair<String, Boolean> {
    val isSetsDeload = deloadConfig.enabled &&
        deloadConfig.mode == DeloadMode.SETS_MINUS_1 &&
        activeNumSets < exercise.numSets
    val label = if (isSetsDeload) {
        "${activeNumSets}×${exercise.repMin}-${exercise.repMax} (Deload)"
    } else {
        exercise.sets
    }
    return label to isSetsDeload
}

internal fun formatCollapsedSummaryText(
    doneSetsCount: Int,
    activeNumSets: Int,
    currentSets: List<CurrentSetEntry>
): String {
    val setsSummary = PulleyCalculator.formatCurrentSetsSummary(currentSets)
    return if (setsSummary.isNotEmpty()) setsSummary else "$doneSetsCount / $activeNumSets séries validées"
}

internal fun formatCoachingLastLine(
    lastSummary: String,
    lastDate: String?,
    isPulley: Boolean,
    lastRatio: Int,
    lastFeeling: EffortFeeling?,
    selectedVariantIdx: Int
): Pair<String, Boolean> {
    if (lastSummary.isNotEmpty()) {
        val ratioTag = if (isPulley) " • $lastRatio:1" else ""
        val feelingTag = lastFeeling?.let { " • ${feelingLabel(it)}" }.orEmpty()
        return "Dernière (${lastDate ?: "Arch."}$ratioTag$feelingTag) : $lastSummary" to true
    }
    val vLbl = if (selectedVariantIdx == 0) "Principal" else "V$selectedVariantIdx"
    return "Aucune séance archivée ($vLbl)" to false
}

internal fun resolveNextCollapsedState(
    isCompleted: Boolean,
    wasCompleted: Boolean,
    currentlyCollapsed: Boolean
): Boolean = when {
    isCompleted && !wasCompleted -> true
    !isCompleted && wasCompleted -> false
    else -> currentlyCollapsed
}

internal fun feelingLabel(feeling: EffortFeeling): String = when (feeling) {
    EffortFeeling.EASY -> "Facile"
    EffortFeeling.TARGET -> "Cible"
    EffortFeeling.FAILURE -> "Échec"
}

internal fun feelingAccentColor(feeling: EffortFeeling): Color = when (feeling) {
    EffortFeeling.EASY -> ObsidianColors.SuccessLight
    EffortFeeling.TARGET -> ObsidianColors.PrimaryLight
    EffortFeeling.FAILURE -> ObsidianColors.Danger
}

internal fun feelingContainerColor(feeling: EffortFeeling): Color = when (feeling) {
    EffortFeeling.EASY -> ObsidianColors.SuccessContainer
    EffortFeeling.TARGET -> ObsidianColors.PrimaryContainer
    EffortFeeling.FAILURE -> ObsidianColors.DangerContainer
}

internal fun buildFloatingTimerUiModel(timerState: RestTimerState): FloatingTimerUiModel {
    val isActive = timerState.isRunning || timerState.isPaused
    val timeText = if (isActive) RestTimerService.formatMMSS(timerState.remainingSec) else "00:00"
    val statusLabel = when {
        timerState.isRunning -> "Repos actif"
        timerState.isPaused -> "Repos en pause"
        else -> "Chrono repos"
    }
    val progress = if (isActive && timerState.totalSec > 0) {
        ((timerState.totalSec - timerState.remainingSec).toFloat() / timerState.totalSec.toFloat())
            .coerceIn(0f, 1f)
    } else {
        null
    }
    val toggleDesc = if (timerState.isRunning) "Mettre en pause" else "Démarrer le repos"
    return FloatingTimerUiModel(
        isActive = isActive,
        timeText = timeText,
        statusLabel = statusLabel,
        progressFraction = progress,
        toggleDescription = toggleDesc
    )
}
