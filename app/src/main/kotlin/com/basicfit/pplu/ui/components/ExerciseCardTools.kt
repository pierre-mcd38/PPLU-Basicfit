package com.basicfit.pplu.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FrontHand
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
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
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExerciseSpecChipsRow(
    exercise: ExerciseDefinition,
    variant: ExerciseVariant,
    activeNumSets: Int,
    deloadConfig: DeloadConfig,
    isPlateCompatible: Boolean,
    isPulley: Boolean,
    curRatio: Int,
    focusManager: FocusManager,
    haptics: HapticFeedback,
    onStartRestTimer: (Int) -> Unit,
    onOpenWarmup: () -> Unit,
    onOpenPlateCalculator: () -> Unit,
    onSetPulleyRatio: (Int) -> Unit
) {
    val isSetsDeload = deloadConfig.enabled && deloadConfig.mode == DeloadMode.SETS_MINUS_1 && activeNumSets < exercise.numSets
    val restLabel = exercise.effectiveRest(variant)

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            SpecTagChip(
                text = if (isSetsDeload) "${activeNumSets}×${exercise.repMin}-${exercise.repMax} (Deload)" else exercise.sets,
                color = if (isSetsDeload) ObsidianColors.WarningLight else ObsidianColors.TextPrimary,
                containerColor = if (isSetsDeload) ObsidianColors.WarningContainer else ObsidianColors.SurfaceVariant
            )
        }
        Box(modifier = Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            SpecTagChip(text = exercise.rir, color = ObsidianColors.TextSecondary, containerColor = ObsidianColors.SurfaceVariant)
        }

        TouchTargetBox(
            contentDescription = "Lancer un repos de $restLabel",
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onStartRestTimer(exercise.effectiveRestSec(variant))
            }
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianColors.PrimaryContainer,
                border = BorderStroke(1.dp, ObsidianColors.Primary.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                        text = "Repos $restLabel",
                        style = TabularNumericStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianColors.PrimaryLight
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        TouchTargetBox(
            contentDescription = "Ouvrir l'échauffement",
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onOpenWarmup()
            }
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianColors.SurfaceVariant,
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                        color = ObsidianColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        if (isPlateCompatible) {
            TouchTargetBox(
                contentDescription = "Ouvrir le calculateur de disques",
                onClick = {
                    focusManager.clearFocus()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenPlateCalculator()
                }
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianColors.SurfaceVariant,
                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = ObsidianColors.TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Disques",
                            style = MaterialTheme.typography.labelMedium,
                            color = ObsidianColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        if (isPulley) {
            PulleyRatioSelector(
                curRatio = curRatio,
                focusManager = focusManager,
                haptics = haptics,
                onSetPulleyRatio = onSetPulleyRatio
            )
        }
    }
}

@Composable
private fun PulleyRatioSelector(
    curRatio: Int,
    focusManager: FocusManager,
    haptics: HapticFeedback,
    onSetPulleyRatio: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianColors.SurfaceVariant)
            .border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Poulie",
            style = MaterialTheme.typography.labelSmall,
            color = ObsidianColors.TextSecondary,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        listOf(1, 2).forEach { ratio ->
            val active = curRatio == ratio
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .semantics {
                        role = Role.RadioButton
                        selected = active
                        contentDescription = "Ratio de poulie $ratio pour 1"
                    }
                    .clickable {
                        focusManager.clearFocus()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSetPulleyRatio(ratio)
                    }
                    .padding(horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) ObsidianColors.Primary else Color.Transparent)
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "$ratio:1",
                        style = TabularNumericStyle.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (active) ObsidianColors.OnAccent else ObsidianColors.TextSecondary
                        )
                    )
                }
            }
        }
    }
}

@Composable
internal fun ExerciseGripAndBioBlock(
    grip: String,
    bioText: String,
    bioExpanded: Boolean,
    onToggleBioExpanded: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.FrontHand,
                contentDescription = "Prise",
                tint = ObsidianColors.TextSecondary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = grip,
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.TextPrimary,
                fontWeight = FontWeight.Medium
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                role = Role.Button
                contentDescription = if (bioExpanded) "Réduire la consigne biomécanique" else "Lire la consigne biomécanique"
            }
            .clickable(onClick = onToggleBioExpanded)
            .animateContentSize()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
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
            contentDescription = null,
            tint = ObsidianColors.TextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
