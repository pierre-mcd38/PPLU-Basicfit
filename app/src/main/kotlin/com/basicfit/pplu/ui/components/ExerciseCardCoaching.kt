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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseCoachingSection(
    state: ExerciseCoachingState,
    actions: ExerciseCoachingActions,
    focusManager: FocusManager,
    haptics: HapticFeedback
) {
    val normRecord = state.normRecord
    val pulley = state.pulley
    val signals = state.signals

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val hasHistory = state.lastSummary.isNotEmpty()
            val lastHeader = formatCoachingLastHeader(
                lastDate = normRecord.lastDate,
                isPulley = pulley.isPulley,
                lastRatio = pulley.lastRatio,
                lastFeeling = normRecord.lastFeeling,
                selectedVariantIdx = state.selectedVariantIdx,
                hasHistory = hasHistory
            )
            if (hasHistory) {
                val lastChips = formatArchivedSetChips(
                    sets = normRecord.lastSets,
                    isPulley = false,
                    fromRatio = pulley.lastRatio,
                    toRatio = pulley.lastRatio
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = lastHeader,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ObsidianColors.TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    if (lastChips.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            lastChips.forEach { chip ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ObsidianColors.Background.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                                ) {
                                    Text(
                                        text = chip,
                                        style = TabularNumericStyle.copy(
                                            fontSize = 12.sp,
                                            color = ObsidianColors.TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (pulley.isConverted) {
                        val convertedChips = formatArchivedSetChips(
                            sets = normRecord.lastSets,
                            isPulley = true,
                            fromRatio = pulley.lastRatio,
                            toRatio = pulley.curRatio
                        )
                        Text(
                            text = "Équivalent ${pulley.curRatio}:1",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = ObsidianColors.TextSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        if (convertedChips.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                convertedChips.forEach { chip ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianColors.SurfaceHighest,
                                        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                                    ) {
                                        Text(
                                            text = chip,
                                            style = TabularNumericStyle.copy(
                                                fontSize = 12.sp,
                                                color = ObsidianColors.TextPrimary,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = lastHeader,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextMuted
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (state.lastSummary.isNotEmpty()) {
                    QuickActionChip(
                        icon = Icons.Rounded.Bolt,
                        label = "Pré-remplir",
                        tint = ObsidianColors.TextPrimary,
                        containerColor = ObsidianColors.SurfaceVariant,
                        onClick = {
                            focusManager.clearFocus()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            actions.onPrefillSets()
                        }
                    )
                }
                if (normRecord.history.isNotEmpty()) {
                    QuickActionChip(
                        icon = Icons.Rounded.History,
                        label = "Historique (${normRecord.history.size})",
                        tint = ObsidianColors.TextPrimary,
                        containerColor = ObsidianColors.SurfaceVariant,
                        onClick = {
                            focusManager.clearFocus()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            actions.onOpenHistory()
                        }
                    )
                }
                if (signals.hasCurData) {
                    QuickActionChip(
                        icon = Icons.Rounded.DeleteOutline,
                        label = "Vider",
                        tint = ObsidianColors.TextSecondary,
                        containerColor = ObsidianColors.SurfaceVariant,
                        onClick = {
                            focusManager.clearFocus()
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            actions.onRequestClearSets()
                        }
                    )
                }
            }

            if (!signals.deloadConfig.enabled && signals.stagnationStatus.isStagnating) {
                StagnationBanner(
                    plateauSessions = signals.stagnationStatus.plateauSessions,
                    focusManager = focusManager,
                    haptics = haptics,
                    onEnableDeload = actions.onEnableDeload
                )
            }

            signals.progAdvice?.let { advice ->
                ProgressionAdviceBanner(
                    advice = advice,
                    focusManager = focusManager,
                    haptics = haptics,
                    onApplyProgressionTarget = actions.onApplyProgressionTarget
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
                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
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
            TouchTargetBox(
                contentDescription = "Activer le mode Deload",
                onClick = {
                    focusManager.clearFocus()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onEnableDeload()
                }
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ObsidianColors.Danger.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, ObsidianColors.Danger.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "Deload",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.Danger,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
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
    val isDeloadAdvice = advice is ProgressionAdvice.Deload
    val adviceColor = if (isDeloadAdvice) ObsidianColors.WarningLight else ObsidianColors.TextPrimary
    val adviceBg = if (isDeloadAdvice) ObsidianColors.WarningContainer else ObsidianColors.SurfaceVariant
    val adviceBorder = if (isDeloadAdvice) {
        ObsidianColors.Warning.copy(alpha = 0.45f)
    } else {
        ObsidianColors.OutlineSubtle
    }
    val applyPillBg = if (isDeloadAdvice) {
        ObsidianColors.Warning.copy(alpha = 0.16f)
    } else {
        ObsidianColors.PrimaryContainer
    }
    val applyPillBorder = if (isDeloadAdvice) {
        ObsidianColors.Warning.copy(alpha = 0.45f)
    } else {
        ObsidianColors.Primary.copy(alpha = 0.45f)
    }
    val applyPillText = if (isDeloadAdvice) ObsidianColors.WarningLight else ObsidianColors.PrimaryLight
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
        border = BorderStroke(1.dp, adviceBorder),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics {
                role = Role.Button
                contentDescription = "$adviceText, appuyer pour appliquer"
            }
            .clickable {
                focusManager.clearFocus()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onApplyProgressionTarget()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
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
                color = applyPillBg,
                border = BorderStroke(1.dp, applyPillBorder)
            ) {
                Text(
                    text = "Appliquer",
                    style = MaterialTheme.typography.labelSmall,
                    color = applyPillText,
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
            val label = feelingLabel(feeling)

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = bg,
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .semantics {
                        role = Role.Button
                        this.selected = isSelected
                        contentDescription = "Ressenti $label"
                    }
                    .clickable { onSelect(feeling) }
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
