package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.model.ArchivedSessionDetail
import com.basicfit.pplu.domain.model.ArchivedSessionExerciseDetail
import com.basicfit.pplu.domain.model.SessionMuscleBreakdown
import com.basicfit.pplu.ui.components.feelingAccentColor
import com.basicfit.pplu.ui.components.feelingContainerColor
import com.basicfit.pplu.ui.components.feelingLabel
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SessionDetailBottomSheet(
    detail: ArchivedSessionDetail,
    onShareRecapClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val log = detail.log

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianColors.Surface,
        contentColor = ObsidianColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianColors.PrimaryContainer
                ) {
                    Text(
                        text = detail.workoutShortTab,
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianColors.PrimaryLight,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.workoutTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianColors.TextPrimary,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = log.dateLabel,
                        style = TabularNumericStyle.copy(
                            fontSize = 12.5.sp,
                            color = ObsidianColors.TextSecondary
                        )
                    )
                }
                if (log.isDeload) {
                    DetailTagPill(
                        text = "Deload",
                        textColor = ObsidianColors.WarningLight,
                        bgColor = ObsidianColors.WarningContainer
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailKpiCard(
                        label = "Durée",
                        value = log.durationMin?.let { "$it min" } ?: "—",
                        accent = ObsidianColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    DetailKpiCard(
                        label = "Tonnage",
                        value = MetricFormatters.formatTonnage(log.totalVolumeKg),
                        accent = ObsidianColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailKpiCard(
                        label = "Séries",
                        value = "${log.completedSets}/${log.totalSets}",
                        accent = ObsidianColors.PrimaryLight,
                        modifier = Modifier.weight(1f)
                    )
                    DetailKpiCard(
                        label = "Records",
                        value = if (log.prCount > 0) "+${log.prCount} PR" else "0 PR",
                        accent = if (log.prCount > 0) ObsidianColors.SuccessLight else ObsidianColors.TextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (detail.prHighlights.isNotEmpty()) {
                    item(key = "detail-prs") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Records battus",
                                style = MaterialTheme.typography.labelMedium,
                                color = ObsidianColors.SuccessLight,
                                fontWeight = FontWeight.ExtraBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                detail.prHighlights.forEach { pr ->
                                    DetailTagPill(
                                        text = "${pr.exerciseName} • ${pr.bestSetLabel}",
                                        textColor = ObsidianColors.SuccessLight,
                                        bgColor = ObsidianColors.SuccessContainer
                                    )
                                }
                            }
                        }
                    }
                }

                if (detail.muscleBreakdown.isNotEmpty()) {
                    item(key = "detail-muscles") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Répartition musculaire",
                                style = MaterialTheme.typography.labelMedium,
                                color = ObsidianColors.TextSecondary,
                                fontWeight = FontWeight.ExtraBold
                            )
                            detail.muscleBreakdown.forEach { group ->
                                MuscleBreakdownRow(group = group)
                            }
                        }
                    }
                }

                item(key = "detail-ex-header") {
                    Text(
                        text = "Exercices & séries réalisés",
                        style = MaterialTheme.typography.labelMedium,
                        color = ObsidianColors.TextSecondary,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (detail.exercises.isEmpty()) {
                    item(key = "detail-ex-empty") {
                        Text(
                            text = "Détail des séries indisponible dans l'historique pour cette date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianColors.TextMuted
                        )
                    }
                } else {
                    items(
                        items = detail.exercises,
                        key = { "${it.exerciseOrigIdx}_${it.variantIdx}" }
                    ) { ex ->
                        SessionExerciseDetailCard(ex = ex)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.75f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                ) {
                    Text("Fermer", color = ObsidianColors.TextSecondary, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onShareRecapClick,
                    modifier = Modifier.weight(1.25f).height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ObsidianColors.Primary,
                        contentColor = ObsidianColors.OnAccent
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Partager en Story", fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MuscleBreakdownRow(group: SessionMuscleBreakdown) {
    val ratio = (group.setsCount.toFloat() / group.weeklyTargetSets.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = group.muscle,
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianColors.TextPrimary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Text(
                text = "${group.setsCount} séries (cible ${group.weeklyTargetSets}/sem.)",
                style = TabularNumericStyle.copy(
                    fontSize = 11.5.sp,
                    color = ObsidianColors.PrimaryLight,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = ObsidianColors.Primary,
            trackColor = ObsidianColors.SurfaceHighest,
            strokeCap = StrokeCap.Round
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionExerciseDetailCard(ex: ArchivedSessionExerciseDetail) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = ex.variantName,
                    style = MaterialTheme.typography.labelLarge,
                    color = ObsidianColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (ex.variantIdx > 0) {
                    DetailTagPill(
                        text = "V${ex.variantIdx}",
                        textColor = ObsidianColors.PrimaryLight,
                        bgColor = ObsidianColors.PrimaryContainer
                    )
                }
                ex.pulleyRatio?.let { ratio ->
                    DetailTagPill(
                        text = "$ratio:1",
                        textColor = ObsidianColors.TextSecondary,
                        bgColor = ObsidianColors.Background.copy(alpha = 0.6f)
                    )
                }
                ex.feeling?.let { feeling ->
                    DetailTagPill(
                        text = feelingLabel(feeling),
                        textColor = feelingAccentColor(feeling),
                        bgColor = feelingContainerColor(feeling)
                    )
                }
                if (ex.isDeload) {
                    DetailTagPill(
                        text = "Deload",
                        textColor = ObsidianColors.WarningLight,
                        bgColor = ObsidianColors.WarningContainer
                    )
                }
                ex.prLabel?.let { pr ->
                    DetailTagPill(
                        text = "PR $pr",
                        textColor = ObsidianColors.SuccessLight,
                        bgColor = ObsidianColors.SuccessContainer
                    )
                }
            }
            Text(
                text = ex.muscle,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextMuted
            )
            Text(
                text = PulleyCalculator.formatSetsSummary(ex.sets),
                style = TabularNumericStyle.copy(
                    fontSize = 12.sp,
                    color = ObsidianColors.TextSecondary
                )
            )
            if (ex.note.isNotBlank()) {
                Text(
                    text = "Note : ${ex.note}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun DetailKpiCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextSecondary
            )
            Text(
                text = value,
                style = TabularNumericStyle.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun DetailTagPill(
    text: String,
    textColor: Color,
    bgColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
