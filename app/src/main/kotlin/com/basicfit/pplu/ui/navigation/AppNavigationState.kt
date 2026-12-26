package com.basicfit.pplu.ui.navigation

import android.content.Intent
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.program.PpluProgram

internal enum class NavigationLayoutMode {
    STANDARD,
    SCROLLABLE
}

internal data class ResolvedNavigationTab(
    val isSystemTab: Boolean,
    val workoutTabIdx: Int,
    val globalWorkoutIdx: Int
)

internal fun extractWorkoutIdxFromIntent(intent: Intent?): Int? {
    if (intent == null) return null
    val hasAction = intent.action == MainActivity.ACTION_OPEN_WORKOUT
    if (!hasAction && !intent.hasExtra(MainActivity.EXTRA_WORKOUT_IDX)) return null
    val rawInt = intent.getIntExtra(MainActivity.EXTRA_WORKOUT_IDX, -1)
    if (rawInt in PpluProgram.allWorkouts.indices) return rawInt
    val rawStr = intent.getStringExtra(MainActivity.EXTRA_WORKOUT_IDX)?.trim()?.toIntOrNull()
    return rawStr?.takeIf { it in PpluProgram.allWorkouts.indices }
}

internal fun resolveNavigationLayoutMode(workoutCount: Int): NavigationLayoutMode =
    if (workoutCount <= 4) NavigationLayoutMode.STANDARD else NavigationLayoutMode.SCROLLABLE

internal fun resolveDeepLinkTab(
    targetWorkoutIdx: Int,
    programIndices: List<Int>
): ResolvedNavigationTab {
    val safeIndices = programIndices.ifEmpty { listOf(0) }
    val mappedPos = safeIndices.indexOf(targetWorkoutIdx).takeIf { it >= 0 }
        ?: targetWorkoutIdx.coerceIn(0, safeIndices.lastIndex)
    return ResolvedNavigationTab(
        isSystemTab = false,
        workoutTabIdx = mappedPos,
        globalWorkoutIdx = safeIndices[mappedPos]
    )
}

internal fun resolveInitialNavigationTab(
    initialTab: Int,
    programIndices: List<Int>
): ResolvedNavigationTab {
    val safeIndices = programIndices.ifEmpty { listOf(0) }
    return if (initialTab >= safeIndices.size) {
        ResolvedNavigationTab(
            isSystemTab = true,
            workoutTabIdx = 0,
            globalWorkoutIdx = safeIndices.first()
        )
    } else {
        val safePos = initialTab.coerceIn(0, safeIndices.lastIndex)
        ResolvedNavigationTab(
            isSystemTab = false,
            workoutTabIdx = safePos,
            globalWorkoutIdx = safeIndices[safePos]
        )
    }
}

internal fun resolveTopBarTitle(
    isSystemTabSelected: Boolean,
    programWorkouts: List<WorkoutPlan>,
    safeWorkoutTabIdx: Int
): String {
    if (isSystemTabSelected) return "SYSTÈME"
    val idx = safeWorkoutTabIdx.coerceIn(0, programWorkouts.lastIndex.coerceAtLeast(0))
    return programWorkouts.getOrNull(idx)?.shortTab ?: "SYSTÈME"
}

internal fun resolveNavTabFontSizeSp(shortTab: String): Float =
    if (shortTab.length > 6) 9.5f else 10.5f

internal fun resolveKeepScreenOnDescription(keepScreenOn: Boolean): String =
    if (keepScreenOn) "Désactiver le maintien d'écran" else "Activer le maintien d'écran"

internal fun resolveScreenModeDescription(isScreenMode: Boolean): String =
    if (isScreenMode) "Quitter le mode Screen" else "Activer le mode Screen"

internal fun shouldEmitTimerFinishedSnackbar(
    finishedEventId: Long,
    lastFinishedTimerId: Long
): Boolean = finishedEventId > 0L && finishedEventId != lastFinishedTimerId

internal fun resolveRecommendedWorkoutTabIdx(
    snapshot: BackupSnapshot,
    activeProgram: TrainingProgram,
    nowMs: Long
): Int {
    val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
    val suggested = WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(
        snapshot = snapshot,
        lastSavedTab = 0,
        nowMs = nowMs,
        activeProgram = activeProgram
    )
    return suggested.coerceIn(0, programIndices.lastIndex.coerceAtLeast(0))
}

internal fun shouldShowFirstLaunchOnboarding(
    onboardingCompleted: Boolean,
    snapshot: BackupSnapshot
): Boolean {
    if (onboardingCompleted) return false
    val hasExistingData = snapshot.updatedAt > 0L ||
        snapshot.sessionLogs.isNotEmpty() ||
        snapshot.exercisePerformances.isNotEmpty() ||
        snapshot.sessionDrafts.isNotEmpty() ||
        snapshot.records.isNotEmpty()
    return !hasExistingData
}
