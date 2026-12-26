package com.basicfit.pplu.ui.workout

import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ArchivePreview
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.program.PpluProgram

internal enum class QuickJumpStatus {
    IDLE,
    IN_PROGRESS,
    COMPLETED
}

internal enum class ArchiveButtonTier {
    EMPTY,
    IN_PROGRESS,
    COMPLETE
}

internal data class ArchiveButtonUiModel(
    val tier: ArchiveButtonTier,
    val label: String,
    val enabled: Boolean
)

internal fun buildArchiveButtonUiModel(
    stats: SessionStats,
    preview: ArchivePreview,
    workoutShortTab: String? = null
): ArchiveButtonUiModel = when {
    preview.filledExercises == 0 -> ArchiveButtonUiModel(
        tier = ArchiveButtonTier.EMPTY,
        label = "Archiver (aucune série saisie)",
        enabled = false
    )
    stats.pct >= 100 -> ArchiveButtonUiModel(
        tier = ArchiveButtonTier.COMPLETE,
        label = workoutShortTab?.let { "Séance $it complète — Archiver" }
            ?: "Séance complète — Archiver",
        enabled = true
    )
    else -> ArchiveButtonUiModel(
        tier = ArchiveButtonTier.IN_PROGRESS,
        label = workoutShortTab?.let { "Archiver $it (${stats.doneSets}/${stats.totalSets})" }
            ?: "Valider & Archiver (${stats.doneSets}/${stats.totalSets})",
        enabled = true
    )
}

internal data class QuickJumpItemUiModel(
    val posIdx: Int,
    val origIdx: Int,
    val doneSets: Int,
    val activeSets: Int,
    val status: QuickJumpStatus,
    val contentDescription: String
)

internal data class DeloadBannerUiModel(
    val title: String,
    val showQuickDisable: Boolean,
    val showExitSuggestion: Boolean,
    val exitReasonLabel: String?,
    val exitBannerText: String?
)

internal enum class CondensedPerfTone {
    TODAY,
    HISTORY,
    EMPTY
}

internal data class CondensedExerciseUiModel(
    val posNumber: Int,
    val origIdx: Int,
    val variantName: String,
    val setsAndRestLabel: String,
    val gripLabel: String,
    val perfText: String,
    val perfTone: CondensedPerfTone,
    val noteLabel: String?
)

internal data class CondensedScreenUiModel(
    val title: String,
    val subtitle: String,
    val deloadBannerText: String?,
    val items: List<CondensedExerciseUiModel>
)

internal fun buildQuickJumpItems(
    workoutIdx: Int,
    order: List<Int>,
    snapshot: BackupSnapshot,
    deloadConfig: DeloadConfig
): List<QuickJumpItemUiModel> {
    val workout = PpluProgram.workoutAt(workoutIdx) ?: return emptyList()
    return order.mapIndexedNotNull { posIdx, origIdx ->
        val ex = workout.exercises.getOrNull(origIdx) ?: return@mapIndexedNotNull null
        val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
        val rec = SetValidationEngine.normalizeRecord(
            snapshot.recordFor(workoutIdx, origIdx, vIdx),
            ex.numSets
        )
        val activeSets = SetValidationEngine.effectiveNumSets(ex, deloadConfig)
        val activeWindow = rec.currentSets.take(activeSets)
        val doneSets = activeWindow.count { it.done }
        val hasData = SetValidationEngine.hasAnyCurrentSetData(activeWindow)
        val status = when {
            activeSets > 0 && doneSets >= activeSets -> QuickJumpStatus.COMPLETED
            doneSets > 0 || hasData -> QuickJumpStatus.IN_PROGRESS
            else -> QuickJumpStatus.IDLE
        }
        val desc = when (status) {
            QuickJumpStatus.COMPLETED -> "Aller à l'exercice ${posIdx + 1}, terminé"
            QuickJumpStatus.IN_PROGRESS ->
                "Aller à l'exercice ${posIdx + 1}, en cours ($doneSets sur $activeSets séries)"
            QuickJumpStatus.IDLE -> "Aller à l'exercice ${posIdx + 1}"
        }
        QuickJumpItemUiModel(
            posIdx = posIdx,
            origIdx = origIdx,
            doneSets = doneSets,
            activeSets = activeSets,
            status = status,
            contentDescription = desc
        )
    }
}

