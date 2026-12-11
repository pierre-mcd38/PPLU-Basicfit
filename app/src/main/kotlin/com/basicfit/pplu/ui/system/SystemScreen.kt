package com.basicfit.pplu.ui.system

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.basicfit.pplu.BuildConfig
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.timer.NotificationPermissions
import com.basicfit.pplu.ui.story.RecapStoryBottomSheet
import com.basicfit.pplu.ui.theme.ObsidianColors

@Composable
fun SystemScreen(
    state: SystemUiState,
    viewModel: SystemViewModel,
    onRequestNotificationPermission: () -> Unit,
    bottomInsetPadding: PaddingValues,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var showAllSessionLogs by remember { mutableStateOf(false) }
    var pendingDeleteLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var selectedDetailLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var showPersonalRecordsSheet by remember { mutableStateOf(false) }
    var recapShareLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var resetStep by remember { mutableIntStateOf(0) }
    var pendingExportForReset by remember { mutableStateOf(false) }
    var exportedBeforeReset by remember { mutableStateOf(false) }
    var resetAckChecked by remember { mutableStateOf(false) }

    val healthConnectPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        viewModel.onHealthConnectPermissionsResult(granted)
    }

    DisposableEffect(lifecycleOwner, context) {
        viewModel.refreshNotificationStatus(context)
        viewModel.refreshHealthConnectStatus()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshNotificationStatus(context)
                viewModel.refreshHealthConnectStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val fromReset = pendingExportForReset
        pendingExportForReset = false
        if (uri != null) {
            viewModel.exportJsonToUri(context, uri) {
                if (fromReset) {
                    exportedBeforeReset = true
                }
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareImportFromUri(context, uri)
        }
    }

    val openBackupTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onAutoBackupFolderSelected(context, uri)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 8.dp,
            bottom = bottomInsetPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "sys-backup") {
            SystemBackupSection(
                state = state,
                onExportJsonClick = { createJsonLauncher.launch(AndroidFileTransfer.defaultJsonFilename()) },
                onShareJsonClick = { viewModel.shareJsonBackup(context) },
                onImportJsonClick = {
                    openJsonLauncher.launch(arrayOf("application/json", "text/plain", "text/html", "*/*"))
                },
                onCopyJsonClick = { viewModel.copyJsonToClipboard(context) },
                onOpenPasteDialogClick = {
                    pasteText = AndroidFileTransfer.readFromClipboard(context).orEmpty()
                    showPasteDialog = true
                },
                onSetAutoBackupEnabled = { viewModel.setAutoBackupEnabled(it) },
                onSelectAutoBackupFolderClick = { openBackupTreeLauncher.launch(null) },
                onTriggerAutoBackupClick = {
                    if (!state.isAutoBackupRunning) {
                        viewModel.triggerAutoBackupNow()
                    }
                }
            )
        }

        item(key = "sys-activity") {
            SystemActivitySection(
                analytics = state.analytics,
                personalRecordsCount = state.personalRecords.totalRecords,
                showAllSessionLogs = showAllSessionLogs,
                onToggleShowAllLogs = { showAllSessionLogs = !showAllSessionLogs },
                onOpenPersonalRecords = { showPersonalRecordsSheet = true },
                onOpenSessionDetail = { selectedDetailLog = it },
                onShareRecapClick = { recapShareLog = it },
                onDeleteLogClick = { pendingDeleteLog = it }
            )
        }

        item(key = "sys-timer-nowbar") {
            SystemTimerAndCoachingSection(
                state = state,
                onSetKeepScreenOn = { viewModel.setKeepScreenOn(it) },
                onSetDeloadConfig = { enabled, mode -> viewModel.setDeloadConfig(enabled, mode) },
                onRequestNotificationPermission = onRequestNotificationPermission,
                onOpenNowBarSettings = { NotificationPermissions.openPromotedOrNotificationSettings(context) }
            )
        }

        item(key = "sys-health-connect") {
            SystemHealthConnectSection(
                state = state,
                onSetAutoExportEnabled = { viewModel.setHealthConnectAutoExportEnabled(it) },
                onRequestPermissions = {
                    healthConnectPermissionLauncher.launch(HealthConnectManager.REQUIRED_PERMISSIONS)
                },
                onExportLatestClick = {
                    if (!state.isHealthConnectExporting) {
                        viewModel.exportLatestSessionToHealthConnect()
                    }
                },
                onOpenSettingsOrInstall = { HealthConnectManager.openHealthConnectSettingsOrInstall(context) }
            )
        }

        item(key = "sys-volume") {
            SystemWeeklyVolumeSection(weeklyVolume = state.analytics.weeklyVolume)
        }

        item(key = "sys-biomechanics") {
            SystemBiomechanicsSection()
        }

        item(key = "sys-reset") {
            SystemResetSection(
                onRequestResetClick = {
                    exportedBeforeReset = false
                    resetAckChecked = false
                    resetStep = 1
                }
            )
        }

        item(key = "sys-footer") {
            Text(
                text = "PPLU Native v${BuildConfig.VERSION_NAME} • ${BuildConfig.APPLICATION_ID} • Room SQLite",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianColors.TextMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }

    if (showPasteDialog) {
        PasteJsonDialog(
            pasteText = pasteText,
            onPasteTextChange = { pasteText = it },
            onAnalyze = {
                showPasteDialog = false
                viewModel.prepareImportFromRawText(pasteText)
            },
            onDismiss = { showPasteDialog = false }
        )
    }

    state.pendingImport?.let { prepared ->
        ImportConfirmationDialog(
            prepared = prepared,
            onConfirm = { mode -> viewModel.confirmPendingImport(mode) },
            onDismiss = { viewModel.dismissPendingImport() }
        )
    }

    pendingDeleteLog?.let { targetLog ->
        DeleteSessionLogDialog(
            targetLog = targetLog,
            onConfirm = {
                viewModel.deleteSessionLog(targetLog)
                pendingDeleteLog = null
            },
            onDismiss = { pendingDeleteLog = null }
        )
    }

    selectedDetailLog?.let { detailLog ->
        val detail = remember(detailLog, state.snapshot) {
            WorkoutAnalyticsEngine.buildSessionDetail(state.snapshot, detailLog)
        }
        SessionDetailBottomSheet(
            detail = detail,
            onShareRecapClick = {
                selectedDetailLog = null
                recapShareLog = detailLog
            },
            onDismiss = { selectedDetailLog = null }
        )
    }

    if (showPersonalRecordsSheet) {
        PersonalRecordsBottomSheet(
            summary = state.personalRecords,
            onDismiss = { showPersonalRecordsSheet = false }
        )
    }

    recapShareLog?.let { recapLog ->
        RecapStoryBottomSheet(
            log = recapLog,
            streakWeeks = state.analytics.streakWeeks,
            isJustArchived = false,
            onDismiss = { recapShareLog = null }
        )
    }

    if (resetStep == 1) {
        ResetExportStepDialog(
            exportedBeforeReset = exportedBeforeReset,
            onExportClick = {
                pendingExportForReset = true
                createJsonLauncher.launch(AndroidFileTransfer.defaultJsonFilename())
            },
            onContinue = {
                resetAckChecked = false
                resetStep = 2
            },
            onDismiss = { resetStep = 0 }
        )
    } else if (resetStep == 2) {
        ResetFinalConfirmDialog(
            checked = resetAckChecked,
            onCheckedChange = { resetAckChecked = it },
            onConfirmReset = {
                resetStep = 0
                resetAckChecked = false
                viewModel.resetAllWorkoutData()
            },
            onBack = { resetStep = 1 },
            onDismiss = {
                resetStep = 0
                resetAckChecked = false
            }
        )
    }
}
