package com.basicfit.pplu.ui.workout

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.basicfit.pplu.domain.logic.PlateCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WarmupCalculator
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.ExerciseCard
import com.basicfit.pplu.ui.components.HistoryBottomSheet
import com.basicfit.pplu.ui.components.PlateCalculatorBottomSheet
import com.basicfit.pplu.ui.components.WarmupBottomSheet
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.theme.TabularNumericStyle
import kotlinx.coroutines.launch

private data class ExerciseTarget(
    val workoutIdx: Int,
    val origIdx: Int,
    val posIdx: Int,
    val variantIdx: Int
)

@Composable
fun WorkoutScreen(
    state: WorkoutUiState,
    viewModel: WorkoutViewModel,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val wIdx = state.activeWorkoutIdx
    val workout = PpluProgram.workoutAt(wIdx) ?: return
    val order = state.snapshot.exerciseOrder[wIdx.toString()] ?: PpluProgram.defaultOrder(wIdx)
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()

    var warmupTarget by remember { mutableStateOf<ExerciseTarget?>(null) }
    var plateTarget by remember { mutableStateOf<ExerciseTarget?>(null) }
    var historyTarget by remember { mutableStateOf<ExerciseTarget?>(null) }
    var showArchiveConfirm by remember { mutableStateOf(false) }
    var showResetDurationConfirm by remember { mutableStateOf(false) }
    var showDeloadDialog by remember { mutableStateOf(false) }

    if (state.isScreenMode) {
        CondensedScreenMode(
            snapshot = state.snapshot,
            workoutIdx = wIdx,
            deloadConfig = state.deloadConfig,
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 8.dp,
                bottom = bottomInsetPadding.calculateBottomPadding() + 16.dp
            ),
            modifier = modifier
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 8.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Carte Hero de progression de séance
        item(key = "workout-hero-$wIdx") {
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
                                color = ObsidianColors.TextPrimary
                            )
                            Text(
                                text = workout.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianColors.TextSecondary
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isCustomOrder) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ObsidianColors.SurfaceVariant,
                                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
                                    modifier = Modifier.clickable { viewModel.exerciseEditor.resetOrder(wIdx) }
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

                            if (!state.deloadConfig.enabled) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ObsidianColors.SurfaceVariant,
                                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
                                    modifier = Modifier.clickable { showDeloadDialog = true }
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

                    if (state.deloadConfig.enabled) {
                        DeloadActiveBanner(
                            deloadConfig = state.deloadConfig,
                            deloadCompletion = state.deloadCompletion,
                            onChangeMode = { mode -> viewModel.setDeloadConfig(true, mode) },
                            onDisable = { viewModel.setDeloadConfig(false, state.deloadConfig.mode) }
                        )
                    }

                    // Progression + durée écoulée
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

                            val elapsed = state.sessionStats.elapsedMin
                            if (elapsed != null) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = ObsidianColors.SurfaceVariant,
                                    border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle),
                                    modifier = Modifier.clickable { showResetDurationConfirm = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = ObsidianColors.InfoLight,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "$elapsed min",
                                            style = TabularNumericStyle.copy(
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianColors.InfoLight
                                            )
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.RestartAlt,
                                            contentDescription = "Réinitialiser durée",
                                            tint = ObsidianColors.TextMuted,
                                            modifier = Modifier.size(12.dp)
                                        )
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
                            onJumpToExercise = { posIdx ->
                                focusManager.clearFocus()
                                coroutineScope.launch {
                                    listState.animateScrollToItem(index = posIdx + 1)
                                }
                            }
                        )
                    }

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            val preview = viewModel.getArchivePreview(wIdx)
                            if (preview.filledExercises == 0) {
                                viewModel.archiveSession(wIdx)
                            } else {
                                showArchiveConfirm = true
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ObsidianColors.SuccessContainer,
                            contentColor = ObsidianColors.SuccessLight
                        ),
                        border = BorderStroke(1.dp, ObsidianColors.Success.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Valider & Archiver la séance",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Liste des exercices
        itemsIndexed(
            items = order,
            key = { _, origIdx -> "$wIdx-$origIdx" }
        ) { posIdx, origIdx ->
            val ex = workout.exercises[origIdx]
            val vIdx = state.snapshot.selectedVariants["${wIdx}_$origIdx"] ?: 0
            val rec = SetValidationEngine.normalizeRecord(state.snapshot.recordFor(wIdx, origIdx, vIdx), ex.numSets)
            val variantHasHistory = ex.variants.indices.map { idx ->
                val vRec = state.snapshot.recordFor(wIdx, origIdx, idx)
                vRec.history.isNotEmpty() || vRec.lastSets.any { it.kg.isNotBlank() || it.reps.isNotBlank() }
            }

            ExerciseCard(
                workoutIdx = wIdx,
                origIdx = origIdx,
                posIdx = posIdx,
                isOrderLocked = PpluProgram.isOrderLocked(wIdx, origIdx),
                canMoveUp = PpluProgram.canSwapPositions(wIdx, order, posIdx, -1),
                canMoveDown = PpluProgram.canSwapPositions(wIdx, order, posIdx, 1),
                exercise = ex,
                selectedVariantIdx = vIdx,
                variantHasHistory = variantHasHistory,
                record = rec,
                deloadConfig = state.deloadConfig,
                onSelectVariant = { nextV -> viewModel.exerciseEditor.setVariant(wIdx, origIdx, nextV) },
                onMoveOrder = { delta -> viewModel.exerciseEditor.moveExercise(wIdx, posIdx, delta) },
                onStartRestTimer = { secs -> viewModel.startRestTimer(secs) },
                onOpenWarmup = {
                    warmupTarget = ExerciseTarget(wIdx, origIdx, posIdx, vIdx)
                },
                onOpenPlateCalculator = {
                    plateTarget = ExerciseTarget(wIdx, origIdx, posIdx, vIdx)
                },
                onSetPulleyRatio = { ratio -> viewModel.exerciseEditor.setPulleyRatio(wIdx, origIdx, vIdx, ratio) },
                onPrefillSets = { viewModel.exerciseEditor.prefillFromLastSession(wIdx, origIdx, vIdx) },
                onApplyProgressionTarget = { viewModel.exerciseEditor.applyProgressionTarget(wIdx, origIdx, vIdx) },
                onOpenHistory = {
                    historyTarget = ExerciseTarget(wIdx, origIdx, posIdx, vIdx)
                },
                onRequestClearSets = {
                    viewModel.exerciseEditor.clearCurrentSets(wIdx, origIdx, vIdx)
                },
                onUpdateSetMetric = { sIdx, kg, reps ->
                    viewModel.exerciseEditor.updateSetMetric(wIdx, origIdx, vIdx, sIdx, kg, reps)
                },
                onStepSetMetric = { sIdx, kg, reps ->
                    viewModel.exerciseEditor.updateSetMetric(wIdx, origIdx, vIdx, sIdx, kg, reps, immediate = true)
                },
                onToggleSetDone = { sIdx ->
                    viewModel.exerciseEditor.toggleSetDone(wIdx, origIdx, vIdx, sIdx)
                },
                onSelectFeeling = { feeling ->
                    viewModel.exerciseEditor.setCurrentFeeling(wIdx, origIdx, vIdx, feeling)
                },
                onEnableDeload = { showDeloadDialog = true },
                onUpdateNote = { note -> viewModel.exerciseEditor.updateNote(wIdx, origIdx, vIdx, note) }
            )
        }

        // Bouton d'archivage en pied de séance
        item(key = "workout-footer-$wIdx") {
            Button(
                onClick = {
                    focusManager.clearFocus()
                    val preview = viewModel.getArchivePreview(wIdx)
                    if (preview.filledExercises == 0) {
                        viewModel.archiveSession(wIdx)
                    } else {
                        showArchiveConfirm = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ObsidianColors.Success,
                    contentColor = ObsidianColors.Background
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "Valider & Archiver la séance ${workout.shortTab}",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp
                )
            }
        }
    }

    // BottomSheet Échauffement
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
                onDismiss = { warmupTarget = null }
            )
        }
    }

    // BottomSheet Calculateur de disques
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
                onDismiss = { plateTarget = null }
            )
        }
    }

    // BottomSheet Historique + courbe PR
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
                onDismiss = { historyTarget = null }
            )
        }
    }

    // Dialogue activation Semaine Deload
    if (showDeloadDialog) {
        DeloadActivationDialog(
            initialMode = state.deloadConfig.mode,
            onConfirm = { mode ->
                viewModel.setDeloadConfig(true, mode)
                showDeloadDialog = false
            },
            onDismiss = { showDeloadDialog = false }
        )
    }

    // Confirmation archivage séance
    if (showArchiveConfirm) {
        val preview = viewModel.getArchivePreview(wIdx)
        val deloadNote = if (state.deloadConfig.enabled) {
            " (archivée en mode Deload sans modifier tes charges de référence)"
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { showArchiveConfirm = false },
            containerColor = ObsidianColors.Surface,
            title = { Text("Archiver la séance ${workout.shortTab} ?") },
            text = {
                Text(
                    "${preview.filledExercises} exercice(s) saisi(s) (${preview.doneSets} / ${preview.totalSets} séries validées)$deloadNote. Les champs du jour seront enregistrés dans l'historique puis réinitialisés."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.archiveSession(wIdx)
                        showArchiveConfirm = false
                    }
                ) {
                    Text("Archiver", color = ObsidianColors.SuccessLight, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showArchiveConfirm = false }) {
                    Text("Annuler", color = ObsidianColors.TextSecondary)
                }
            }
        )
    }

    // Confirmation reset durée de séance
    if (showResetDurationConfirm) {
        AlertDialog(
            onDismissRequest = { showResetDurationConfirm = false },
            containerColor = ObsidianColors.Surface,
            title = { Text("Réinitialiser la durée ?") },
            text = { Text("Remettre à zéro le chronomètre de durée globale de cette séance ?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetSessionTimer(wIdx)
                        showResetDurationConfirm = false
                    }
                ) {
                    Text("Réinitialiser", color = ObsidianColors.PrimaryLight, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDurationConfirm = false }) {
                    Text("Annuler", color = ObsidianColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun WorkoutQuickJumpBar(
    workoutIdx: Int,
    order: List<Int>,
    snapshot: com.basicfit.pplu.domain.model.BackupSnapshot,
    deloadConfig: DeloadConfig,
    onJumpToExercise: (Int) -> Unit
) {
    val workout = PpluProgram.workoutAt(workoutIdx) ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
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

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bg,
                border = BorderStroke(1.dp, border),
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .clickable { onJumpToExercise(posIdx) }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Exercice ${posIdx + 1} terminé",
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
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                if (!deloadCompletion.shouldSuggestExit) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ObsidianColors.Warning.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, ObsidianColors.Warning.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable(onClick = onDisable)
                    ) {
                        Text(
                            text = "Terminer",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianColors.WarningLight,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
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
                        .clickable(onClick = onDisable)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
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
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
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
                            .clickable { onChangeMode(mode) }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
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

@Composable
private fun DeloadActivationDialog(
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