internal fun buildDeloadBannerUiModel(
    deloadConfig: DeloadConfig,
    deloadCompletion: DeloadCompletionStatus
): DeloadBannerUiModel {
    val showExit = deloadCompletion.shouldSuggestExit
    val title = if (!showExit && deloadConfig.activatedAtMs != null) {
        "Semaine Deload active • ${deloadCompletion.deloadSessionsCount}/${deloadCompletion.cycleSessionsThreshold}"
    } else {
        "Semaine Deload active"
    }
    val exitReason = if (showExit) {
        if (deloadCompletion.deloadSessionsCount >= deloadCompletion.cycleSessionsThreshold) {
            "${deloadCompletion.deloadSessionsCount} séances Deload"
        } else {
            "${deloadCompletion.elapsedDays} j"
        }
    } else {
        null
    }
    val exitBannerText = exitReason?.let { "Cycle Deload terminé ($it) — Reprendre normal ?" }
    return DeloadBannerUiModel(
        title = title,
        showQuickDisable = !showExit,
        showExitSuggestion = showExit,
        exitReasonLabel = exitReason,
        exitBannerText = exitBannerText
    )
}

internal fun formatSessionProgressLabel(stats: SessionStats): String =
    "${stats.doneSets} / ${stats.totalSets} séries (${stats.pct} %)"

internal fun computeSessionProgressFraction(stats: SessionStats): Float =
    (stats.pct / 100f).coerceIn(0f, 1f)

internal enum class ProgressMomentumTier {
    START,
    BUILDING,
    FINAL_STRETCH,
    COMPLETE
}

internal data class SessionProgressUiModel(
    val label: String,
    val momentumHint: String?,
    val visualFraction: Float,
    val tier: ProgressMomentumTier
)

internal fun buildSessionProgressUiModel(
    stats: SessionStats,
    hasSessionStarted: Boolean
): SessionProgressUiModel {
    val remaining = (stats.totalSets - stats.doneSets).coerceAtLeast(0)
    val visualFraction = when {
        stats.pct >= 100 -> 1f
        stats.doneSets == 0 -> if (hasSessionStarted || stats.elapsedMin != null) 0.06f else 0.03f
        else -> (0.06f + 0.94f * (stats.pct / 100f)).coerceIn(0.06f, 0.99f)
    }
    val (tier, hint) = when {
        stats.pct >= 100 -> ProgressMomentumTier.COMPLETE to "Séance complète !"
        stats.doneSets > 0 && (remaining in 1..3 || stats.pct >= 75) -> {
            val suffix = if (remaining > 1) "s" else ""
            ProgressMomentumTier.FINAL_STRETCH to "Dernière ligne droite • plus que $remaining série$suffix !"
        }
        stats.doneSets > 0 && stats.pct >= 50 -> {
            ProgressMomentumTier.BUILDING to "Plus de la moitié effectuée"
        }
        else -> ProgressMomentumTier.START to null
    }
    return SessionProgressUiModel(
        label = formatSessionProgressLabel(stats),
        momentumHint = hint,
        visualFraction = visualFraction,
        tier = tier
    )
}

internal fun shouldConfirmBeforeArchive(
    stats: SessionStats,
    preview: ArchivePreview
): Boolean = preview.filledExercises > 0 && stats.pct < 100

internal fun resolveFocusedExerciseOrigIdx(
    workoutIdx: Int,
    order: List<Int>,
    snapshot: BackupSnapshot,
    deloadConfig: DeloadConfig
): Int? = buildQuickJumpItems(workoutIdx, order, snapshot, deloadConfig)
    .firstOrNull { it.status != QuickJumpStatus.COMPLETED }
    ?.origIdx

internal fun resolveNextOpenExercisePosIdx(
    completedOrigIdx: Int,
    quickJumpItems: List<QuickJumpItemUiModel>
): Int? {
    val currentIndex = quickJumpItems.indexOfFirst { it.origIdx == completedOrigIdx }
    val afterCurrent = if (currentIndex >= 0) {
        quickJumpItems.drop(currentIndex + 1).firstOrNull { it.status != QuickJumpStatus.COMPLETED }
    } else {
        null
    }
    return (afterCurrent ?: quickJumpItems.firstOrNull { it.status != QuickJumpStatus.COMPLETED })?.posIdx
}

