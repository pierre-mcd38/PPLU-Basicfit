package com.basicfit.pplu.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
fun ExerciseCard(
    workoutIdx: Int,
    origIdx: Int,
    posIdx: Int,
    isOrderLocked: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    exercise: ExerciseDefinition,
    selectedVariantIdx: Int,
    record: ExerciseRecord,
    onSelectVariant: (Int) -> Unit,
    onMoveOrder: (Int) -> Unit,
    onStartRestTimer: (Int) -> Unit,
    onOpenWarmup: () -> Unit,
    onOpenPlateCalculator: () -> Unit,
    onSetPulleyRatio: (Int) -> Unit,
    onPrefillSets: () -> Unit,
    onApplyProgressionTarget: () -> Unit,
    onOpenHistory: () -> Unit,
    onRequestClearSets: () -> Unit,
    onUpdateSetMetric: (setIdx: Int, kg: String?, reps: String?) -> Unit,
    onStepSetMetric: (setIdx: Int, kg: String?, reps: String?) -> Unit,
    onToggleSetDone: (setIdx: Int) -> Unit,
    onSelectFeeling: (EffortFeeling?) -> Unit,
    onEnableDeload: () -> Unit,
    onUpdateNote: (String) -> Unit,
    modifier: Modifier = Modifier,
    deloadConfig: DeloadConfig = DeloadConfig(),
    variantHasHistory: List<Boolean> = emptyList()
) {
    val haptics = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val variant = exercise.variants.getOrNull(selectedVariantIdx) ?: exercise.variants.first()
    val normRecord = remember(record, exercise.numSets) {
        SetValidationEngine.normalizeRecord(record, exercise.numSets)
    }
    val isPulley = remember(variant) { PulleyCalculator.isPulleyVariant(variant) }
    val isPlateCompatible = remember(variant) { PlateCalculator.isPlateCompatibleVariant(variant) }
    val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.pulleyRatio) else 1
    val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.lastPulleyRatio) else 1
    val activeNumSets = remember(exercise, deloadConfig) {
        SetValidationEngine.effectiveNumSets(exercise, deloadConfig)
    }
    val weightStepKg = 1.0
    val isConverted = isPulley && curRatio != lastRatio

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

    var bioExpanded by remember(workoutIdx, origIdx, selectedVariantIdx) { mutableStateOf(false) }
    var isCollapsed by remember(workoutIdx, origIdx) { mutableStateOf(isExerciseCompleted) }
    var wasCompleted by remember(workoutIdx, origIdx) { mutableStateOf(isExerciseCompleted) }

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
                posIdx = posIdx,
                variantName = variant.name,
                muscle = exercise.muscle,
                currentBeatsPr = prSummary.currentBeatsPr,
                isCompleted = isExerciseCompleted,
                isCollapsed = isCollapsed,
                isOrderLocked = isOrderLocked,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                haptics = haptics,
                onToggleCollapse = {
                    focusManager.clearFocus()
                    isCollapsed = !isCollapsed
                },
                onMoveOrder = onMoveOrder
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
                    variantHasHistory = variantHasHistory,
                    focusManager = focusManager,
                    haptics = haptics,
                    onSelectVariant = onSelectVariant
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
                    onStartRestTimer = onStartRestTimer,
                    onOpenWarmup = onOpenWarmup,
                    onOpenPlateCalculator = onOpenPlateCalculator,
                    onSetPulleyRatio = onSetPulleyRatio
                )

                ExerciseGripAndBioBlock(
                    grip = variant.grip,
                    bioText = variant.bio.ifBlank { exercise.bio },
                    bioExpanded = bioExpanded,
                    onToggleBioExpanded = { bioExpanded = !bioExpanded }
                )

                ExerciseCoachingSection(
                    normRecord = normRecord,
                    selectedVariantIdx = selectedVariantIdx,
                    isPulley = isPulley,
                    curRatio = curRatio,
                    lastRatio = lastRatio,
                    isConverted = isConverted,
                    lastSummary = lastSummary,
                    convertedSummary = convertedSummary,
                    hasCurData = hasCurData,
                    deloadConfig = deloadConfig,
                    stagnationStatus = stagnationStatus,
                    progAdvice = progAdvice,
                    focusManager = focusManager,
                    haptics = haptics,
                    onPrefillSets = onPrefillSets,
                    onOpenHistory = onOpenHistory,
                    onRequestClearSets = onRequestClearSets,
                    onEnableDeload = onEnableDeload,
                    onApplyProgressionTarget = onApplyProgressionTarget
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val s1Kg = normRecord.currentSets.firstOrNull()?.kg?.trim().orEmpty()
                    for (sIdx in 0 until activeNumSets) {
                        val curSet = normRecord.currentSets.getOrNull(sIdx) ?: CurrentSetEntry()
                        val lastSet = normRecord.lastSets.getOrNull(sIdx) ?: ArchivedSetEntry()
                        val dispLastKg = if (isPulley) {
                            PulleyCalculator.convertPulleyWeight(lastSet.kg, lastRatio, curRatio)
                        } else {
                            lastSet.kg
                        }
                        val kgPlaceholder = when {
                            sIdx > 0 && s1Kg.isNotEmpty() -> s1Kg
                            dispLastKg.isNotEmpty() -> dispLastKg
                            else -> "kg"
                        }
                        val repsPlaceholder = lastSet.reps.ifEmpty { "reps" }
                        val lastHint = when {
                            PulleyCalculator.isBodyweightSet(dispLastKg, lastSet.reps) -> "PDC×${lastSet.reps.trim()}"
                            dispLastKg.isNotEmpty() || lastSet.reps.isNotEmpty() -> {
                                val prefix = if (isConverted && lastSet.kg.isNotEmpty()) "≈" else ""
                                "$prefix${dispLastKg.ifEmpty { "0" }}×${lastSet.reps.ifEmpty { "0" }}"
                            }
                            else -> null
                        }

                        SetInputRow(
                            identityKey = "${workoutIdx}_${origIdx}_${selectedVariantIdx}_$sIdx",
                            setNumber = sIdx + 1,
                            lastHint = lastHint,
                            kgValue = curSet.kg,
                            repsValue = curSet.reps,
                            kgPlaceholder = kgPlaceholder,
                            repsPlaceholder = repsPlaceholder,
                            weightStepKg = weightStepKg,
                            isDone = curSet.done,
                            onKgChange = { newKg -> onUpdateSetMetric(sIdx, newKg, null) },
                            onRepsChange = { newReps -> onUpdateSetMetric(sIdx, null, newReps) },
                            onStepKg = { newKg -> onStepSetMetric(sIdx, newKg, null) },
                            onStepReps = { newReps -> onStepSetMetric(sIdx, null, newReps) },
                            onToggleDone = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleSetDone(sIdx)
                            }
                        )
                    }
                }

                EffortFeelingRow(
                    selected = normRecord.currentFeeling,
                    onSelect = { feeling ->
                        focusManager.clearFocus()
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectFeeling(if (normRecord.currentFeeling == feeling) null else feeling)
                    }
                )

                NoteInputBar(
                    identityKey = "${workoutIdx}_${origIdx}_$selectedVariantIdx",
                    noteValue = normRecord.note,
                    onNoteChange = onUpdateNote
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
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
