package com.basicfit.pplu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlin.math.abs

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

    val targetTotalKg = MetricFormatters.parseDecimalInput(targetWeightText) ?: 0.0
    val result = remember(targetTotalKg, barWeightKg) {
        PlateCalculator.calculatePlatesPerSide(targetTotalKg, barWeightKg)
    }

    fun stepTargetWeight(delta: Double) {
        val next = (targetTotalKg + delta).coerceAtLeast(0.0)
        targetWeightText = PlateCalculator.formatPreciseWeight(next)
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun updateBarWeight(nextKg: Double) {
        val clamped = nextKg.coerceIn(0.0, 100.0)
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
            // En-tête
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = null,
                    tint = ObsidianColors.InfoLight
                )
                Column {
                    Text(
                        text = "Calculateur de disques",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianColors.InfoLight
                    )
                    Text(
                        text = variant.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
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
                                .height(44.dp)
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
                            accent = true,
                            onClick = { stepTargetWeight(2.5) }
                        )
                    }
                }
            }

            // Sélecteur barre / chariot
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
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

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlateCalculator.BAR_PRESETS_KG.forEach { (presetKg, label) ->
                            val selected = abs(barWeightKg - presetKg) < 0.05
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) ObsidianColors.Primary else ObsidianColors.Background.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) ObsidianColors.PrimaryLight.copy(alpha = 0.6f) else ObsidianColors.OutlineSubtle
                                ),
                                modifier = Modifier.clickable { updateBarWeight(presetKg) }
                            ) {
                                Text(
                                    text = "${PlateCalculator.formatPreciseWeight(presetKg)} kg • $label",
                                    style = TabularNumericStyle.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) Color.White else ObsidianColors.TextSecondary
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(-1.0 to "− 1 kg", -0.5 to "− 0,5", 0.5 to "+ 0,5", 1.0 to "+ 1 kg").forEach { (delta, lbl) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObsidianColors.Background.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { updateBarWeight(barWeightKg + delta) }
                            ) {
                                Text(
                                    text = lbl,
                                    style = TabularNumericStyle.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (delta > 0) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary,
                                        textAlign = TextAlign.Center
                                    ),
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Résultat par côté
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianColors.SurfaceVariant,
                border = BorderStroke(1.dp, ObsidianColors.Info.copy(alpha = 0.35f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (result.isBarOnly) {
                        Text(
                            text = "Barre à vide — aucun disque à ajouter",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianColors.TextSecondary
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${PlateCalculator.formatPreciseWeight(result.loadPerSideKg)} kg / côté",
                                style = TabularNumericStyle.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ObsidianColors.PrimaryLight
                                )
                            )
                            Text(
                                text = "Total : ${PlateCalculator.formatPreciseWeight(result.achievableTotalKg)} kg",
                                style = TabularNumericStyle.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianColors.TextSecondary
                                )
                            )
                        }

                        // Schéma visuel d'un manchon de barre
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianColors.Background.copy(alpha = 0.7f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(ObsidianColors.TextMuted.copy(alpha = 0.7f))
                            )
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .height(26.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ObsidianColors.TextSecondary)
                            )

                            result.platesPerSide.forEach { stack ->
                                val style = plateVisualStyle(stack.plateKg)
                                repeat(stack.countPerSide) {
                                    Box(
                                        modifier = Modifier
                                            .width(style.width)
                                            .height(style.height)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(style.color)
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(5.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = PlateCalculator.formatPreciseWeight(stack.plateKg),
                                            style = TabularNumericStyle.copy(
                                                fontSize = if (stack.plateKg >= 10.0) 10.sp else 8.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = style.textColor
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ObsidianColors.TextMuted.copy(alpha = 0.55f))
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            result.platesPerSide.forEach { stack ->
                                val style = plateVisualStyle(stack.plateKg)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ObsidianColors.Background.copy(alpha = 0.75f),
                                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(CircleShape)
                                                .background(style.color)
                                        )
                                        Text(
                                            text = "${stack.countPerSide} × ${PlateCalculator.formatPreciseWeight(stack.plateKg)} kg",
                                            style = TabularNumericStyle.copy(
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianColors.TextPrimary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        if (result.remainderTotalKg >= 0.01) {
                            Text(
                                text = "Charge exacte non atteignable • manque ${PlateCalculator.formatPreciseWeight(result.remainderTotalKg)} kg au total (plus petit disque : 1,25 kg/côté)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.WarningLight
                            )
                        }
                    }
                }
            }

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
                    contentColor = Color.White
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
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PlateAdjustButton(
    label: String,
    accent: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (accent) ObsidianColors.PrimaryContainer else ObsidianColors.Background.copy(alpha = 0.7f),
        border = BorderStroke(
            1.dp,
            if (accent) ObsidianColors.Primary.copy(alpha = 0.5f) else ObsidianColors.OutlineSubtle
        ),
        modifier = Modifier
            .height(44.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = TabularNumericStyle.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (accent) ObsidianColors.PrimaryLight else ObsidianColors.TextPrimary
                )
            )
        }
    }
}

private data class PlateVisualStyle(
    val color: Color,
    val textColor: Color,
    val width: Dp,
    val height: Dp
)

private fun plateVisualStyle(plateKg: Double): PlateVisualStyle = when {
    plateKg >= 24.5 -> PlateVisualStyle(Color(0xFFDC2626), Color.White, 28.dp, 62.dp)
    plateKg >= 19.5 -> PlateVisualStyle(Color(0xFF2563EB), Color.White, 26.dp, 58.dp)
    plateKg >= 14.5 -> PlateVisualStyle(Color(0xFFEAB308), Color(0xFF111827), 24.dp, 52.dp)
    plateKg >= 9.5 -> PlateVisualStyle(Color(0xFF16A34A), Color.White, 22.dp, 46.dp)
    plateKg >= 4.5 -> PlateVisualStyle(Color(0xFFE2E8F0), Color(0xFF0F172A), 20.dp, 38.dp)
    plateKg >= 2.0 -> PlateVisualStyle(Color(0xFFF97316), Color.White, 22.dp, 32.dp)
    else -> PlateVisualStyle(Color(0xFF94A3B8), Color(0xFF0F172A), 24.dp, 26.dp)
}
