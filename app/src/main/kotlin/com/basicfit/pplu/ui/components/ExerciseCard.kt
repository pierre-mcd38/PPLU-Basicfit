package com.basicfit.pplu.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
fun ExerciseCard(
    state: ExerciseCardState,
    actions: ExerciseCardActions,
    modifier: Modifier = Modifier,
    isExpandedOverride: Boolean? = null,
    onToggleExpandOverride: (() -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val pos = state.position
    val exercise = state.exercise
    val selectedVariantIdx = state.selectedVariantIdx
    val deloadConfig = state.deloadConfig

    val computed = remember(state.exercise, state.selectedVariantIdx, state.record, state.deloadConfig) {
        computeExerciseCardState(state)
    }
    val variant = computed.variant
    val normRecord = computed.normRecord
    val isPulley = computed.isPulley
    val isPlateCompatible = computed.isPlateCompatible
    val curRatio = computed.curRatio
    val lastRatio = computed.lastRatio
    val isConverted = computed.isConverted
    val activeNumSets = computed.activeNumSets
    val lastSummary = computed.lastSummary
    val convertedSummary = computed.convertedSummary
    val progAdvice = computed.progAdvice
    val stagnationStatus = computed.stagnationStatus
    val hasCurData = computed.hasCurData
    val prSummary = computed.prSummary
    val doneSetsCount = computed.doneSetsCount
    val isExerciseCompleted = computed.isCompleted

    var bioExpanded by remember(pos.workoutIdx, pos.origIdx, selectedVariantIdx) { mutableStateOf(false) }
    var internalCollapsed by remember(pos.workoutIdx, pos.origIdx) { mutableStateOf(isExerciseCompleted) }
    var wasCompleted by remember(pos.workoutIdx, pos.origIdx) { mutableStateOf(isExerciseCompleted) }
    var autofillNonce by remember(pos.workoutIdx, pos.origIdx, selectedVariantIdx) { mutableIntStateOf(0) }
    val isCollapsed = if (isExpandedOverride != null) !isExpandedOverride else internalCollapsed
    val handleToggleCollapse: () -> Unit = {
        focusManager.clearFocus()
        if (onToggleExpandOverride != null) {
            onToggleExpandOverride()
        } else {
            internalCollapsed = !internalCollapsed
        }
    }

    val cardCoachingActions = remember(actions.coaching) {
        actions.coaching.copy(
            onPrefillSets = {
                autofillNonce++
                actions.coaching.onPrefillSets()
            },
            onApplyProgressionTarget = {
                autofillNonce++
                actions.coaching.onApplyProgressionTarget()
            }
        )
    }

    LaunchedEffect(isExerciseCompleted) {
        if (isExpandedOverride == null) {
            internalCollapsed = resolveNextCollapsedState(isExerciseCompleted, wasCompleted, internalCollapsed)
        }
        wasCompleted = isExerciseCompleted
    }

    val cardBorderColor = if (isExerciseCompleted) {
        ObsidianColors.Success.copy(alpha = 0.55f)
    } else {
        ObsidianColors.OutlineSubtle
    }

    val coachingState = remember(
        normRecord,
        selectedVariantIdx,
        isPulley,
        curRatio,
        lastRatio,
        isConverted,
        lastSummary,
        convertedSummary,
        hasCurData,
        deloadConfig,
        stagnationStatus,
        progAdvice
    ) {
        ExerciseCoachingState(
            normRecord = normRecord,
            selectedVariantIdx = selectedVariantIdx,
            pulley = PulleyDisplayContext(isPulley, curRatio, lastRatio, isConverted),
            lastSummary = lastSummary,
            convertedSummary = convertedSummary,
            signals = CoachingSignals(hasCurData, deloadConfig, stagnationStatus, progAdvice)
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = ObsidianColors.Surface,
        border = BorderStroke(1.dp, cardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ExerciseCardHeader(
                posIdx = pos.posIdx,
                variantName = variant.name,
                muscle = exercise.muscle,
                currentBeatsPr = prSummary.currentBeatsPr,
                isCompleted = isExerciseCompleted,
                isCollapsed = isCollapsed,
                isOrderLocked = pos.isOrderLocked,
                canMoveUp = pos.canMoveUp,
                canMoveDown = pos.canMoveDown,
                haptics = haptics,
                onToggleCollapse = handleToggleCollapse,
                onMoveOrder = actions.navigation.onMoveOrder
            )

            if (isCollapsed) {
                if (isExerciseCompleted) {
                    CollapsedExerciseSummaryBar(
                        doneSetsCount = doneSetsCount,
                        activeNumSets = activeNumSets,
                        currentSets = normRecord.currentSets.take(activeNumSets),
                        feeling = normRecord.currentFeeling,
                        onExpand = handleToggleCollapse
                    )
                } else {
                    val (setsLabel, _) = formatSetsSpecChipLabel(exercise, activeNumSets, deloadConfig)
                    PendingCollapsedSummaryBar(
                        setsLabel = setsLabel,
                        restLabel = exercise.effectiveRest(variant),
                        doneSetsCount = doneSetsCount,
                        activeNumSets = activeNumSets,
                        lastSummary = convertedSummary.ifEmpty { lastSummary },
                        onExpand = handleToggleCollapse
                    )
                }
            } else {
                ExerciseVariantSelector(
                    variants = exercise.variants,
                    selectedVariantIdx = selectedVariantIdx,
                    variantHasHistory = state.variantHasHistory,
                    focusManager = focusManager,
                    haptics = haptics,
                    onSelectVariant = actions.navigation.onSelectVariant
                )

                ExerciseSpecChipsRow(
                    exercise = exercise,
                    variant = variant,
                    activeNumSets = activeNumSets,
                    deloadConfig = deloadConfig,
                    isPlateCompatible = isPlateCompatible,
                    isPulley = isPulley,
                    curRatio = curRatio,
                    focusManager = focusManager,
                    haptics = haptics,
                    onStartRestTimer = actions.navigation.onStartRestTimer,
                    onOpenWarmup = actions.navigation.onOpenWarmup,
                    onOpenPlateCalculator = actions.navigation.onOpenPlateCalculator,
                    onSetPulleyRatio = actions.navigation.onSetPulleyRatio
                )

                ExerciseGripAndBioBlock(
                    grip = variant.grip,
                    bioText = variant.bio.ifBlank { exercise.bio },
                    bioExpanded = bioExpanded,
                    onToggleBioExpanded = { bioExpanded = !bioExpanded }
                )

                ExerciseCoachingSection(
                    state = coachingState,
                    actions = cardCoachingActions,
                    focusManager = focusManager,
                    haptics = haptics
                )

                val nextActiveSetIdx = (0 until activeNumSets).firstOrNull {
                    normRecord.currentSets.getOrNull(it)?.done != true
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (sIdx in 0 until activeNumSets) {
                        val curSet = normRecord.currentSets.getOrNull(sIdx) ?: CurrentSetEntry()
                        val lastSet = normRecord.lastSets.getOrNull(sIdx) ?: ArchivedSetEntry()
                        val dispLastKg = if (isPulley) {
                            PulleyCalculator.convertPulleyWeight(lastSet.kg, lastRatio, curRatio)
                        } else {
                            lastSet.kg
                        }
                        val placeholders = SetValidationEngine.resolveSetPlaceholders(variant, normRecord, sIdx)
                        val lastHint = formatSetLastHint(
                            dispLastKg = dispLastKg,
                            lastReps = lastSet.reps,
                            isConverted = isConverted,
                            hasOriginalKg = lastSet.kg.isNotEmpty()
                        )

                        SetInputRow(
                            state = SetInputRowState(
                                identityKey = "${pos.workoutIdx}_${pos.origIdx}_${selectedVariantIdx}_$sIdx",
                                setNumber = sIdx + 1,
                                lastHint = lastHint,
                                kg = SetMetricField(curSet.kg, placeholders.kg.ifEmpty { "kg" }),
                                reps = SetMetricField(curSet.reps, placeholders.reps.ifEmpty { "reps" }),
                                isDone = curSet.done,
                                progAdvice = progAdvice,
                                prSummary = prSummary,
                                lastSetReps = lastSet.reps.trim().toIntOrNull(),
                                highlightNonce = autofillNonce,
                                isActiveSet = sIdx == nextActiveSetIdx
                            ),
                            actions = SetInputRowActions(
                                onKgChange = { newKg -> actions.sets.onUpdateSetMetric(sIdx, newKg, null) },
                                onRepsChange = { newReps -> actions.sets.onUpdateSetMetric(sIdx, null, newReps) },
                                onStepKg = { newKg -> actions.sets.onStepSetMetric(sIdx, newKg, null) },
                                onStepReps = { newReps -> actions.sets.onStepSetMetric(sIdx, null, newReps) },
                                onToggleDone = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actions.sets.onToggleSetDone(sIdx)
                                }
                            )
                        )
                    }
                }

                EffortFeelingRow(
                    selected = normRecord.currentFeeling,
                    onSelect = { feeling ->
                        focusManager.clearFocus()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        actions.sets.onSelectFeeling(if (normRecord.currentFeeling == feeling) null else feeling)
                    }
                )

                NoteInputBar(
                    identityKey = "${pos.workoutIdx}_${pos.origIdx}_$selectedVariantIdx",
                    noteValue = normRecord.note,
                    onNoteChange = actions.sets.onUpdateNote
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CollapsedExerciseSummaryBar(
    doneSetsCount: Int,
    activeNumSets: Int,
    currentSets: List<CurrentSetEntry>,
    feeling: EffortFeeling?,
    onExpand: () -> Unit
) {
    val chips = formatCurrentSetChips(currentSets)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianColors.SuccessContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { role = Role.Button }
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (chips.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    chips.forEach { chip ->
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = ObsidianColors.Background.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = chip,
                                style = TabularNumericStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ObsidianColors.SuccessLight
                                ),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = formatCollapsedSummaryText(doneSetsCount, activeNumSets, currentSets),
                    style = TabularNumericStyle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianColors.SuccessLight
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            feeling?.let { f ->
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = feelingContainerColor(f)
                ) {
                    Text(
                        text = feelingLabel(f),
                        style = MaterialTheme.typography.labelSmall,
                        color = feelingAccentColor(f),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PendingCollapsedSummaryBar(
    setsLabel: String,
    restLabel: String,
    doneSetsCount: Int,
    activeNumSets: Int,
    lastSummary: String,
    onExpand: () -> Unit
) {
    val detailText = buildString {
        append("$setsLabel • Repos $restLabel")
        if (lastSummary.isNotEmpty()) {
            append(" • Dern. $lastSummary")
        }
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics { role = Role.Button }
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = detailText,
                style = TabularNumericStyle.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = ObsidianColors.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (doneSetsCount > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ObsidianColors.PrimaryContainer,
                    border = BorderStroke(1.dp, ObsidianColors.Primary.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "$doneSetsCount/$activeNumSets",
                        style = TabularNumericStyle.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianColors.PrimaryLight
                        ),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