internal fun buildCondensedScreenUiModel(
    snapshot: BackupSnapshot,
    workoutIdx: Int,
    deloadConfig: DeloadConfig
): CondensedScreenUiModel? {
    val workout = PpluProgram.workoutAt(workoutIdx) ?: return null
    val order = snapshot.exerciseOrder[workoutIdx.toString()] ?: PpluProgram.defaultOrder(workoutIdx)
    val deloadBannerText = if (deloadConfig.enabled) {
        val modeTxt = if (deloadConfig.mode == DeloadMode.LOAD_MINUS_15) "-15 % charge" else "-1 série"
        "Semaine Deload active ($modeTxt)"
    } else {
        null
    }

    val items = order.mapIndexedNotNull { posIdx, origIdx ->
        val ex = workout.exercises.getOrNull(origIdx) ?: return@mapIndexedNotNull null
        val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
        val variant = ex.variants.getOrNull(vIdx) ?: ex.variants.first()
        val rec = SetValidationEngine.normalizeRecord(snapshot.recordFor(workoutIdx, origIdx, vIdx), ex.numSets)

        val isPulley = PulleyCalculator.isPulleyVariant(variant)
        val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.pulleyRatio) else 1
        val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(rec.lastPulleyRatio) else 1
        val curStr = PulleyCalculator.formatCurrentSetsSummary(rec.currentSets)
        val lastStr = PulleyCalculator.formatSetsSummary(rec.lastSets)

        val (perfText, perfTone) = resolveCondensedPerfDisplay(
            curStr = curStr,
            lastStr = lastStr,
            isPulley = isPulley,
            curRatio = curRatio,
            lastRatio = lastRatio,
            lastDate = rec.lastDate,
            lastSets = rec.lastSets
        )

        val activeSets = SetValidationEngine.effectiveNumSets(ex, deloadConfig)
        val isSetsDeload = deloadConfig.enabled &&
            deloadConfig.mode == DeloadMode.SETS_MINUS_1 &&
            activeSets < ex.numSets
        val setsTxt = if (isSetsDeload) "${activeSets}×${ex.repMin}-${ex.repMax}" else ex.sets

        CondensedExerciseUiModel(
            posNumber = posIdx + 1,
            origIdx = origIdx,
            variantName = variant.name,
            setsAndRestLabel = "$setsTxt • ${ex.effectiveRest(variant)}",
            gripLabel = "Prise : ${variant.grip}",
            perfText = perfText,
            perfTone = perfTone,
            noteLabel = rec.note.trim().takeIf { it.isNotEmpty() }?.let { "Réglage : $it" }
        )
    }

    return CondensedScreenUiModel(
        title = workout.title,
        subtitle = workout.subtitle,
        deloadBannerText = deloadBannerText,
        items = items
    )
}

private fun resolveCondensedPerfDisplay(
    curStr: String,
    lastStr: String,
    isPulley: Boolean,
    curRatio: Int,
    lastRatio: Int,
    lastDate: String?,
    lastSets: List<com.basicfit.pplu.domain.model.ArchivedSetEntry>
): Pair<String, CondensedPerfTone> = when {
    curStr.isNotEmpty() -> "Aujourd'hui : $curStr" to CondensedPerfTone.TODAY
    lastStr.isNotEmpty() && isPulley && curRatio != lastRatio -> {
        val conv = PulleyCalculator.formatConvertedSetsSummary(lastSets, lastRatio, curRatio)
        "Équiv. $curRatio:1 ($lastRatio:1→$curRatio:1) : $conv" to CondensedPerfTone.HISTORY
    }
    lastStr.isNotEmpty() -> {
        val ratioTag = if (isPulley) " • $lastRatio:1" else ""
        "Dernière (${lastDate ?: "Arch."}$ratioTag) : $lastStr" to CondensedPerfTone.HISTORY
    }
    else -> "Aucune série enregistrée" to CondensedPerfTone.EMPTY
}

internal fun formatArchiveConfirmMessage(
    preview: ArchivePreview,
    isDeloadEnabled: Boolean
): String {
    val deloadNote = if (isDeloadEnabled) {
        " (archivée en mode Deload sans modifier tes charges de référence)"
    } else {
        ""
    }
    return "${preview.filledExercises} exercice(s) saisi(s) " +
        "(${preview.doneSets} / ${preview.totalSets} séries validées)$deloadNote. " +
        "Les champs du jour seront enregistrés dans l'historique puis réinitialisés."
}

internal fun computeVariantHasHistory(
    snapshot: BackupSnapshot,
    workoutIdx: Int,
    origIdx: Int,
    variantCount: Int
): List<Boolean> = (0 until variantCount).map { vIdx ->
    val vRec = snapshot.recordFor(workoutIdx, origIdx, vIdx)
    vRec.history.isNotEmpty() || vRec.lastSets.any { it.kg.isNotBlank() || it.reps.isNotBlank() }
}
