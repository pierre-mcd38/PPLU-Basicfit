package com.basicfit.pplu.ui.system

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VariantPersonalRecord
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.HistoryBottomSheet
import com.basicfit.pplu.ui.story.RecapStoryBottomSheet

@Immutable
internal data class SystemModalState(
    val showPasteDialog: Boolean = false,
    val pasteText: String = "",
    val pendingDeleteLog: WorkoutSessionLog? = null,
    val selectedDetailLog: WorkoutSessionLog? = null,
    val showPersonalRecordsSheet: Boolean = false,
    val selectedPrRecord: VariantPersonalRecord? = null
)

@Immutable
internal data class SystemResetFlowState(
    val step: Int = 0,
    val exportedBeforeReset: Boolean = false,
    val ackChecked: Boolean = false
)

@Composable
internal fun SystemModalHost(
    state: SystemUiState,
    modals: SystemModalState,
    resetFlow: SystemResetFlowState,
    pendingProgramSwitch: TrainingProgram?,
    recapShareLog: WorkoutSessionLog?,
    onPasteTextChange: (String) -> Unit,
    onAnalyzePaste: () -> Unit,
    onDismissPaste: () -> Unit,
    onConfirmImport: (ImportMode) -> Unit,
    onDismissImport: () -> Unit,
    onConfirmDeleteLog: (WorkoutSessionLog) -> Unit,
    onDismissDeleteLog: () -> Unit,
    onConfirmProgramSwitch: (TrainingProgram) -> Unit,
    onDismissProgramSwitch: () -> Unit,
    onSelectDetailShareRecap: (WorkoutSessionLog) -> Unit,
    onDismissDetail: () -> Unit,
    onSelectPrRecord: (VariantPersonalRecord) -> Unit,
    onDismissPrSheet: () -> Unit,
    onDismissPrHistory: () -> Unit,
    onDismissRecapShare: () -> Unit,
    onResetExportClick: () -> Unit,
    onResetStepChange: (Int) -> Unit,
    onResetAckChange: (Boolean) -> Unit,
    onConfirmReset: () -> Unit
) {
    if (modals.showPasteDialog) {
        PasteJsonDialog(
            pasteText = modals.pasteText,
            onPasteTextChange = onPasteTextChange,
            onAnalyze = onAnalyzePaste,
            onDismiss = onDismissPaste
        )
    }

    state.pendingImport?.let { prepared ->
        ImportConfirmationDialog(
            prepared = prepared,
            onConfirm = onConfirmImport,
            onDismiss = onDismissImport
        )
    }

    modals.pendingDeleteLog?.let { targetLog ->
        DeleteSessionLogDialog(
            targetLog = targetLog,
            onConfirm = { onConfirmDeleteLog(targetLog) },
            onDismiss = onDismissDeleteLog
        )
    }

    pendingProgramSwitch?.let { targetProgram ->
        ProgramSwitchConfirmationDialog(
            currentProgram = state.activeProgram,
            targetProgram = targetProgram,
            onConfirm = { onConfirmProgramSwitch(targetProgram) },
            onDismiss = onDismissProgramSwitch
        )
    }

    modals.selectedDetailLog?.let { detailLog ->
        val detail = remember(detailLog, state.snapshot) {
            WorkoutAnalyticsEngine.buildSessionDetail(state.snapshot, detailLog)
        }
        SessionDetailBottomSheet(
            detail = detail,
            onShareRecapClick = { onSelectDetailShareRecap(detailLog) },
            onDismiss = onDismissDetail
        )
    }

    if (modals.showPersonalRecordsSheet && modals.selectedPrRecord == null) {
        PersonalRecordsBottomSheet(
            summary = state.personalRecords,
            onSelectRecord = onSelectPrRecord,
            onDismiss = onDismissPrSheet
        )
    }

    modals.selectedPrRecord?.let { pr ->
        val ex = PpluProgram.exerciseAt(pr.workoutIdx, pr.exerciseOrigIdx)
        val variant = ex?.variants?.getOrNull(pr.variantIdx)
        if (ex != null && variant != null) {
            val rec = SetValidationEngine.normalizeRecord(
                state.snapshot.recordFor(pr.workoutIdx, pr.exerciseOrigIdx, pr.variantIdx),
                ex.numSets
            )
            HistoryBottomSheet(
                variant = variant,
                record = rec,
                onDismiss = onDismissPrHistory
            )
        }
    }

    recapShareLog?.let { recapLog ->
        RecapStoryBottomSheet(
            log = recapLog,
            streakWeeks = state.analytics.streakWeeks,
            isJustArchived = false,
            onDismiss = onDismissRecapShare
        )
    }

    if (resetFlow.step == 1) {
        ResetExportStepDialog(
            exportedBeforeReset = resetFlow.exportedBeforeReset,
            onExportClick = onResetExportClick,
            onContinue = {
                onResetAckChange(false)
                onResetStepChange(2)
            },
            onDismiss = { onResetStepChange(0) }
        )
    } else if (resetFlow.step == 2) {
        ResetFinalConfirmDialog(
            checked = resetFlow.ackChecked,
            onCheckedChange = onResetAckChange,
            onConfirmReset = onConfirmReset,
            onBack = { onResetStepChange(1) },
            onDismiss = {
                onResetStepChange(0)
                onResetAckChange(false)
            }
        )
    }
}
