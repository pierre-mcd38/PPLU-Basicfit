package com.basicfit.pplu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.HistoryPoint
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlin.math.roundToInt

internal enum class SparklineMetric {
    MAX_WEIGHT,
    ESTIMATED_1RM
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HistoryEntryRow(
    entry: HistoryEntry,
    isPulley: Boolean,
    onRestore: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
    val originShortTab = entry.workoutIdx?.let { PpluProgram.workoutAt(it)?.shortTab }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = entry.date,
                        style = TabularNumericStyle.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianColors.TextPrimary
                        )
                    )
                    if (originShortTab != null) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianColors.PrimaryContainer
                        ) {
                            Text(
                                text = originShortTab,
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.PrimaryLight,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (isPulley) {
                        val r = PulleyCalculator.normalizeRatio(entry.pulleyRatio)
                        Text(
                            text = "$r:1",
                            style = TabularNumericStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianColors.TextSecondary
                            )
                        )
                    }
                    entry.feeling?.let { feeling ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = feelingContainerColor(feeling)
                        ) {
                            Text(
                                text = feelingLabel(feeling),
                                style = MaterialTheme.typography.labelSmall,
                                color = feelingAccentColor(feeling),
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (entry.isDeload) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianColors.WarningContainer
                        ) {
                            Text(
                                text = "Deload",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.WarningLight,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = PulleyCalculator.formatSetsSummary(entry.sets),
                    style = TabularNumericStyle.copy(
                        fontSize = 12.5.sp,
                        color = ObsidianColors.TextSecondary
                    )
                )
            }

            if (onRestore != null || onDelete != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onRestore != null) {
                        TouchTargetBox(
                            contentDescription = "Copier la séance du ${entry.date}",
                            onClick = onRestore
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObsidianColors.PrimaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = ObsidianColors.PrimaryLight,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Copier",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianColors.PrimaryLight,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Supprimer l'entrée du ${entry.date}",
                                tint = ObsidianColors.Danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SparklineMetricToggle(
    selected: SparklineMetric,
    onSelect: (SparklineMetric) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ObsidianColors.Background.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                SparklineMetric.MAX_WEIGHT to "Charge max",
                SparklineMetric.ESTIMATED_1RM to "1RM estimé"
            ).forEach { (metric, label) ->
                val isSelected = selected == metric
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (isSelected) ObsidianColors.PrimaryContainer else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics {
                            role = Role.Tab
                            this.selected = isSelected
                            contentDescription = "Afficher $label"
                        }
                        .clickable { onSelect(metric) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EvolutionSparkline(
    points: List<HistoryPoint>,
    isBodyweightMode: Boolean,
    metric: SparklineMetric
) {
    val lineColor = if (!isBodyweightMode && metric == SparklineMetric.ESTIMATED_1RM) {
        ObsidianColors.InfoLight
    } else {
        ObsidianColors.PrimaryLight
    }
    val fillTop = if (!isBodyweightMode && metric == SparklineMetric.ESTIMATED_1RM) {
        ObsidianColors.Info.copy(alpha = 0.25f)
    } else {
        ObsidianColors.Primary.copy(alpha = 0.25f)
    }
    val dotColor = ObsidianColors.Success
    val values = points.map { point ->
        when {
            isBodyweightMode -> point.maxReps.toDouble()
            metric == SparklineMetric.ESTIMATED_1RM -> point.bestEstimated1Rm
            else -> point.maxKgNormalized
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
        ) {
            if (points.size < 2) return@Canvas
            val minW = values.min()
            val maxW = values.max()
            val range = (maxW - minW).coerceAtLeast(1.0)
            val padX = 10.dp.toPx()
            val padY = 10.dp.toPx()
            val usableW = (size.width - padX * 2).coerceAtLeast(1f)
            val usableH = (size.height - padY * 2).coerceAtLeast(1f)

            val coords = values.mapIndexed { idx, value ->
                val x = padX + (idx.toFloat() / (points.size - 1).toFloat()) * usableW
                val normY = ((value - minW) / range).toFloat()
                val y = size.height - padY - normY * usableH
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    lineTo(coords[i].x, coords[i].y)
                }
            }

            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, size.height)
                lineTo(coords.first().x, size.height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(fillTop, Color.Transparent))
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            coords.forEachIndexed { idx, offset ->
                drawCircle(
                    color = if (idx == coords.lastIndex) dotColor else lineColor,
                    radius = if (idx == coords.lastIndex) 4.5.dp.toPx() else 3.dp.toPx(),
                    center = offset
                )
            }
        }

        val firstLabel = formatSparklinePointLabel(points.first(), isBodyweightMode, metric)
        val lastLabel = formatSparklinePointLabel(points.last(), isBodyweightMode, metric)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = firstLabel,
                style = TabularNumericStyle.copy(fontSize = 11.sp, color = ObsidianColors.TextMuted)
            )
            Text(
                text = lastLabel,
                style = TabularNumericStyle.copy(
                    fontSize = 11.sp,
                    color = ObsidianColors.SuccessLight,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

private fun formatSparklinePointLabel(
    point: HistoryPoint,
    isBodyweightMode: Boolean,
    metric: SparklineMetric
): String = when {
    isBodyweightMode -> "${point.dateLabel} • ${point.maxReps} reps"
    metric == SparklineMetric.ESTIMATED_1RM -> "${point.dateLabel} • ~${point.bestEstimated1Rm.roundToInt()} kg 1RM"
    else -> "${point.dateLabel} • ${PulleyCalculator.formatWeight(point.maxKgNormalized)} kg"
}
