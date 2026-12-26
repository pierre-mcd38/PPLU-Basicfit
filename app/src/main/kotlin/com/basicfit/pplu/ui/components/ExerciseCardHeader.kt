package com.basicfit.pplu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
internal fun ExerciseCardHeader(
    posIdx: Int,
    variantName: String,
    muscle: String,
    currentBeatsPr: Boolean,
    isCompleted: Boolean,
    isCollapsed: Boolean,
    isOrderLocked: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    haptics: HapticFeedback,
    onToggleCollapse: () -> Unit,
    onMoveOrder: (Int) -> Unit
) {
    val badgeBg = if (isCompleted) ObsidianColors.SuccessContainer else ObsidianColors.PrimaryContainer
    val badgeBorder = if (isCompleted) {
        ObsidianColors.Success.copy(alpha = 0.6f)
    } else {
        ObsidianColors.Primary.copy(alpha = 0.45f)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .semantics { role = Role.Button }
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleCollapse()
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeBg)
                        .border(1.dp, badgeBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Exercice terminé",
                            tint = ObsidianColors.SuccessLight,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = "${posIdx + 1}",
                            style = TabularNumericStyle.copy(
                                color = ObsidianColors.PrimaryLight,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = variantName,
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianColors.TextPrimary,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = if (isCollapsed) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    AnimatedVisibility(
                        visible = currentBeatsPr,
                        enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                        exit = scaleOut() + fadeOut()
                    ) {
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
                                    contentDescription = "Record personnel",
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
            }

            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleCollapse()
                },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                    contentDescription = if (isCollapsed) "Déplier l'exercice" else "Replier l'exercice",
                    tint = if (isCompleted) ObsidianColors.SuccessLight else ObsidianColors.TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = muscle,
                style = MaterialTheme.typography.labelMedium,
                color = ObsidianColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 42.dp, end = 8.dp)
            )

            if (!isCollapsed) {
                ExerciseOrderControls(
                    isOrderLocked = isOrderLocked,
                    canMoveUp = canMoveUp,
                    canMoveDown = canMoveDown,
                    haptics = haptics,
                    onMoveOrder = onMoveOrder
                )
            }
        }
    }
}

@Composable
private fun ExerciseOrderControls(
    isOrderLocked: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    haptics: HapticFeedback,
    onMoveOrder: (Int) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (isOrderLocked) {
            Surface(
                modifier = Modifier.size(34.dp),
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
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onMoveOrder(-1)
                },
                enabled = canMoveUp,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "Monter l'exercice",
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
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "Descendre l'exercice",
                    tint = if (canMoveDown) ObsidianColors.TextSecondary else ObsidianColors.TextMuted.copy(alpha = 0.35f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun ExerciseVariantSelector(
    variants: List<ExerciseVariant>,
    selectedVariantIdx: Int,
    variantHasHistory: List<Boolean>,
    focusManager: FocusManager,
    haptics: HapticFeedback,
    onSelectVariant: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianColors.SurfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        variants.forEachIndexed { vIdx, variant ->
            val selected = vIdx == selectedVariantIdx
            val hasHistory = variantHasHistory.getOrNull(vIdx) == true
            val bg by animateColorAsState(
                targetValue = if (selected) ObsidianColors.SurfaceHighest else Color.Transparent,
                label = "variantTabBg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(bg)
                    .then(
                        if (selected) {
                            Modifier.border(1.dp, ObsidianColors.OutlineSubtle, RoundedCornerShape(9.dp))
                        } else {
                            Modifier
                        }
                    )
                    .semantics {
                        role = Role.Tab
                        this.selected = selected
                    }
                    .clickable {
                        focusManager.clearFocus()
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelectVariant(vIdx)
                    }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = variant.displayTabLabel(vIdx),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) ObsidianColors.TextPrimary else ObsidianColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasHistory) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) ObsidianColors.PrimaryLight
                                    else ObsidianColors.PrimaryLight.copy(alpha = 0.65f)
                                )
                        )
                    }
                }
            }
        }
    }
}
