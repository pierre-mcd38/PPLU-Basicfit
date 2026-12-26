package com.basicfit.pplu.ui.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WarmupCalculator
import com.basicfit.pplu.domain.model.ArchivePreview
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.HistoryBottomSheet
import com.basicfit.pplu.ui.components.PlateCalculatorBottomSheet
import com.basicfit.pplu.ui.components.WarmupBottomSheet
import com.basicfit.pplu.ui.theme.ObsidianColors

internal data class ExerciseTarget(
    val workoutIdx: Int,
    val origIdx: Int,
    val posIdx: Int,
    val variantIdx: Int
)

@Composable
internal fun WorkoutModalSheets(
    state: WorkoutUiState,
    viewModel: WorkoutViewModel,
    warmupTarget: ExerciseTarget?,
    plateTarget: ExerciseTarget?,
    historyTarget: ExerciseTarget?,
    onDismissWarmup: () -> Unit,
    onDismissPlate: () -> Unit,
    onDismissHistory: () -> Unit
) {
    warmupTarget?.let { target ->
        val ex = PpluProgram.exerciseAt(target.workoutIdx, target.origIdx)
        val variant = ex?.variants?.getOrNull(target.variantIdx)
        if (ex != null && variant != null) {
            val rec = SetValidationEngine.normalizeRecord(
                state.snapshot.recordFor(target.workoutIdx, target.origIdx, target.variantIdx),
                ex.numSets
            )
            val plan = WarmupCalculator.computeWarmupPlan(
                workoutIdx = target.workoutIdx,
                exerciseOrigIdx = target.origIdx,
                positionIdx = target.posIdx,
                variant = variant,
                record = rec,
                deloadConfig = state.deloadConfig
            )
            WarmupBottomSheet(
                exerciseName = variant.name,
                plan = plan,
                onStartRest = { secs -> viewModel.startRestTimer(secs) },
                onDismiss = onDismissWarmup
            )
        }
    }

    plateTarget?.let { target ->
        val ex = PpluProgram.exerciseAt(target.workoutIdx, target.origIdx)
        val variant = ex?.variants?.getOrNull(target.variantIdx)
        if (ex != null && variant != null) {
            val rec = SetValidationEngine.normalizeRecord(
                state.snapshot.recordFor(target.workoutIdx, target.origIdx, target.variantIdx),
                ex.numSets
            )
            val barCategory = PlateCalculator.barCategoryFor(variant)
            val barWeightKg = state.plateBarWeights[barCategory] ?: barCategory.defaultBarKg
            PlateCalculatorBottomSheet(
                variant = variant,
                initialTotalWeightKg = PlateCalculator.resolveWorkingWeightKg(rec),
                barCategory = barCategory,
                initialBarWeightKg = barWeightKg,
                onBarWeightChanged = { category, weightKg ->
                    viewModel.exerciseEditor.setPlateBarWeight(category, weightKg)
                },
                onApplyWeightToSets = { weightKg ->
                    viewModel.exerciseEditor.applyWeightToOpenSets(target.workoutIdx, target.origIdx, target.variantIdx, weightKg)
                },
                onDismiss = onDismissPlate
            )
        }
    }

    historyTarget?.let { target ->
        val ex = PpluProgram.exerciseAt(target.workoutIdx, target.origIdx)
        val variant = ex?.variants?.getOrNull(target.variantIdx)
        if (ex != null && variant != null) {
            val rec = SetValidationEngine.normalizeRecord(
                state.snapshot.recordFor(target.workoutIdx, target.origIdx, target.variantIdx),
                ex.numSets
            )
            HistoryBottomSheet(
                variant = variant,
                record = rec,
                messages = viewModel.historySheetMessages,
                onRestoreEntry = { hIdx ->
                    viewModel.exerciseEditor.restoreHistoryEntry(target.workoutIdx, target.origIdx, target.variantIdx, hIdx)
                },
                onDeleteEntry = { hIdx ->
                    viewModel.exerciseEditor.deleteHistoryEntry(target.workoutIdx, target.origIdx, target.variantIdx, hIdx)
                },
                onDismiss = onDismissHistory
            )
        }
    }
}

@Composable
internal fun ArchiveSessionConfirmDialog(
    workoutShortTab: String,
    preview: ArchivePreview,
    isDeloadEnabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val deloadNote = if (isDeloadEnabled) {
        " (archivée en mode Deload sans modifier tes charges de référence)"
    } else {
        ""
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Archiver la séance $workoutShortTab ?") },
        text = {
            Text(
                "${preview.filledExercises} exercice(s) saisi(s) (${preview.doneSets} / ${preview.totalSets} séries validées)$deloadNote. Les champs du jour seront enregistrés dans l'historique puis réinitialisés."
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Archiver", color = ObsidianColors.PrimaryLight, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = ObsidianColors.TextSecondary)
            }
        }
    )
}

@Composable
internal fun ResetDurationConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Réinitialiser la durée ?") },
        text = { Text("Remettre à zéro le chronomètre de durée globale de cette séance ?") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Réinitialiser", color = ObsidianColors.PrimaryLight, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = ObsidianColors.TextSecondary)
            }
        }
    )
}

@Composable
internal fun DeloadActivationDialog(
    initialMode: DeloadMode,
    onConfirm: (DeloadMode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember(initialMode) { mutableStateOf(initialMode) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianColors.Surface,
        title = { Text("Activer la Semaine Deload ?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Réduit temporairement la fatigue tout en préservant tes charges de référence pour la reprise.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianColors.TextSecondary
                )
                listOf(
                    Triple(
                        DeloadMode.LOAD_MINUS_15,
                        "-15 % sur la charge",
                        "Le coach allège automatiquement les charges conseillées de 15 %."
                    ),
                    Triple(
                        DeloadMode.SETS_MINUS_1,
                        "-1 série par exercice",
                        "Retire temporairement 1 série tout en conservant tes charges habituelles."
                    )
                ).forEach { (mode, title, desc) ->
                    val active = selectedMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) ObsidianColors.WarningContainer else ObsidianColors.SurfaceVariant.copy(alpha = 0.55f))
                            .border(
                                1.dp,
                                if (active) ObsidianColors.Warning else ObsidianColors.OutlineSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedMode = mode }
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadioButton(
                            selected = active,
                            onClick = { selectedMode = mode },
                            colors = RadioButtonDefaults.colors(selectedColor = ObsidianColors.WarningLight)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(title, style = MaterialTheme.typography.labelMedium, color = ObsidianColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Text(desc, style = MaterialTheme.typography.labelSmall, color = ObsidianColors.TextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedMode) }) {
                Text("Activer", color = ObsidianColors.WarningLight, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler", color = ObsidianColors.TextSecondary)
            }
        }
    )
}
