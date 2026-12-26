package com.basicfit.pplu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlateCalculatorBottomSheet(
    variant: ExerciseVariant,
    initialTotalWeightKg: Double,
    barCategory: EquipmentBarCategory,
    initialBarWeightKg: Double,
    onBarWeightChanged: (EquipmentBarCategory, Double) -> Unit,
    onApplyWeightToSets: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current

    var targetWeightText by remember(variant.name, initialTotalWeightKg) {
        mutableStateOf(PlateCalculator.formatPreciseWeight(initialTotalWeightKg))
    }
    var barWeightKg by remember(barCategory, initialBarWeightKg) {
        mutableDoubleStateOf(initialBarWeightKg)
    }
    var barEditorExpanded by remember(variant.name) { mutableStateOf(false) }

    val targetTotalKg = MetricFormatters.parseDecimalInput(targetWeightText) ?: 0.0
    val result = remember(targetTotalKg, barWeightKg) {
        PlateCalculator.calculatePlatesPerSide(targetTotalKg, barWeightKg)
    }

    fun stepTargetWeight(delta: Double) {
        targetWeightText = stepPlateTargetWeight(targetWeightText, delta)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun updateBarWeight(nextKg: Double) {
        val clamped = clampPlateBarWeight(nextKg)
        barWeightKg = clamped
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onBarWeightChanged(barCategory, clamped)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianColors.Surface,
        contentColor = ObsidianColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = null,
                    tint = ObsidianColors.PrimaryLight
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Calculateur de disques",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianColors.TextPrimary
                    )
                    Text(
                        text = variant.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Charge totale cible
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianColors.SurfaceVariant,
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Charge totale visée",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianColors.TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PlateAdjustButton(
                            label = "− 2,5",
                            contentDescription = "Retirer 2,5 kilogrammes",
                            onClick = { stepTargetWeight(-2.5) }
                        )

                        BasicTextField(
                            value = targetWeightText,
                            onValueChange = { raw ->
                                val sanitized = MetricFormatters.normalizeDecimalSeparator(raw)
                                if (sanitized.length <= 6) {
                                    targetWeightText = sanitized
                                }
                            },
                            singleLine = true,
                            textStyle = TabularNumericStyle.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ObsidianColors.TextPrimary,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(ObsidianColors.Primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .semantics { contentDescription = "Charge totale visée en kilogrammes" }
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianColors.Background.copy(alpha = 0.75f))
                                .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp),
                            decorationBox = { innerTextField ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        if (targetWeightText.isEmpty()) {
                                            Text(
                                                text = "0",
                                                style = TabularNumericStyle.copy(
                                                    fontSize = 20.sp,
                                                    color = ObsidianColors.TextMuted
                                                )
                                            )
                                        }
                                        innerTextField()
                                    }
                                    Text(
                                        text = "kg",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ObsidianColors.TextMuted
                                    )
                                }
                            }
                        )

                        PlateAdjustButton(
                            label = "+ 2,5",
                            contentDescription = "Ajouter 2,5 kilogrammes",
                            accent = true,
                            onClick = { stepTargetWeight(2.5) }
                        )
                    }
                }
            }

            // Sélecteur barre / chariot (repliable)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianColors.SurfaceVariant,
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .semantics {
                                role = Role.Button
                                contentDescription = if (barEditorExpanded) {
                                    "Masquer les réglages de la barre"
                                } else {
                                    "Modifier le poids de la barre"
                                }
                            }
                            .clickable { barEditorExpanded = !barEditorExpanded },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Barre / chariot",
                                style = MaterialTheme.typography.labelMedium,
                                color = ObsidianColors.TextSecondary
                            )
                            Text(
                                text = "${PlateCalculator.formatPreciseWeight(barWeightKg)} kg",
                                style = TabularNumericStyle.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ObsidianColors.PrimaryLight
                                )
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.Background.copy(alpha = 0.6f),
                            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (barEditorExpanded) "Masquer" else "Modifier",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (barEditorExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = ObsidianColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = barEditorExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                PlateCalculator.BAR_PRESETS_KG.forEach { (presetKg, label) ->
                                    val isSelected = isBarPresetSelected(barWeightKg, presetKg)
                                    TouchTargetBox(
                                        contentDescription = "$label ${PlateCalculator.formatPreciseWeight(presetKg)} kilogrammes",
                                        role = Role.RadioButton,
                                        modifier = Modifier.semantics { selected = isSelected },
                                        onClick = { updateBarWeight(presetKg) }
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) ObsidianColors.Primary else ObsidianColors.Background.copy(alpha = 0.65f),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) ObsidianColors.PrimaryLight.copy(alpha = 0.6f) else ObsidianColors.OutlineSubtle
                                            )
                                        ) {
                                            Text(
                                                text = "${PlateCalculator.formatPreciseWeight(presetKg)} kg • $label",
                                                style = TabularNumericStyle.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = if (isSelected) ObsidianColors.OnAccent else ObsidianColors.TextSecondary
                                                ),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    Triple(-1.0, "− 1 kg", "Retirer 1 kg à la barre"),
                                    Triple(-0.5, "− 0,5", "Retirer 0,5 kg à la barre"),
                                    Triple(0.5, "+ 0,5", "Ajouter 0,5 kg à la barre"),
                                    Triple(1.0, "+ 1 kg", "Ajouter 1 kg à la barre")
                                ).forEach { (delta, lbl, desc) ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = ObsidianColors.Background.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .semantics {
                                                role = Role.Button
                                                contentDescription = desc
                                            }
                                            .clickable { updateBarWeight(barWeightKg + delta) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = lbl,
                                                style = TabularNumericStyle.copy(
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (delta > 0) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary,
                                                    textAlign = TextAlign.Center
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            PlateResultCard(result = result)

            Button(
                onClick = {
                    val weightToApply = PlateCalculator.formatPreciseWeight(result.achievableTotalKg)
                    onApplyWeightToSets(weightToApply)
                    onDismiss()
                },
                enabled = result.achievableTotalKg > 0.0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ObsidianColors.Primary,
                    contentColor = ObsidianColors.OnAccent
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Appliquer ${PlateCalculator.formatPreciseWeight(result.achievableTotalKg)} kg aux séries",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
