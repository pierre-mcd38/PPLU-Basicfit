package com.basicfit.pplu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.StagnationStatus
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseCoachingSection(
    normRecord: ExerciseRecord,
    selectedVariantIdx: Int,
    isPulley: Boolean,
    curRatio: Int,
    lastRatio: Int,
    isConverted: Boolean,
    lastSummary: String,
    convertedSummary: String,
    hasCurData: Boolean,
    deloadConfig: DeloadConfig,
    stagnationStatus: StagnationStatus,
    progAdvice: ProgressionAdvice?,
    focusManager: FocusManager,
    haptics: HapticFeedback,
    onPrefillSets: () -> Unit,
    onOpenHistory: () -> Unit,
    onRequestClearSets: () -> Unit,
    onEnableDeload: () -> Unit,
    onApplyProgressionTarget: () -> Unit
) {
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
                val feelingTag = normRecord.lastFeeling?.let { " • ${feelingLabel(it)}" }.orEmpty()
                Text(
                    text = "Dernière (${normRecord.lastDate ?: "Arch."}$ratioTag$feelingTag) : $lastSummary",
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
                            focusManager.clearFocus()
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
                            focusManager.clearFocus()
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
                            focusManager.clearFocus()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onRequestClearSets()
                        }
                    )
                }
            }

            if (!deloadConfig.enabled && stagnationStatus.isStagnating) {
                StagnationBanner(
                    plateauSessions = stagnationStatus.plateauSessions,
                    focusManager = focusManager,
                    haptics = haptics,
                    onEnableDeload = onEnableDeload
                )
            }

            if (progAdvice != null) {
                ProgressionAdviceBanner(
                    advice = progAdvice,
                    focusManager = focusManager,
                    haptics = haptics,
                    onApplyProgressionTarget = onApplyProgressionTarget
                )
            }
        }
    }
}

@Composable
private fun StagnationBanner(
    plateauSessions: Int,
    focusManager: FocusManager,
    haptics: HapticFeedback,
    onEnableDeload: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianColors.DangerContainer,
        border = BorderStroke(1.dp, ObsidianColors.Danger.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = ObsidianColors.Danger,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Stagnation ($plateauSessions séances sans progression)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = ObsidianColors.Danger
                ),
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianColors.Danger.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, ObsidianColors.Danger.copy(alpha = 0.45f)),
                modifier = Modifier.clickable {
                    focusManager.clearFocus()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEnableDeload()
                }
            ) {
                Text(
                    text = "Deload",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.Danger,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ProgressionAdviceBanner(
    advice: ProgressionAdvice,
    focusManager: FocusManager,
    haptics: HapticFeedback,
    onApplyProgressionTarget: () -> Unit
) {
    val adviceColor = when (advice) {
        is ProgressionAdvice.UpWeight -> ObsidianColors.WarningLight
        is ProgressionAdvice.UpReps -> ObsidianColors.SuccessLight
        is ProgressionAdvice.Maintain -> ObsidianColors.InfoLight
        is ProgressionAdvice.Deload -> ObsidianColors.WarningLight
    }
    val adviceBg = when (advice) {
        is ProgressionAdvice.UpWeight -> ObsidianColors.WarningContainer
        is ProgressionAdvice.UpReps -> ObsidianColors.SuccessContainer
        is ProgressionAdvice.Maintain -> ObsidianColors.InfoContainer
        is ProgressionAdvice.Deload -> ObsidianColors.WarningContainer
    }
    val adviceIcon = when (advice) {
        is ProgressionAdvice.UpWeight -> Icons.AutoMirrored.Rounded.TrendingUp
        is ProgressionAdvice.UpReps -> Icons.Rounded.TrackChanges
        is ProgressionAdvice.Maintain -> Icons.Rounded.Shield
        is ProgressionAdvice.Deload -> Icons.Rounded.PauseCircleOutline
    }
    val adviceText = when (advice) {
        is ProgressionAdvice.UpWeight -> advice.text
        is ProgressionAdvice.UpReps -> advice.text
        is ProgressionAdvice.Maintain -> advice.text
        is ProgressionAdvice.Deload -> advice.text
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = adviceBg,
        border = BorderStroke(1.dp, adviceColor.copy(alpha = 0.35f)),
        modifier = Modifier.clickable {
            focusManager.clearFocus()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            onApplyProgressionTarget()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = adviceIcon,
                contentDescription = null,
                tint = adviceColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = adviceText,
                style = TabularNumericStyle.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = adviceColor
                ),
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = adviceColor.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, adviceColor.copy(alpha = 0.4f))
            ) {
                Text(
                    text = "Appliquer",
                    style = MaterialTheme.typography.labelSmall,
                    color = adviceColor,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
internal fun EffortFeelingRow(
    selected: EffortFeeling?,
    onSelect: (EffortFeeling) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Ressenti",
            style = MaterialTheme.typography.labelSmall,
            color = ObsidianColors.TextMuted,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 2.dp)
        )
        EffortFeeling.entries.forEach { feeling ->
            val isSelected = selected == feeling
            val accent = feelingAccentColor(feeling)
            val bg = if (isSelected) feelingContainerColor(feeling) else ObsidianColors.SurfaceVariant.copy(alpha = 0.55f)
            val border = if (isSelected) accent.copy(alpha = 0.6f) else ObsidianColors.OutlineSubtle
            val textColor = if (isSelected) accent else ObsidianColors.TextSecondary

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = bg,
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSelect(feeling) }
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = feelingLabel(feeling),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

internal fun feelingLabel(feeling: EffortFeeling): String = when (feeling) {
    EffortFeeling.EASY -> "Facile"
    EffortFeeling.TARGET -> "Cible"
    EffortFeeling.FAILURE -> "Échec"
}

internal fun feelingAccentColor(feeling: EffortFeeling): Color = when (feeling) {
    EffortFeeling.EASY -> ObsidianColors.SuccessLight
    EffortFeeling.TARGET -> ObsidianColors.InfoLight
    EffortFeeling.FAILURE -> ObsidianColors.Danger
}

internal fun feelingContainerColor(feeling: EffortFeeling): Color = when (feeling) {
    EffortFeeling.EASY -> ObsidianColors.SuccessContainer
    EffortFeeling.TARGET -> ObsidianColors.InfoContainer
    EffortFeeling.FAILURE -> ObsidianColors.DangerContainer
}
