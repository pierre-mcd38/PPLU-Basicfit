package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.pressScale
import com.basicfit.pplu.ui.theme.ObsidianColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SystemTrainingProgramSection(
    activeProgram: TrainingProgram,
    onSelectProgram: (TrainingProgram) -> Unit
) {
    SystemSectionCard(
        title = "Programme d'entraînement",
        badge = activeProgram.shortBadge,
        badgeColor = ObsidianColors.TextSecondary,
        badgeBg = ObsidianColors.SurfaceVariant
    ) {
        val haptics = LocalHapticFeedback.current
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TrainingProgram.entries.forEach { program ->
                val isSelected = program == activeProgram
                val workouts = PpluProgram.workoutsFor(program)
                val cardInteraction = remember(program) { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) ObsidianColors.PrimaryContainer else ObsidianColors.SurfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) ObsidianColors.Primary else ObsidianColors.OutlineSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(cardInteraction)
                        .semantics {
                            role = Role.RadioButton
                            selected = isSelected
                        }
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = LocalIndication.current
                        ) {
                            if (!isSelected) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectProgram(program)
                            }
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Programme actif",
                                        tint = ObsidianColors.PrimaryLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = program.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) ObsidianColors.PrimaryLight else ObsidianColors.TextPrimary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) ObsidianColors.Primary.copy(alpha = 0.25f) else ObsidianColors.Background.copy(alpha = 0.6f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ObsidianColors.Primary.copy(alpha = 0.55f) else ObsidianColors.OutlineSubtle
                                )
                            ) {
                                Text(
                                    text = formatProgramDaysBadge(workouts.size, isSelected),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            workouts.forEach { w ->
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (isSelected) ObsidianColors.Background.copy(alpha = 0.5f) else ObsidianColors.Background.copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                                ) {
                                    Text(
                                        text = w.shortTab,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isSelected) ObsidianColors.TextPrimary else ObsidianColors.TextSecondary,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = program.balanceSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) ObsidianColors.TextPrimary.copy(alpha = 0.85f) else ObsidianColors.TextSecondary
                        )
                    }
                }
            }
            Text(
                text = "Les charges, historiques, notes et records sont partagés automatiquement sur les exercices communs.",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextMuted
            )
        }
    }
}
