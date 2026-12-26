package com.basicfit.pplu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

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
                        tint = ObsidianColors.PrimaryLight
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
                            color = ObsidianColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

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
                        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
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
                                tint = ObsidianColors.TextSecondary,
                                modifier = Modifier.size(16.dp).padding(top = 1.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Note & réglages",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianColors.TextSecondary,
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
