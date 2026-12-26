package com.basicfit.pplu.ui.system

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WeeklyMuscleVolume
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
internal fun SystemWeeklyVolumeSection(
    weeklyVolume: List<WeeklyMuscleVolume>,
    activeProgram: TrainingProgram = TrainingProgram.PPL_U
) {
    SystemSectionCard(
        title = "Volume Hebdomadaire Scientifique",
        badge = "7j • ${activeProgram.shortBadge}",
        badgeColor = ObsidianColors.PrimaryLight,
        badgeBg = ObsidianColors.PrimaryContainer
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            weeklyVolume.forEach { vol ->
                val ratio = (vol.actualSets.toFloat() / vol.targetSets.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val barColor = when {
                    vol.actualSets >= vol.targetSets -> ObsidianColors.Success
                    vol.actualSets > 0 -> ObsidianColors.Primary
                    else -> ObsidianColors.TextMuted.copy(alpha = 0.45f)
                }
                val countColor = when {
                    vol.actualSets >= vol.targetSets -> ObsidianColors.SuccessLight
                    vol.actualSets > 0 -> ObsidianColors.PrimaryLight
                    else -> ObsidianColors.TextSecondary
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = vol.muscle,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianColors.TextPrimary,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Text(
                            text = "${vol.actualSets} / ${vol.targetSets} séries",
                            style = TabularNumericStyle.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = countColor
                            )
                        )
                    }
                    LinearProgressIndicator(
                        progress = { ratio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = barColor,
                        trackColor = ObsidianColors.SurfaceHighest,
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = vol.targetLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
internal fun SystemBiomechanicsSection() {
    SystemSectionCard(
        title = "Principes d'Hypertrophie",
        badge = "Science-Based",
        badgeColor = ObsidianColors.TextSecondary,
        badgeBg = ObsidianColors.SurfaceVariant
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PpluProgram.biomechanicsRules.forEach { rule ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianColors.SurfaceVariant.copy(alpha = 0.6f))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = ObsidianColors.PrimaryLight,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = rule.title,
                            style = MaterialTheme.typography.labelMedium,
                            color = ObsidianColors.TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = rule.desc,
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
