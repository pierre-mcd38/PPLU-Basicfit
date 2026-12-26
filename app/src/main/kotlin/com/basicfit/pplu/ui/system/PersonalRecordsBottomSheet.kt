package com.basicfit.pplu.ui.system

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.model.PersonalRecordsSummary
import com.basicfit.pplu.domain.model.VariantPersonalRecord
import com.basicfit.pplu.ui.components.TouchTargetBox
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PersonalRecordsBottomSheet(
    summary: PersonalRecordsSummary,
    onSelectRecord: (VariantPersonalRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedWorkoutIdx by remember { mutableStateOf<Int?>(null) }
    val effectiveSelectedWorkoutIdx = selectedWorkoutIdx?.takeIf { idx ->
        summary.groups.any { it.workoutIdx == idx }
    }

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = ObsidianColors.PrimaryLight
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Records Personnels",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianColors.TextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${summary.totalRecords} variante(s) suivie(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianColors.TextSecondary
                    )
                }
            }

            if (summary.groups.isEmpty()) {
                Text(
                    text = "Aucun record enregistré pour l'instant. Archive tes premières séances pour suivre tes PR par exercice et variante.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextMuted
                )
            } else {
                if (summary.groups.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChipPill(
                            label = "Tous",
                            selected = effectiveSelectedWorkoutIdx == null,
                            onClick = { selectedWorkoutIdx = null }
                        )
                        summary.groups.forEach { group ->
                            FilterChipPill(
                                label = group.workoutShortTab,
                                selected = effectiveSelectedWorkoutIdx == group.workoutIdx,
                                onClick = { selectedWorkoutIdx = group.workoutIdx }
                            )
                        }
                    }
                }

                val displayedGroups = if (effectiveSelectedWorkoutIdx == null) {
                    summary.groups
                } else {
                    summary.groups.filter { it.workoutIdx == effectiveSelectedWorkoutIdx }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    displayedGroups.forEach { group ->
                        if (effectiveSelectedWorkoutIdx == null) {
                            item(key = "pr-group-${group.workoutIdx}") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = group.workoutShortTab,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ObsidianColors.PrimaryLight,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "${group.records.size} record(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianColors.TextMuted
                                    )
                                }
                            }
                        }
                        items(
                            items = group.records,
                            key = { "${it.workoutIdx}_${it.exerciseOrigIdx}_${it.variantIdx}" }
                        ) { record ->
                            PersonalRecordCard(
                                record = record,
                                onClick = { onSelectRecord(record) }
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
            ) {
                Text("Fermer", color = ObsidianColors.TextSecondary, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalRecordCard(
    record: VariantPersonalRecord,
    onClick: () -> Unit
) {
    val primaryRecord = if (record.isBodyweightMode) {
        "PDC × ${record.bestReps} reps"
    } else {
        "${PulleyCalculator.formatWeight(record.bestWeightKg)} kg"
    }
    val secondaryRecord = if (record.isBodyweightMode) {
        "Poids de corps"
    } else {
        "1RM ~${record.bestEstimated1Rm.roundToInt()} kg"
    }
    val metaLine = buildString {
        append("${record.sessionsCount} séance(s)")
        record.bestWeightDate?.takeIf { it.isNotBlank() }?.let { append(" • PR le $it") }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianColors.SurfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { role = Role.Button }
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = record.variantName,
                        style = MaterialTheme.typography.labelLarge,
                        color = ObsidianColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (record.variantIdx > 0) {
                        DetailTagPill(
                            text = "V${record.variantIdx}",
                            textColor = ObsidianColors.PrimaryLight,
                            bgColor = ObsidianColors.PrimaryContainer
                        )
                    }
                    if (record.isPulley && record.pulleyRatio != null) {
                        DetailTagPill(
                            text = "${record.pulleyRatio}:1",
                            textColor = ObsidianColors.TextSecondary,
                            bgColor = ObsidianColors.Background.copy(alpha = 0.6f)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Voir la courbe d'évolution",
                    tint = ObsidianColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = record.muscle,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextMuted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = primaryRecord,
                    style = TabularNumericStyle.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ObsidianColors.SuccessLight
                    )
                )
                Text(
                    text = secondaryRecord,
                    style = TabularNumericStyle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = ObsidianColors.TextSecondary
                    )
                )
            }
            Text(
                text = metaLine,
                style = TabularNumericStyle.copy(
                    fontSize = 11.sp,
                    color = ObsidianColors.TextSecondary
                )
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    TouchTargetBox(
        contentDescription = "Filtrer par $label",
        role = Role.Tab,
        modifier = Modifier.semantics { this.selected = selected },
        onClick = onClick
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (selected) ObsidianColors.PrimaryContainer else ObsidianColors.SurfaceVariant.copy(alpha = 0.6f),
            border = BorderStroke(
                1.dp,
                if (selected) ObsidianColors.PrimaryLight else ObsidianColors.OutlineSubtle
            )
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
    }
}
