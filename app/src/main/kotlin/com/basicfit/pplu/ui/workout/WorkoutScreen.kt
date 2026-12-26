package com.basicfit.pplu.ui.workout

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.ExerciseCard
import com.basicfit.pplu.ui.components.ExerciseCardActions
import com.basicfit.pplu.ui.components.ExerciseCardPosition
import com.basicfit.pplu.ui.components.ExerciseCardState
import com.basicfit.pplu.ui.components.ExerciseCoachingActions
import com.basicfit.pplu.ui.components.ExerciseNavigationActions
import com.basicfit.pplu.ui.components.ExerciseSetActions
import com.basicfit.pplu.ui.components.pressScale
import com.basicfit.pplu.ui.theme.ObsidianColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WorkoutScreen(
    state: WorkoutUiState,
    viewModel: WorkoutViewModel,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val wIdx = state.activeWorkoutIdx
    val workout = PpluProgram.workoutAt(wIdx) ?: return
    val order = state.snapshot.exerciseOrder[wIdx.toString()] ?: PpluProgram.defaultOrder(wIdx)
    val focusManager = LocalFocusManager.current
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var warmupTarget by remember { mutableStateOf<ExerciseTarget?>(null) }
    var plateTarget by remember { mutableStateOf<ExerciseTarget?>(null) }
    var historyTarget by remember { mutableStateOf<ExerciseTarget?>(null) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showResetDurationConfirm by remember { mutableStateOf(false) }
    var showDeloadDialog by remember { mutableStateOf(false) }

    if (state.isScreenMode) {
        CondensedScreenMode(
            snapshot = state.snapshot,
            workoutIdx = wIdx,
            deloadConfig = state.deloadConfig,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomInsetPadding.calculateBottomPadding() + 16.dp
            ),
            modifier = modifier
        )
        return
    }

    val quickJumpItems = remember(wIdx, order, state.snapshot, state.deloadConfig) {
        buildQuickJumpItems(wIdx, order, state.snapshot, state.deloadConfig)
    }
    val completedOrigIndices = remember(quickJumpItems) {
        quickJumpItems.filter { it.status == QuickJumpStatus.COMPLETED }.map { it.origIdx }.toSet()
    }
    var expandedOrigIndices by remember(wIdx) {
        mutableStateOf(
            setOfNotNull(resolveFocusedExerciseOrigIdx(wIdx, order, state.snapshot, state.deloadConfig))
        )
    }
    var prevCompletedOrigIndices by remember(wIdx) { mutableStateOf(completedOrigIndices) }

    LaunchedEffect(completedOrigIndices, quickJumpItems) {
        val newlyCompleted = completedOrigIndices - prevCompletedOrigIndices
        prevCompletedOrigIndices = completedOrigIndices
        if (newlyCompleted.isNotEmpty()) {
            val lastCompleted = newlyCompleted.first()
            delay(320L)
            val nextPosIdx = resolveNextOpenExercisePosIdx(lastCompleted, quickJumpItems)
            val nextOrigIdx = nextPosIdx?.let { order.getOrNull(it) }
            expandedOrigIndices = buildSet {
                addAll(expandedOrigIndices - newlyCompleted)
                if (nextOrigIdx != null) add(nextOrigIdx)
            }
            if (nextPosIdx != null) {
                listState.animateScrollToItem(index = nextPosIdx + 1)
            }
        }
    }

    val isSessionComplete = state.sessionStats.pct >= 100 && state.archivePreview.filledExercises > 0
    val requestArchive: () -> Unit = {
        focusManager.clearFocus()
        val preview = viewModel.getArchivePreview(wIdx)
        if (!shouldConfirmBeforeArchive(state.sessionStats, preview)) {
            viewModel.archiveSession(wIdx)
        } else {
            showArchiveConfirm = true
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomInsetPadding.calculateBottomPadding() + if (isSessionComplete) 96.dp else 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "workout-hero-$wIdx") {
                WorkoutHeroCard(
                    workout = workout,
                    order = order,
                    state = state,
                    onResetOrder = { viewModel.exerciseEditor.resetOrder(wIdx) },
                    onOpenDeloadDialog = { showDeloadDialog = true },
                    onChangeDeloadMode = { mode -> viewModel.setDeloadConfig(true, mode) },
                    onDisableDeload = { viewModel.setDeloadConfig(false, state.deloadConfig.mode) },
                    onResetDurationClick = { showResetDurationConfirm = true },
                    onJumpToExercise = { posIdx ->
                        focusManager.clearFocus()
                        order.getOrNull(posIdx)?.let { targetOrigIdx ->
                            expandedOrigIndices = expandedOrigIndices + targetOrigIdx
                        }
                        coroutineScope.launch {
                            listState.animateScrollToItem(index = posIdx + 1)
                        }
                    }
                )
            }

            itemsIndexed(
                items = order,
                key = { _, origIdx -> "$wIdx-$origIdx" }
            ) { posIdx, origIdx ->
                val ex = workout.exercises[origIdx]
                val vIdx = state.snapshot.selectedVariants["${wIdx}_$origIdx"] ?: 0
                val rec = remember(state.snapshot, wIdx, origIdx, vIdx, ex.numSets) {
                    SetValidationEngine.normalizeRecord(state.snapshot.recordFor(wIdx, origIdx, vIdx), ex.numSets)
                }
                val variantHasHistory = remember(state.snapshot, wIdx, origIdx, ex.variants.size) {
                    computeVariantHasHistory(state.snapshot, wIdx, origIdx, ex.variants.size)
                }

                val cardActions = remember(viewModel, wIdx, origIdx, posIdx, vIdx) {
                    ExerciseCardActions(
                        navigation = ExerciseNavigationActions(
                            onSelectVariant = { nextV -> viewModel.exerciseEditor.setVariant(wIdx, origIdx, nextV) },
                            onMoveOrder = { delta -> viewModel.exerciseEditor.moveExercise(wIdx, posIdx, delta) },
                            onStartRestTimer = { secs -> viewModel.startRestTimer(secs) },
                            onOpenWarmup = { warmupTarget = ExerciseTarget(wIdx, origIdx, posIdx, vIdx) },
                            onOpenPlateCalculator = { plateTarget = ExerciseTarget(wIdx, origIdx, posIdx, vIdx) },
                            onSetPulleyRatio = { ratio -> viewModel.exerciseEditor.setPulleyRatio(wIdx, origIdx, vIdx, ratio) }
                        ),
                        coaching = ExerciseCoachingActions(
                            onPrefillSets = { viewModel.exerciseEditor.prefillFromLastSession(wIdx, origIdx, vIdx) },
                            onApplyProgressionTarget = { viewModel.exerciseEditor.applyProgressionTarget(wIdx, origIdx, vIdx) },
                            onOpenHistory = { historyTarget = ExerciseTarget(wIdx, origIdx, posIdx, vIdx) },
                            onRequestClearSets = { viewModel.exerciseEditor.clearCurrentSets(wIdx, origIdx, vIdx) },
                            onEnableDeload = { showDeloadDialog = true }
                        ),
                        sets = ExerciseSetActions(
                            onUpdateSetMetric = { sIdx, kg, reps ->
                                viewModel.exerciseEditor.updateSetMetric(wIdx, origIdx, vIdx, sIdx, kg, reps)
                            },
                            onStepSetMetric = { sIdx, kg, reps ->
                                viewModel.exerciseEditor.updateSetMetric(wIdx, origIdx, vIdx, sIdx, kg, reps, immediate = true)
                            },
                            onToggleSetDone = { sIdx -> viewModel.exerciseEditor.toggleSetDone(wIdx, origIdx, vIdx, sIdx) },
                            onSelectFeeling = { feeling -> viewModel.exerciseEditor.setCurrentFeeling(wIdx, origIdx, vIdx, feeling) },
                            onUpdateNote = { note -> viewModel.exerciseEditor.updateNote(wIdx, origIdx, vIdx, note) }
                        )
                    )
                }

                ExerciseCard(
                    state = ExerciseCardState(
                        position = ExerciseCardPosition(
                            workoutIdx = wIdx,
                            origIdx = origIdx,
                            posIdx = posIdx,
                            isOrderLocked = PpluProgram.isOrderLocked(wIdx, origIdx),
                            canMoveUp = PpluProgram.canSwapPositions(wIdx, order, posIdx, -1),
                            canMoveDown = PpluProgram.canSwapPositions(wIdx, order, posIdx, 1)
                        ),
                        exercise = ex,
                        selectedVariantIdx = vIdx,
                        record = rec,
                        deloadConfig = state.deloadConfig,
                        variantHasHistory = variantHasHistory
                    ),
                    actions = cardActions,
                    isExpandedOverride = origIdx in expandedOrigIndices,
                    onToggleExpandOverride = {
                        expandedOrigIndices = if (origIdx in expandedOrigIndices) {
                            expandedOrigIndices - origIdx
                        } else {
                            expandedOrigIndices + origIdx
                        }
                    },
                    modifier = Modifier.animateItem()
                )
            }

            if (!isSessionComplete) {
                item(key = "workout-footer-$wIdx") {
                    val footerArchive = buildArchiveButtonUiModel(
                        stats = state.sessionStats,
                        preview = state.archivePreview,
                        workoutShortTab = workout.shortTab
                    )
                    val footerContainer by animateColorAsState(
                        targetValue = when (footerArchive.tier) {
                            ArchiveButtonTier.EMPTY -> ObsidianColors.SurfaceVariant
                            ArchiveButtonTier.IN_PROGRESS -> ObsidianColors.SurfaceHighest
                            ArchiveButtonTier.COMPLETE -> ObsidianColors.Primary
                        },
                        label = "footerArchiveBg"
                    )
                    val footerContent by animateColorAsState(
                        targetValue = when (footerArchive.tier) {
                            ArchiveButtonTier.EMPTY -> ObsidianColors.TextMuted
                            ArchiveButtonTier.IN_PROGRESS -> ObsidianColors.TextPrimary
                            ArchiveButtonTier.COMPLETE -> ObsidianColors.OnAccent
                        },
                        label = "footerArchiveContent"
                    )
                    val footerInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            requestArchive()
                        },
                        enabled = footerArchive.enabled,
                        interactionSource = footerInteraction,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .pressScale(footerInteraction),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = footerContainer,
                            contentColor = footerContent,
                            disabledContainerColor = ObsidianColors.SurfaceVariant,
                            disabledContentColor = ObsidianColors.TextMuted
                        ),
                        border = if (footerArchive.tier == ArchiveButtonTier.EMPTY || footerArchive.tier == ArchiveButtonTier.IN_PROGRESS) {
                            BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                        } else {
                            null
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = footerArchive.label,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = isSessionComplete,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = bottomInsetPadding.calculateBottomPadding() + 8.dp
                )
        ) {
            val floatingCtaInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    requestArchive()
                },
                interactionSource = floatingCtaInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .pressScale(floatingCtaInteraction),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ObsidianColors.Primary,
                    contentColor = ObsidianColors.OnAccent
                ),
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = 2.dp,
                    pressedElevation = 0.dp
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Terminer & Archiver ${workout.shortTab}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    WorkoutModalSheets(
        state = state,
        viewModel = viewModel,
        warmupTarget = warmupTarget,
        plateTarget = plateTarget,
        historyTarget = historyTarget,
        onDismissWarmup = { warmupTarget = null },
        onDismissPlate = { plateTarget = null },
        onDismissHistory = { historyTarget = null }
    )

    if (showDeloadDialog) {
        DeloadActivationDialog(
            initialMode = state.deloadConfig.mode,
            onConfirm = { mode ->
                viewModel.setDeloadConfig(true, mode)
                showDeloadDialog = false
            },
            onDismiss = { showDeloadDialog = false }
        )
    }

    if (showArchiveConfirm) {
        ArchiveSessionConfirmDialog(
            workoutShortTab = workout.shortTab,
            preview = viewModel.getArchivePreview(wIdx),
            isDeloadEnabled = state.deloadConfig.enabled,
            onConfirm = {
                viewModel.archiveSession(wIdx)
                showArchiveConfirm = false
            },
            onDismiss = { showArchiveConfirm = false }
        )
    }

    if (showResetDurationConfirm) {
        ResetDurationConfirmDialog(
            onConfirm = {
                viewModel.resetSessionTimer(wIdx)
                showResetDurationConfirm = false
            },
            onDismiss = { showResetDurationConfirm = false }
        )
    }
}
