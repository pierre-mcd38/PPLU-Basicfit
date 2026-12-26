package com.basicfit.pplu.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.program.PpluProgram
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
    onJumpToExercise: (Int) -> Unit,
    onArchiveClick: () -> Unit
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

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.sessionStats.doneSets} / ${state.sessionStats.totalSets} séries (${state.sessionStats.pct} %)",
                        style = TabularNumericStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianColors.PrimaryLight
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

                LinearProgressIndicator(
                    progress = { (state.sessionStats.pct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = if (state.sessionStats.pct >= 100) ObsidianColors.Success else ObsidianColors.Primary,
                    trackColor = ObsidianColors.SurfaceHighest,
                    strokeCap = StrokeCap.Round
                )

                WorkoutQuickJumpBar(
                    workoutIdx = wIdx,
                    order = order,
                    snapshot = state.snapshot,
                    deloadConfig = state.deloadConfig,
                    onJumpToExercise = onJumpToExercise
                )
            }

            Button(
                onClick = onArchiveClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ObsidianColors.PrimaryContainer,
                    contentColor = ObsidianColors.PrimaryLight
                ),
                border = BorderStroke(1.dp, ObsidianColors.Primary.copy(alpha = 0.45f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Valider & Archiver la séance",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    val workout = PpluProgram.workoutAt(workoutIdx) ?: return
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        order.forEachIndexed { posIdx, origIdx ->
            val ex = workout.exercises[origIdx]
            val vIdx = snapshot.selectedVariants["${workoutIdx}_$origIdx"] ?: 0
            val rec = SetValidationEngine.normalizeRecord(
                snapshot.recordFor(workoutIdx, origIdx, vIdx),
                ex.numSets
            )
            val activeSets = SetValidationEngine.effectiveNumSets(ex, deloadConfig)
            val doneSets = rec.currentSets.take(activeSets).count { it.done }
            val hasData = SetValidationEngine.hasAnyCurrentSetData(rec.currentSets.take(activeSets))
            val isCompleted = activeSets > 0 && doneSets >= activeSets
            val isInProgress = !isCompleted && (doneSets > 0 || hasData)

            val bg = when {
                isCompleted -> ObsidianColors.SuccessContainer
                isInProgress -> ObsidianColors.PrimaryContainer
                else -> ObsidianColors.SurfaceVariant.copy(alpha = 0.7f)
            }
            val border = when {
                isCompleted -> ObsidianColors.Success.copy(alpha = 0.55f)
                isInProgress -> ObsidianColors.Primary.copy(alpha = 0.55f)
                else -> ObsidianColors.OutlineSubtle
            }
            val contentColor = when {
                isCompleted -> ObsidianColors.SuccessLight
                isInProgress -> ObsidianColors.PrimaryLight
                else -> ObsidianColors.TextSecondary
            }
            val desc = when {
                isCompleted -> "Aller à l'exercice ${posIdx + 1}, terminé"
                isInProgress -> "Aller à l'exercice ${posIdx + 1}, en cours ($doneSets sur $activeSets séries)"
                else -> "Aller à l'exercice ${posIdx + 1}"
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .semantics {
                        role = Role.Button
                        contentDescription = desc
                    }
                    .clickable { onJumpToExercise(posIdx) },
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
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isCompleted) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Text(
                                text = "${posIdx + 1}",
                                style = TabularNumericStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = contentColor
                                )
                            )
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
                    val deloadTitle = if (!deloadCompletion.shouldSuggestExit && deloadConfig.activatedAtMs != null) {
                        "Semaine Deload active • ${deloadCompletion.deloadSessionsCount}/${deloadCompletion.cycleSessionsThreshold}"
                    } else {
                        "Semaine Deload active"
                    }
                    Text(
                        text = deloadTitle,
                        style = MaterialTheme.typography.labelLarge,
                        color = ObsidianColors.WarningLight,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!deloadCompletion.shouldSuggestExit) {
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

            if (deloadCompletion.shouldSuggestExit) {
                val reason = if (deloadCompletion.deloadSessionsCount >= deloadCompletion.cycleSessionsThreshold) {
                    "${deloadCompletion.deloadSessionsCount} séances Deload"
                } else {
                    "${deloadCompletion.elapsedDays} j"
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianColors.SuccessContainer.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = "Cycle Deload terminé ($reason), reprendre en mode normal"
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
                            text = "Cycle Deload terminé ($reason) — Reprendre normal ?",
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
