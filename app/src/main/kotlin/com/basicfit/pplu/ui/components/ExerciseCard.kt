package com.basicfit.pplu.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.ProgressionEngine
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
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val pos = state.position
    val exercise = state.exercise
    val selectedVariantIdx = state.selectedVariantIdx
    val deloadConfig = state.deloadConfig
    val variant = exercise.variants.getOrNull(selectedVariantIdx) ?: exercise.variants.first()

    val normRecord = remember(state.record, exercise.numSets) {
        SetValidationEngine.normalizeRecord(state.record, exercise.numSets)
    }
    val isPulley = remember(variant) { PulleyCalculator.isPulleyVariant(variant) }
    val isPlateCompatible = remember(variant) { PlateCalculator.isPlateCompatibleVariant(variant) }
    val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.pulleyRatio) else 1
    val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.lastPulleyRatio) else 1
    val isConverted = isPulley && curRatio != lastRatio
    val activeNumSets = remember(exercise, deloadConfig) {
        SetValidationEngine.effectiveNumSets(exercise, deloadConfig)
    }

    val lastSummary = remember(normRecord.lastSets) {
        PulleyCalculator.formatSetsSummary(normRecord.lastSets)
    }
    val convertedSummary = remember(normRecord.lastSets, lastRatio, curRatio, isConverted) {
        if (isConverted) {
            PulleyCalculator.formatConvertedSetsSummary(normRecord.lastSets, lastRatio, curRatio)
        } else {
            lastSummary
        }
    }
    val progAdvice = remember(exercise, variant, normRecord, deloadConfig) {
        ProgressionEngine.getAdvice(exercise, variant, normRecord, deloadConfig)
    }
    val stagnationStatus = remember(variant, normRecord) {
        ProgressionEngine.detectStagnation(variant, normRecord)
    }
    val hasCurData = remember(normRecord.currentSets) {
        SetValidationEngine.hasAnyCurrentSetData(normRecord.currentSets)
    }
    val prSummary = remember(variant, normRecord) {
        SetValidationEngine.computePrAndHistoryPoints(variant, normRecord).first
    }
    val doneSetsCount = remember(normRecord.currentSets, activeNumSets) {
        normRecord.currentSets.take(activeNumSets).count { it.done }
    }
    val isExerciseCompleted = activeNumSets > 0 && doneSetsCount >= activeNumSets

    var bioExpanded by remember(pos.workoutIdx, pos.origIdx, selectedVariantIdx) { mutableStateOf(false) }
    var isCollapsed by remember(pos.workoutIdx, pos.origIdx) { mutableStateOf(isExerciseCompleted) }
    var wasCompleted by remember(pos.workoutIdx, pos.origIdx) { mutableStateOf(isExerciseCompleted) }

    LaunchedEffect(isExerciseCompleted) {
        if (isExerciseCompleted && !wasCompleted) {
            isCollapsed = true
        } else if (!isExerciseCompleted && wasCompleted) {
            isCollapsed = false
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
                onToggleCollapse = {
                    focusManager.clearFocus()
                    isCollapsed = !isCollapsed
                },
                onMoveOrder = actions.navigation.onMoveOrder
            )

            if (isCollapsed) {
                CollapsedExerciseSummaryBar(
                    doneSetsCount = doneSetsCount,
                    activeNumSets = activeNumSets,
                    currentSets = normRecord.currentSets.take(activeNumSets),
                    feeling = normRecord.currentFeeling,
                    onExpand = {
                        focusManager.clearFocus()
                        isCollapsed = false
                    }
                )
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
                    actions = actions.coaching,
                    focusManager = focusManager,
                    haptics = haptics
                )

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
                        val lastHint = when {
                            PulleyCalculator.isBodyweightSet(dispLastKg, lastSet.reps) -> "PDC×${lastSet.reps.trim()}"
                            dispLastKg.isNotEmpty() || lastSet.reps.isNotEmpty() -> {
                                val prefix = if (isConverted && lastSet.kg.isNotEmpty()) "≈" else ""
                                "$prefix${dispLastKg.ifEmpty { "0" }}×${lastSet.reps.ifEmpty { "0" }}"
                            }
                            else -> null
                        }

                        SetInputRow(
                            state = SetInputRowState(
                                identityKey = "${pos.workoutIdx}_${pos.origIdx}_${selectedVariantIdx}_$sIdx",
                                setNumber = sIdx + 1,
                                lastHint = lastHint,
                                kg = SetMetricField(curSet.kg, placeholders.kg.ifEmpty { "kg" }),
                                reps = SetMetricField(curSet.reps, placeholders.reps.ifEmpty { "reps" }),
                                isDone = curSet.done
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

@Composable
private fun CollapsedExerciseSummaryBar(
    doneSetsCount: Int,
    activeNumSets: Int,
    currentSets: List<CurrentSetEntry>,
    feeling: EffortFeeling?,
    onExpand: () -> Unit
) {
    val setsSummary = PulleyCalculator.formatCurrentSetsSummary(currentSets)
    val summaryText = if (setsSummary.isNotEmpty()) {
        setsSummary
    } else {
        "$doneSetsCount / $activeNumSets séries validées"
    }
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = summaryText,
                style = TabularNumericStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianColors.SuccessLight
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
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
