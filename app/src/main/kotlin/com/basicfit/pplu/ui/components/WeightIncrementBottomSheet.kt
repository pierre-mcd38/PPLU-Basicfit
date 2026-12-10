package com.basicfit.pplu.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeightIncrementBottomSheet(
    variant: ExerciseVariant,
    currentCustomIncrementKg: Double?,
    effectiveIncrementKg: Double,
    defaultAutoIncrementKg: Double,
    onSelectIncrement: (Double?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalHapticFeedback.current
    var customInput by remember(variant.name, currentCustomIncrementKg) {
        mutableStateOf(
            currentCustomIncrementKg?.let { PlateCalculator.formatPreciseWeight(it) }.orEmpty()
        )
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
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = ObsidianColors.InfoLight
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Palier de charge",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianColors.TextPrimary
                    )
                    Text(
                        text = variant.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                }
            }

            Text(
                text = "Utilisé par les boutons −/+ du poids et pour les recommandations du coach (actuel : ±${PlateCalculator.formatPreciseWeight(effectiveIncrementKg)} kg).",
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.TextSecondary
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val isAutoSelected = currentCustomIncrementKg == null
                IncrementPresetChip(
                    label = "Auto (±${PlateCalculator.formatPreciseWeight(defaultAutoIncrementKg)} kg)",
                    hint = "Défaut",
                    selected = isAutoSelected,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectIncrement(null)
                        onDismiss()
                    }
                )

                ProgressionEngine.WEIGHT_INCREMENT_PRESETS_KG.forEach { preset ->
                    val selected = currentCustomIncrementKg != null && abs(currentCustomIncrementKg - preset) < 0.005
                    val hint = when (preset) {
                        2.0 -> "Haltères"
                        5.0, 7.0 -> "Matrix"
                        else -> null
                    }
                    IncrementPresetChip(
                        label = "±${PlateCalculator.formatPreciseWeight(preset)} kg",
                        hint = hint,
                        selected = selected,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectIncrement(preset)
                            onDismiss()
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BasicTextField(
                    value = customInput,
                    onValueChange = { raw ->
                        val sanitized = raw.replace(',', '.')
                        if (sanitized.length <= 5) {
                            customInput = sanitized
                        }
                    },
                    singleLine = true,
                    textStyle = TabularNumericStyle.copy(
                        color = ObsidianColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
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
                        .background(ObsidianColors.SurfaceVariant)
                        .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (customInput.isEmpty()) {
                                Text(
                                    text = "Autre palier (ex. 3.5 kg)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ObsidianColors.TextMuted
                                )
                            }
                            inner()
                        }
                    }
                )

                val parsedCustom = ProgressionEngine.sanitizeWeightIncrement(
                    customInput.replace(',', '.').trim().toDoubleOrNull()
                )
                Button(
                    onClick = {
                        if (parsedCustom != null) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSelectIncrement(parsedCustom)
                            onDismiss()
                        }
                    },
                    enabled = parsedCustom != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ObsidianColors.Primary,
                        contentColor = ObsidianColors.TextPrimary
                    ),
                    modifier = Modifier.height(44.dp)
                ) {
                    Text("Valider", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun IncrementPresetChip(
    label: String,
    hint: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bg = if (selected) ObsidianColors.InfoContainer else ObsidianColors.SurfaceVariant
    val border = if (selected) ObsidianColors.Info else ObsidianColors.OutlineSubtle
    val textColor = if (selected) ObsidianColors.InfoLight else ObsidianColors.TextPrimary

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = TabularNumericStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            )
            if (hint != null) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) ObsidianColors.InfoLight.copy(alpha = 0.85f) else ObsidianColors.TextMuted
                )
            }
        }
    }
}
