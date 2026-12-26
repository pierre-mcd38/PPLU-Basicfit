package com.basicfit.pplu.ui.components

import androidx.compose.ui.graphics.Color
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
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

internal enum class SetInlineFeedback {
    NONE,
    INVALID,
    TARGET_HIT,
    PR_HIT
}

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

internal fun formatCoachingLastHeader(
    lastDate: String?,
    isPulley: Boolean,
    lastRatio: Int,
    lastFeeling: EffortFeeling?,
    selectedVariantIdx: Int,
    hasHistory: Boolean
): String {
    if (!hasHistory) {
        val vLbl = if (selectedVariantIdx == 0) "Principal" else "V$selectedVariantIdx"
        return "Aucune séance archivée ($vLbl)"
    }
    val ratioTag = if (isPulley) " • $lastRatio:1" else ""
    val feelingTag = lastFeeling?.let { " • ${feelingLabel(it)}" }.orEmpty()
    return "Dernière (${lastDate ?: "Arch."}$ratioTag$feelingTag)"
}

internal fun formatArchivedSetChips(
    sets: List<ArchivedSetEntry>,
    isPulley: Boolean,
    fromRatio: Int,
    toRatio: Int
): List<String> {
    val normFrom = PulleyCalculator.normalizeRatio(fromRatio)
    val normTo = PulleyCalculator.normalizeRatio(toRatio)
    val isConverted = isPulley && normFrom != normTo
    return sets.mapIndexedNotNull { idx, entry ->
        val rawKg = entry.kg.trim()
        val dispKg = if (isConverted) PulleyCalculator.convertPulleyWeight(rawKg, normFrom, normTo) else rawKg
        formatSingleSetChip(idx + 1, dispKg, entry.reps.trim(), isConverted && rawKg.isNotEmpty())
    }
}

internal fun formatCurrentSetChips(sets: List<CurrentSetEntry>): List<String> =
    sets.mapIndexedNotNull { idx, entry ->
        formatSingleSetChip(idx + 1, entry.kg.trim(), entry.reps.trim(), isConverted = false)
    }

private fun formatSingleSetChip(
    setNumber: Int,
    kg: String,
    reps: String,
    isConverted: Boolean
): String? = when {
    PulleyCalculator.isBodyweightSet(kg, reps) -> "S$setNumber · PDC×$reps"
    kg.isNotEmpty() || reps.isNotEmpty() -> {
        val prefix = if (isConverted) "≈" else ""
        "S$setNumber · $prefix${kg.ifEmpty { "0" }}×${reps.ifEmpty { "0" }}"
    }
    else -> null
}

internal fun evaluateSetInlineFeedback(
    kgRaw: String,
    repsRaw: String,
    progAdvice: ProgressionAdvice?,
    prSummary: PrSummary,
    lastSetReps: Int?
): SetInlineFeedback {
    val kgTrim = kgRaw.trim()
    val repsTrim = repsRaw.trim()
    val parsedKg = if (kgTrim.isNotEmpty()) MetricFormatters.parseDecimalInput(kgTrim) else null
    val parsedReps = if (repsTrim.isNotEmpty()) repsTrim.toIntOrNull() else null

    val invalidKg = kgTrim.isNotEmpty() && (parsedKg == null || parsedKg < 0.0 || parsedKg > 999.0)
    val invalidReps = repsTrim.isNotEmpty() && (parsedReps == null || parsedReps <= 0 || parsedReps > 200)
    if (invalidKg || invalidReps) return SetInlineFeedback.INVALID

    val reps = parsedReps ?: return SetInlineFeedback.NONE
    val kg = parsedKg ?: 0.0

    if (beatsCurrentPr(kgRaw, repsRaw, kg, reps, prSummary)) {
        return SetInlineFeedback.PR_HIT
    }
    if (progAdvice != null && hitsAdviceTarget(kg, reps, progAdvice, lastSetReps)) {
        return SetInlineFeedback.TARGET_HIT
    }
    return SetInlineFeedback.NONE
}

private fun beatsCurrentPr(
    kgRaw: String,
    repsRaw: String,
    kg: Double,
    reps: Int,
    prSummary: PrSummary
): Boolean {
    if (prSummary.bestWeightKg > 0.0 && kg > 0.0) {
        val est1Rm = kg * (1.0 + reps / 30.0)
        return kg > prSummary.bestWeightKg || est1Rm > prSummary.bestEstimated1Rm + 0.25
    }
    return prSummary.bestWeightKg == 0.0 &&
        prSummary.bestReps > 0 &&
        PulleyCalculator.isBodyweightSet(kgRaw, repsRaw) &&
        reps > prSummary.bestReps
}

private fun hitsAdviceTarget(
    kg: Double,
    reps: Int,
    advice: ProgressionAdvice,
    lastSetReps: Int?
): Boolean = when (advice) {
    is ProgressionAdvice.UpWeight -> {
        val nextKg = advice.nextKg
        val kgOk = nextKg == null || kg >= nextKg - 0.01
        kgOk && reps >= advice.targetRepMin
    }
    is ProgressionAdvice.UpReps -> {
        val targetReps = if (lastSetReps != null && lastSetReps > 0) {
            minOf(lastSetReps + advice.repDelta, advice.targetRepMax)
        } else {
            advice.targetRepMax
        }
        reps >= targetReps
    }
    is ProgressionAdvice.Maintain -> {
        val targetKg = advice.targetKg
        val targetReps = advice.targetReps
        val kgOk = targetKg == null || kg >= targetKg - 0.01
        val repsOk = targetReps == null || reps >= targetReps
        kgOk && repsOk
    }
    is ProgressionAdvice.Deload -> {
        val targetKg = advice.targetKg
        targetKg != null && kg > 0.0 && kg <= targetKg + 0.01
    }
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
