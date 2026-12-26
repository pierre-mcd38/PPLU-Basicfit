package com.basicfit.pplu.ui.workout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.ui.components.TouchTargetBox
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
internal fun WorkoutHeroCard(
    workout: WorkoutPlan,
    order: List<Int>,
    state: WorkoutUiState,
    onResetOrder: () -> Unit,
    onOpenDeloadDialog: () -> Unit,
    onChangeDeloadMode: (DeloadMode) -> Unit,
    onDisableDeload: () -> Unit,
    onResetDurationClick: () -> Unit,
    onJumpToExercise: (Int) -> Unit
) {
    val wIdx = state.activeWorkoutIdx
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ObsidianColors.Surface,
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = workout.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ObsidianColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = workout.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (state.isCustomOrder) {
                        TouchTargetBox(
                            contentDescription = "Rétablir l'ordre initial des exercices",
                            onClick = onResetOrder
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ObsidianColors.SurfaceVariant,
                                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        tint = ObsidianColors.TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Ordre initial",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (!state.deloadConfig.enabled) {
                        TouchTargetBox(
                            contentDescription = "Activer la semaine Deload",
                            onClick = onOpenDeloadDialog
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ObsidianColors.SurfaceVariant,
                                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PauseCircleOutline,
                                        contentDescription = null,
                                        tint = ObsidianColors.WarningLight,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Deload",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianColors.WarningLight,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (state.deloadConfig.enabled) {
                DeloadActiveBanner(
                    deloadConfig = state.deloadConfig,
                    deloadCompletion = state.deloadCompletion,
                    onChangeMode = onChangeDeloadMode,
                    onDisable = onDisableDeload
                )
            }

            val progressUi = buildSessionProgressUiModel(
                stats = state.sessionStats,
                hasSessionStarted = state.archivePreview.filledExercises > 0
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = progressUi.label,
                        style = TabularNumericStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (progressUi.tier) {
                                ProgressMomentumTier.COMPLETE -> ObsidianColors.SuccessLight
                                ProgressMomentumTier.FINAL_STRETCH -> ObsidianColors.PrimaryLight
                                else -> ObsidianColors.TextPrimary
                            }
                        )
                    )

                    state.sessionStats.elapsedMin?.let { elapsed ->
                        TouchTargetBox(
                            contentDescription = "Durée de la séance : $elapsed minutes, appuyer pour réinitialiser",
                            onClick = onResetDurationClick
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = ObsidianColors.SurfaceVariant,
                                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = ObsidianColors.TextSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "$elapsed min",
                                        style = TabularNumericStyle.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ObsidianColors.TextPrimary
                                        )
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.RestartAlt,
                                        contentDescription = null,
                                        tint = ObsidianColors.TextMuted,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val animatedProgress by animateFloatAsState(
                    targetValue = progressUi.visualFraction,
                    animationSpec = tween(350),
                    label = "sessionProgress"
                )
                val animatedProgressColor by animateColorAsState(
                    targetValue = when (progressUi.tier) {
                        ProgressMomentumTier.COMPLETE -> ObsidianColors.Success
                        ProgressMomentumTier.FINAL_STRETCH -> ObsidianColors.PrimaryLight
                        else -> ObsidianColors.Primary
                    },
                    label = "sessionProgressColor"
                )
                val barHeight = if (
                    progressUi.tier == ProgressMomentumTier.FINAL_STRETCH ||
                    progressUi.tier == ProgressMomentumTier.COMPLETE
                ) {
                    8.dp
                } else {
                    7.dp
                }
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth().height(barHeight).clip(RoundedCornerShape(999.dp)),
                    color = animatedProgressColor,
                    trackColor = ObsidianColors.SurfaceHighest,
                    strokeCap = StrokeCap.Round
                )

                AnimatedVisibility(
                    visible = progressUi.momentumHint != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    val hintColor = when (progressUi.tier) {
                        ProgressMomentumTier.COMPLETE -> ObsidianColors.SuccessLight
                        ProgressMomentumTier.FINAL_STRETCH -> ObsidianColors.PrimaryLight
                        else -> ObsidianColors.TextSecondary
                    }
                    val hintBg = when (progressUi.tier) {
                        ProgressMomentumTier.COMPLETE -> ObsidianColors.SuccessContainer.copy(alpha = 0.7f)
                        ProgressMomentumTier.FINAL_STRETCH -> ObsidianColors.PrimaryContainer.copy(alpha = 0.7f)
                        else -> ObsidianColors.SurfaceVariant.copy(alpha = 0.7f)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = hintBg
                    ) {
                        Text(
                            text = progressUi.momentumHint.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = hintColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                WorkoutQuickJumpBar(wIdx, order, state.snapshot, state.deloadConfig, onJumpToExercise)
            }
        }
    }
}

@Composable
private fun WorkoutQuickJumpBar(
    workoutIdx: Int,
    order: List<Int>,
    snapshot: BackupSnapshot,
    deloadConfig: DeloadConfig,
    onJumpToExercise: (Int) -> Unit
) {
    val items = buildQuickJumpItems(workoutIdx, order, snapshot, deloadConfig)
    if (items.isEmpty()) return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEach { item ->
            val targetBg = when (item.status) {
                QuickJumpStatus.COMPLETED -> ObsidianColors.SuccessContainer
                QuickJumpStatus.IN_PROGRESS -> ObsidianColors.PrimaryContainer
                QuickJumpStatus.IDLE -> ObsidianColors.SurfaceVariant.copy(alpha = 0.7f)
            }
            val targetBorder = when (item.status) {
                QuickJumpStatus.COMPLETED -> ObsidianColors.Success.copy(alpha = 0.55f)
                QuickJumpStatus.IN_PROGRESS -> ObsidianColors.Primary.copy(alpha = 0.55f)
                QuickJumpStatus.IDLE -> ObsidianColors.OutlineSubtle
            }
            val targetContent = when (item.status) {
                QuickJumpStatus.COMPLETED -> ObsidianColors.SuccessLight
                QuickJumpStatus.IN_PROGRESS -> ObsidianColors.PrimaryLight
                QuickJumpStatus.IDLE -> ObsidianColors.TextSecondary
            }
            val bg by animateColorAsState(targetBg, label = "qjBg")
            val border by animateColorAsState(targetBorder, label = "qjBorder")
            val contentColor by animateColorAsState(targetContent, label = "qjContent")
            val popScale = remember(item.origIdx) { Animatable(1f) }
            var prevDone by remember(item.origIdx) { mutableStateOf(item.status == QuickJumpStatus.COMPLETED) }
            LaunchedEffect(item.status) {
                val nowDone = item.status == QuickJumpStatus.COMPLETED
                if (nowDone && !prevDone) {
                    popScale.animateTo(1.14f, tween(110))
                    popScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                }
                prevDone = nowDone
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = item.contentDescription
                    }
                    .clickable { onJumpToExercise(item.posIdx) },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = bg,
                    border = BorderStroke(1.dp, border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                        .height(34.dp)
                        .graphicsLayer { scaleX = popScale.value; scaleY = popScale.value }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        AnimatedContent(
                            targetState = item.status == QuickJumpStatus.COMPLETED,
                            transitionSpec = { (scaleIn() + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                            label = "qjIcon"
                        ) { completed ->
                            if (completed) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                            } else {
                                Text(
                                    text = "${item.posIdx + 1}",
                                    style = TabularNumericStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = contentColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeloadActiveBanner(
    deloadConfig: DeloadConfig,
    deloadCompletion: DeloadCompletionStatus,
    onChangeMode: (DeloadMode) -> Unit,
    onDisable: () -> Unit
) {
    val model = buildDeloadBannerUiModel(deloadConfig, deloadCompletion)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.WarningContainer,
        border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PauseCircleOutline,
                        contentDescription = null,
                        tint = ObsidianColors.WarningLight,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = model.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = ObsidianColors.WarningLight,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (model.showQuickDisable) {
                    TouchTargetBox(
                        contentDescription = "Terminer la semaine Deload",
                        onClick = onDisable
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.Warning.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "Terminer",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.WarningLight,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            if (model.showExitSuggestion && model.exitBannerText != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianColors.SuccessContainer.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Cycle Deload terminé (${model.exitReasonLabel}), reprendre en mode normal"
                        }
                        .clickable(onClick = onDisable)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = model.exitBannerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.SuccessLight,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.Success.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = "Terminer",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.SuccessLight,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    DeloadMode.LOAD_MINUS_15 to "-15 % charge",
                    DeloadMode.SETS_MINUS_1 to "-1 série"
                ).forEach { (mode, label) ->
                    val selected = deloadConfig.mode == mode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) ObsidianColors.Warning else ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.dp,
                            if (selected) ObsidianColors.WarningLight else ObsidianColors.OutlineSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .semantics { role = Role.RadioButton }
                            .clickable { onChangeMode(mode) }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) ObsidianColors.Background else ObsidianColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
