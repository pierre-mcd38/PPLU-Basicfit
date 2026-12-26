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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.HistoryPoint
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

private enum class SparklineMetric {
    MAX_WEIGHT,
    ESTIMATED_1RM
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryBottomSheet(
    variant: ExerciseVariant,
    record: ExerciseRecord,
    messages: SharedFlow<UiSnackbarMessage>? = null,
    onRestoreEntry: ((Int) -> Unit)? = null,
    onDeleteEntry: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetSnackbarHostState = remember { SnackbarHostState() }
    val isPulley = remember(variant) { PulleyCalculator.isPulleyVariant(variant) }
    val (prSummary, points) = remember(variant, record) {
        SetValidationEngine.computePrAndHistoryPoints(variant, record)
    }

    var pendingDeleteIdx by remember { mutableStateOf<Int?>(null) }
    var sparklineMetric by remember(variant) { mutableStateOf(SparklineMetric.MAX_WEIGHT) }

    LaunchedEffect(messages) {
        messages?.collectLatest { msg ->
            sheetSnackbarHostState.currentSnackbarData?.dismiss()
            val result = sheetSnackbarHostState.showSnackbar(
                message = msg.message,
                actionLabel = msg.actionLabel,
                duration = if (msg.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                msg.onAction?.invoke()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianColors.Surface,
        contentColor = ObsidianColors.TextPrimary
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = ObsidianColors.Info
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Historique (${record.history.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianColors.TextPrimary
                    )
                    Text(
                        text = variant.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                }
            }

            // Record personnel + courbe d'évolution
            if (prSummary.bestWeightKg > 0.0 || (prSummary.isBodyweightMode && prSummary.bestReps > 0)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianColors.SurfaceVariant,
                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.EmojiEvents,
                                    contentDescription = null,
                                    tint = ObsidianColors.SuccessLight,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (prSummary.isBodyweightMode) {
                                        "Record max : PDC × ${prSummary.bestReps} reps"
                                    } else {
                                        "Record max : ${PulleyCalculator.formatWeight(prSummary.bestWeightKg)} kg"
                                    },
                                    style = TabularNumericStyle.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianColors.SuccessLight
                                    )
                                )
                            }
                            Text(
                                text = if (prSummary.isBodyweightMode) {
                                    "Poids de corps"
                                } else {
                                    "1RM est. ~${prSummary.bestEstimated1Rm.roundToInt()} kg"
                                },
                                style = TabularNumericStyle.copy(
                                    fontSize = 12.sp,
                                    color = ObsidianColors.TextSecondary
                                )
                            )
                        }

                        if (points.size >= 2) {
                            if (!prSummary.isBodyweightMode) {
                                SparklineMetricToggle(
                                    selected = sparklineMetric,
                                    onSelect = { sparklineMetric = it }
                                )
                            }
                            EvolutionSparkline(
                                points = points,
                                isBodyweightMode = prSummary.isBodyweightMode,
                                metric = sparklineMetric
                            )
                        }
                    }
                }
            }

            val trimmedNote = record.note.trim()
            if (trimmedNote.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianColors.InfoContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, ObsidianColors.Info.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.StickyNote2,
                            contentDescription = null,
                            tint = ObsidianColors.InfoLight,
                            modifier = Modifier.size(16.dp).padding(top = 1.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Note & réglages",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianColors.InfoLight,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = trimmedNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianColors.TextPrimary
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(record.history) { hIdx, entry ->
                    HistoryEntryRow(
                        entry = entry,
                        isPulley = isPulley,
                        onRestore = onRestoreEntry?.let { cb ->
                            {
                                cb(hIdx)
                                onDismiss()
                            }
                        },
                        onDelete = onDeleteEntry?.let { { pendingDeleteIdx = hIdx } }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            }

            SnackbarHost(
                hostState = sheetSnackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = ObsidianColors.SurfaceHighest,
                    contentColor = ObsidianColors.TextPrimary,
                    actionColor = ObsidianColors.PrimaryLight
                )
            }
        }
    }

    val deleteTarget = pendingDeleteIdx
    if (deleteTarget != null && onDeleteEntry != null) {
        val dateLabel = record.history.getOrNull(deleteTarget)?.date
        AlertDialog(
            onDismissRequest = { pendingDeleteIdx = null },
            containerColor = ObsidianColors.Surface,
            title = { Text("Supprimer cette entrée ?") },
            text = {
                Text(
                    if (dateLabel != null) "Supprimer définitivement la séance archivée du $dateLabel ?"
                    else "Supprimer définitivement cette séance archivée ?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEntry(deleteTarget)
                        pendingDeleteIdx = null
                    }
                ) {
                    Text("Supprimer", color = ObsidianColors.Danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteIdx = null }) {
                    Text("Annuler", color = ObsidianColors.TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryEntryRow(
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
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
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
                            color = ObsidianColors.WarningLight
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
                                color = ObsidianColors.InfoLight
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
                        color = ObsidianColors.TextPrimary
                    )
                )
            }

            if (onRestore != null || onDelete != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (onRestore != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianColors.PrimaryContainer,
                            modifier = Modifier.clickable(onClick = onRestore)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copier",
                                    tint = ObsidianColors.PrimaryLight,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Copier",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.PrimaryLight
                                )
                            }
                        }
                    }

                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Supprimer",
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
private fun SparklineMetricToggle(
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
                val activeBg = if (metric == SparklineMetric.ESTIMATED_1RM) {
                    ObsidianColors.InfoContainer
                } else {
                    ObsidianColors.PrimaryContainer
                }
                val activeText = if (metric == SparklineMetric.ESTIMATED_1RM) {
                    ObsidianColors.InfoLight
                } else {
                    ObsidianColors.PrimaryLight
                }
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (isSelected) activeBg else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelect(metric) }
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelected) activeText else ObsidianColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EvolutionSparkline(
    points: List<HistoryPoint>,
    isBodyweightMode: Boolean,
    metric: SparklineMetric
) {
    val is1RmMode = !isBodyweightMode && metric == SparklineMetric.ESTIMATED_1RM
    val lineColor = if (is1RmMode) ObsidianColors.InfoLight else ObsidianColors.PrimaryLight
    val fillTop = if (is1RmMode) ObsidianColors.Info.copy(alpha = 0.28f) else ObsidianColors.Primary.copy(alpha = 0.28f)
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
                style = TabularNumericStyle.copy(fontSize = 11.sp, color = ObsidianColors.SuccessLight, fontWeight = FontWeight.Bold)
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
