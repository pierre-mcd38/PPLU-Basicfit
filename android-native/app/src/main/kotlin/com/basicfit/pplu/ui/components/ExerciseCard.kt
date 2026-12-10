package com.basicfit.pplu.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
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
    onSetPulleyRatio: (Int) -> Unit,
    onPrefillSets: () -> Unit,
    onOpenHistory: () -> Unit,
    onRequestClearSets: () -> Unit,
    onUpdateSetMetric: (setIdx: Int, kg: String?, reps: String?) -> Unit,
    onToggleSetDone: (setIdx: Int) -> Unit,
    onUpdateNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val variant = exercise.variants.getOrNull(selectedVariantIdx) ?: exercise.variants.first()
    val normRecord = remember(record, exercise.numSets) {
        SetValidationEngine.normalizeRecord(record, exercise.numSets)
    }
    val isPulley = remember(variant) { PulleyCalculator.isPulleyVariant(variant) }
    val curRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.pulleyRatio) else 1
    val lastRatio = if (isPulley) PulleyCalculator.normalizeRatio(normRecord.lastPulleyRatio) else 1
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
    val progAdvice = remember(exercise, variant, normRecord) {
        ProgressionEngine.getAdvice(exercise, variant, normRecord)
    }
    val hasCurData = remember(normRecord.currentSets) {
        SetValidationEngine.hasAnyCurrentSetData(normRecord.currentSets)
    }
    val prSummary = remember(variant, normRecord) {
        SetValidationEngine.computePrAndHistoryPoints(variant, normRecord).first
    }

    var bioExpanded by remember(workoutIdx, origIdx, selectedVariantIdx) { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = ObsidianColors.Surface,
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Header : Numéro + Nom variante + Muscle + Badge PR + Flèches ordre
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianColors.PrimaryContainer)
                        .border(1.dp, ObsidianColors.Primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${posIdx + 1}",
                        style = TabularNumericStyle.copy(
                            color = ObsidianColors.PrimaryLight,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = variant.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = ObsidianColors.TextPrimary,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (prSummary.currentBeatsPr) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ObsidianColors.SuccessContainer,
                                border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.EmojiEvents,
                                        contentDescription = "PR",
                                        tint = ObsidianColors.SuccessLight,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "PR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianColors.SuccessLight,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = exercise.muscle,
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianColors.TextSecondary
                    )
                }

                if (isOrderLocked) {
                    Surface(
                        modifier = Modifier.size(32.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Ordre verrouillé",
                                tint = ObsidianColors.TextMuted.copy(alpha = 0.75f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMoveOrder(-1)
                            },
                            enabled = canMoveUp,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Monter",
                                tint = if (canMoveUp) ObsidianColors.TextSecondary else ObsidianColors.TextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onMoveOrder(1)
                            },
                            enabled = canMoveDown,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowDownward,
                                contentDescription = "Descendre",
                                tint = if (canMoveDown) ObsidianColors.TextSecondary else ObsidianColors.TextMuted.copy(alpha = 0.35f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 2. Sélecteur segmenté des 3 variantes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianColors.SurfaceVariant)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                exercise.variants.forEachIndexed { vIdx, _ ->
                    val selected = vIdx == selectedVariantIdx
                    val bg by animateColorAsState(
                        targetValue = if (selected) ObsidianColors.Primary else Color.Transparent,
                        label = "variantTabBg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(bg)
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelectVariant(vIdx)
                            }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (vIdx == 0) "Principal" else "Variante V$vIdx",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else ObsidianColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            // 3. Pills specs : Séries / RIR / Chrono repos / Chauffe / Poulie
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SpecTagChip(text = exercise.sets, color = ObsidianColors.TextPrimary, containerColor = ObsidianColors.SurfaceVariant)
                SpecTagChip(text = exercise.rir, color = ObsidianColors.TextSecondary, containerColor = ObsidianColors.SurfaceVariant)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianColors.PrimaryContainer,
                    border = BorderStroke(1.dp, ObsidianColors.Primary.copy(alpha = 0.45f)),
                    modifier = Modifier.clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onStartRestTimer(exercise.restSec)
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = ObsidianColors.PrimaryLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Repos ${exercise.rest}",
                            style = TabularNumericStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianColors.PrimaryLight
                            )
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianColors.WarningContainer,
                    border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.45f)),
                    modifier = Modifier.clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onOpenWarmup()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = ObsidianColors.WarningLight,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Chauffe",
                            style = MaterialTheme.typography.labelMedium,
                            color = ObsidianColors.WarningLight,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isPulley) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianColors.InfoContainer)
                            .border(1.dp, ObsidianColors.Info.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Poulie",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.InfoLight,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        listOf(1, 2).forEach { ratio ->
                            val active = curRatio == ratio
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) ObsidianColors.Info else Color.Transparent)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSetPulleyRatio(ratio)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "$ratio:1",
                                    style = TabularNumericStyle.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (active) ObsidianColors.Background else ObsidianColors.InfoLight
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 4. Prise exacte (Ice Sky)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ObsidianColors.InfoContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, ObsidianColors.Info.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FrontHand,
                        contentDescription = null,
                        tint = ObsidianColors.Info,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = variant.grip,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.InfoLight,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // 5. Consigne biomécanique pliable
            val bioText = variant.bio.ifBlank { exercise.bio }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { bioExpanded = !bioExpanded }
                    .animateContentSize()
                    .padding(horizontal = 2.dp, vertical = 2.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = bioText,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary,
                    maxLines = if (bioExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (bioExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (bioExpanded) "Réduire" else "Lire la consigne",
                    tint = ObsidianColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            // 6. Dernière séance & boutons rapides
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianColors.SurfaceVariant.copy(alpha = 0.75f),
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (lastSummary.isNotEmpty()) {
                        val ratioTag = if (isPulley) " • $lastRatio:1" else ""
                        Text(
                            text = "Dernière (${normRecord.lastDate ?: "Arch."}$ratioTag) : $lastSummary",
                            style = TabularNumericStyle.copy(
                                fontSize = 12.sp,
                                color = ObsidianColors.TextSecondary,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        if (isConverted) {
                            Text(
                                text = "Équivalent $curRatio:1 : $convertedSummary",
                                style = TabularNumericStyle.copy(
                                    fontSize = 12.sp,
                                    color = ObsidianColors.SuccessLight,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    } else {
                        val vLbl = if (selectedVariantIdx == 0) "Principal" else "V$selectedVariantIdx"
                        Text(
                            text = "Aucune séance archivée ($vLbl)",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextMuted
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (lastSummary.isNotEmpty()) {
                            QuickActionChip(
                                icon = Icons.Rounded.Bolt,
                                label = "Pré-remplir",
                                tint = ObsidianColors.WarningLight,
                                containerColor = ObsidianColors.WarningContainer,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onPrefillSets()
                                }
                            )
                        }
                        if (normRecord.history.isNotEmpty()) {
                            QuickActionChip(
                                icon = Icons.Rounded.History,
                                label = "Historique (${normRecord.history.size})",
                                tint = ObsidianColors.InfoLight,
                                containerColor = ObsidianColors.InfoContainer,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onOpenHistory()
                                }
                            )
                        }
                        if (hasCurData) {
                            QuickActionChip(
                                icon = Icons.Rounded.DeleteOutline,
                                label = "Vider",
                                tint = ObsidianColors.Danger,
                                containerColor = ObsidianColors.DangerContainer,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRequestClearSets()
                                }
                            )
                        }
                    }

                    if (progAdvice != null) {
                        val isWeightUp = progAdvice is ProgressionAdvice.UpWeight
                        val adviceColor = if (isWeightUp) ObsidianColors.WarningLight else ObsidianColors.SuccessLight
                        val adviceBg = if (isWeightUp) ObsidianColors.WarningContainer else ObsidianColors.SuccessContainer
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = adviceBg,
                            border = BorderStroke(1.dp, adviceColor.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (isWeightUp) Icons.Rounded.TrendingUp else Icons.Rounded.TrackChanges,
                                    contentDescription = null,
                                    tint = adviceColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = when (progAdvice) {
                                        is ProgressionAdvice.UpWeight -> progAdvice.text
                                        is ProgressionAdvice.UpReps -> progAdvice.text
                                    },
                                    style = TabularNumericStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = adviceColor
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // 7. Saisie des 3 séries effectives en lignes horizontales confortables
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val s1Kg = normRecord.currentSets.firstOrNull()?.kg?.trim().orEmpty()
                for (sIdx in 0 until exercise.numSets) {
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
                    val lastHint = if (dispLastKg.isNotEmpty() || lastSet.reps.isNotEmpty()) {
                        val prefix = if (isConverted && lastSet.kg.isNotEmpty()) "≈" else ""
                        "$prefix${dispLastKg.ifEmpty { "0" }}×${lastSet.reps.ifEmpty { "0" }}"
                    } else {
                        null
                    }

                    SetInputRow(
                        identityKey = "${workoutIdx}_${origIdx}_${selectedVariantIdx}_$sIdx",
                        setNumber = sIdx + 1,
                        lastHint = lastHint,
                        kgValue = curSet.kg,
                        repsValue = curSet.reps,
                        kgPlaceholder = kgPlaceholder,
                        repsPlaceholder = repsPlaceholder,
                        isDone = curSet.done,
                        onKgChange = { newKg -> onUpdateSetMetric(sIdx, newKg, null) },
                        onRepsChange = { newReps -> onUpdateSetMetric(sIdx, null, newReps) },
                        onToggleDone = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleSetDone(sIdx)
                        }
                    )
                }
            }

            // 8. Note / Réglages machine
            NoteInputBar(
                identityKey = "${workoutIdx}_${origIdx}_$selectedVariantIdx",
                noteValue = normRecord.note,
                onNoteChange = onUpdateNote
            )
        }
    }
}

@Composable
private fun SetInputRow(
    identityKey: String,
    setNumber: Int,
    lastHint: String?,
    kgValue: String,
    repsValue: String,
    kgPlaceholder: String,
    repsPlaceholder: String,
    isDone: Boolean,
    onKgChange: (String) -> Unit,
    onRepsChange: (String) -> Unit,
    onToggleDone: () -> Unit
) {
    var localKg by remember(identityKey) { mutableStateOf(kgValue) }
    var localReps by remember(identityKey) { mutableStateOf(repsValue) }

    LaunchedEffect(kgValue) {
        if (kgValue != localKg) {
            localKg = kgValue
        }
    }
    LaunchedEffect(repsValue) {
        if (repsValue != localReps) {
            localReps = repsValue
        }
    }

    val rowBg by animateColorAsState(
        targetValue = if (isDone) ObsidianColors.SuccessContainer.copy(alpha = 0.45f) else ObsidianColors.SurfaceVariant.copy(alpha = 0.6f),
        label = "setRowBg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (isDone) ObsidianColors.Success.copy(alpha = 0.5f) else ObsidianColors.OutlineSubtle,
        label = "setRowBorder"
    )
    val checkBg by animateColorAsState(
        targetValue = if (isDone) ObsidianColors.Success else ObsidianColors.SurfaceHighest,
        label = "checkBg"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(rowBg)
            .border(1.dp, rowBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(
            modifier = Modifier.width(56.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "S$setNumber",
                style = TabularNumericStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDone) ObsidianColors.SuccessLight else ObsidianColors.TextPrimary
                )
            )
            if (lastHint != null) {
                Text(
                    text = lastHint,
                    style = TabularNumericStyle.copy(
                        fontSize = 11.sp,
                        color = ObsidianColors.TextMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        CompactDecimalInput(
            value = localKg,
            placeholder = kgPlaceholder,
            unitSuffix = "kg",
            onValueChange = { next ->
                localKg = next
                onKgChange(next)
            },
            modifier = Modifier.weight(1f)
        )

        Text(
            text = "×",
            style = MaterialTheme.typography.titleSmall,
            color = ObsidianColors.TextMuted
        )

        CompactDecimalInput(
            value = localReps,
            placeholder = repsPlaceholder,
            unitSuffix = "reps",
            onValueChange = { next ->
                localReps = next
                onRepsChange(next)
            },
            modifier = Modifier.weight(0.85f)
        )

        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(checkBg)
                .border(
                    width = 1.dp,
                    color = if (isDone) ObsidianColors.Success else ObsidianColors.OutlineSubtle,
                    shape = CircleShape
                )
                .clickable(onClick = onToggleDone),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Valider série S$setNumber",
                tint = if (isDone) ObsidianColors.Background else ObsidianColors.TextSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun CompactDecimalInput(
    value: String,
    placeholder: String,
    unitSuffix: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = { raw ->
            val sanitized = raw.replace(',', '.')
            if (sanitized.length <= 7) {
                onValueChange(sanitized)
            }
        },
        singleLine = true,
        textStyle = TabularNumericStyle.copy(
            color = ObsidianColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        ),
        cursorBrush = SolidColor(ObsidianColors.Primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next
        ),
        modifier = modifier
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianColors.Background.copy(alpha = 0.7f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp),
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TabularNumericStyle.copy(
                                color = ObsidianColors.TextMuted,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = unitSuffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.TextMuted
                )
            }
        }
    )
}

@Composable
private fun NoteInputBar(
    identityKey: String,
    noteValue: String,
    onNoteChange: (String) -> Unit
) {
    var localNote by remember(identityKey) { mutableStateOf(noteValue) }
    LaunchedEffect(noteValue) {
        if (noteValue != localNote) {
            localNote = noteValue
        }
    }

    BasicTextField(
        value = localNote,
        onValueChange = { next ->
            localNote = next
            onNoteChange(next)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodySmall.copy(
            color = ObsidianColors.TextPrimary,
            fontWeight = FontWeight.Medium
        ),
        cursorBrush = SolidColor(ObsidianColors.Primary),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        decorationBox = { innerTextField ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = ObsidianColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (localNote.isEmpty()) {
                        Text(
                            text = "Réglages machine (siège cran, hauteur poulie...)",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerTextField()
                }
            }
        }
    )
}

@Composable
private fun SpecTagChip(
    text: String,
    color: Color,
    containerColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor
    ) {
        Text(
            text = text,
            style = TabularNumericStyle.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = color
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun QuickActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    containerColor: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
