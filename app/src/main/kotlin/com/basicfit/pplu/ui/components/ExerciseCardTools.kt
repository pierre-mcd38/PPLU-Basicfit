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
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val isSetsDeload = deloadConfig.enabled && deloadConfig.mode == DeloadMode.SETS_MINUS_1 && activeNumSets < exercise.numSets
        SpecTagChip(
            text = if (isSetsDeload) "${activeNumSets}×${exercise.repMin}-${exercise.repMax} (Deload)" else exercise.sets,
            color = if (isSetsDeload) ObsidianColors.WarningLight else ObsidianColors.TextPrimary,
            containerColor = if (isSetsDeload) ObsidianColors.WarningContainer else ObsidianColors.SurfaceVariant
        )
        SpecTagChip(text = exercise.rir, color = ObsidianColors.TextSecondary, containerColor = ObsidianColors.SurfaceVariant)

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ObsidianColors.PrimaryContainer,
            border = BorderStroke(1.dp, ObsidianColors.Primary.copy(alpha = 0.45f)),
            modifier = Modifier.clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onStartRestTimer(exercise.effectiveRestSec(variant))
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
                    text = "Repos ${exercise.effectiveRest(variant)}",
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

        if (isPlateCompatible) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianColors.InfoContainer,
                border = BorderStroke(1.dp, ObsidianColors.Info.copy(alpha = 0.45f)),
                modifier = Modifier.clickable {
                    focusManager.clearFocus()
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenPlateCalculator()
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = ObsidianColors.InfoLight,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Disques",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianColors.InfoLight,
                        fontWeight = FontWeight.Bold
                    )
                }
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
                                focusManager.clearFocus()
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
                text = grip,
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.InfoLight,
                fontWeight = FontWeight.Medium
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggleBioExpanded)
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
}
