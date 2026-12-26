package com.basicfit.pplu.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.platform.timer.RestTimerService
import com.basicfit.pplu.platform.timer.RestTimerState
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@Composable
fun FloatingTimerBar(
    timerState: RestTimerState,
    onStartPreset: (Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onAdjust: (Int) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val isActive = timerState.isRunning || timerState.isPaused
    var presetsExpanded by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            timerState.isRunning -> ObsidianColors.Primary.copy(alpha = 0.7f)
            timerState.isPaused -> ObsidianColors.Warning.copy(alpha = 0.7f)
            else -> ObsidianColors.OutlineSubtle
        },
        label = "timerPillBorder"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianColors.Surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TimerProgressTrack(timerState = timerState, isActive = isActive)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics {
                            role = Role.Button
                            contentDescription = if (presetsExpanded) {
                                "Masquer les raccourcis du chronomètre"
                            } else {
                                "Afficher les raccourcis du chronomètre"
                            }
                        }
                        .clickable { presetsExpanded = !presetsExpanded }
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    timerState.isRunning -> ObsidianColors.PrimaryContainer
                                    timerState.isPaused -> ObsidianColors.WarningContainer
                                    else -> ObsidianColors.SurfaceVariant
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = when {
                                timerState.isRunning -> ObsidianColors.PrimaryLight
                                timerState.isPaused -> ObsidianColors.WarningLight
                                else -> ObsidianColors.TextSecondary
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isActive) RestTimerService.formatMMSS(timerState.remainingSec) else "00:00",
                            style = TabularNumericStyle.copy(
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ObsidianColors.TextPrimary
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = when {
                                timerState.isRunning -> "Repos actif"
                                timerState.isPaused -> "Repos en pause"
                                else -> "Chrono repos"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.TextSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    SmallTimerControlPill(
                        label = "-15s",
                        contentDescription = "Retirer 15 secondes au repos"
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAdjust(-15)
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .semantics { role = Role.Button }
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTogglePlayPause()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (timerState.isRunning) ObsidianColors.Warning else ObsidianColors.Primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (timerState.isRunning) "Mettre en pause" else "Démarrer le repos",
                                tint = ObsidianColors.OnAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    SmallTimerControlPill(
                        label = "+15s",
                        contentDescription = "Ajouter 15 secondes au repos"
                    ) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAdjust(15)
                    }

                    if (isActive) {
                        TimerIconCircleButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Arrêter le repos",
                            bgColor = ObsidianColors.DangerContainer,
                            tint = ObsidianColors.Danger,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStop()
                            }
                        )
                    } else {
                        TimerIconCircleButton(
                            icon = if (presetsExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = if (presetsExpanded) "Masquer raccourcis" else "Afficher raccourcis",
                            bgColor = ObsidianColors.SurfaceVariant,
                            tint = ObsidianColors.TextSecondary,
                            onClick = { presetsExpanded = !presetsExpanded }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = presetsExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "1m30" to 90,
                        "2m00" to 120,
                        "2m30" to 150,
                        "3m00" to 180
                    ).forEach { (label, secs) ->
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Lancer un repos de $label"
                                }
                                .clickable {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onStartPreset(secs)
                                    presetsExpanded = false
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianColors.SurfaceVariant,
                            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = TabularNumericStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianColors.PrimaryLight
                                    )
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
private fun TimerProgressTrack(
    timerState: RestTimerState,
    isActive: Boolean
) {
    if (isActive && timerState.totalSec > 0) {
        val progress = ((timerState.totalSec - timerState.remainingSec).toFloat() / timerState.totalSec.toFloat())
            .coerceIn(0f, 1f)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (timerState.isPaused) ObsidianColors.Warning else ObsidianColors.Primary,
            trackColor = ObsidianColors.SurfaceHighest,
            strokeCap = StrokeCap.Round
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ObsidianColors.SurfaceHighest.copy(alpha = 0.45f))
        )
    }
}

@Composable
private fun TimerIconCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    bgColor: androidx.compose.ui.graphics.Color,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics { role = Role.Button }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SmallTimerControlPill(
    label: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ObsidianColors.SurfaceVariant,
            border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = TabularNumericStyle.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianColors.TextPrimary
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
