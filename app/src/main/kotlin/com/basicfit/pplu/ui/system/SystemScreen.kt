package com.basicfit.pplu.ui.system

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.basicfit.pplu.BuildConfig
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.timer.NotificationPermissions
import com.basicfit.pplu.ui.components.pressScale
import com.basicfit.pplu.ui.theme.ObsidianColors

private enum class SystemSubTab {
    TRACKING,
    SETTINGS
}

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
    var activeSubTab by rememberSaveable { mutableStateOf(SystemSubTab.TRACKING) }
    var showAllSessionLogs by remember { mutableStateOf(false) }
    var pendingProgramSwitch by remember { mutableStateOf<TrainingProgram?>(null) }
    var recapShareLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var modals by remember { mutableStateOf(SystemModalState()) }
    var resetFlow by remember { mutableStateOf(SystemResetFlowState()) }
    var pendingExportForReset by remember { mutableStateOf(false) }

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
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val fromReset = pendingExportForReset
        pendingExportForReset = false
        if (uri != null) {
            viewModel.exportJsonToUri(context, uri) {
                if (fromReset) {
                    resetFlow = resetFlow.copy(exportedBeforeReset = true)
                }
            }
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.prepareImportFromUri(context, uri)
    }

    val openBackupTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) viewModel.onAutoBackupFolderSelected(context, uri)
    }

    Column(modifier = modifier.fillMaxSize()) {
        SystemSubTabBar(
            activeSubTab = activeSubTab,
            onSelectSubTab = { activeSubTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        )

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = bottomInsetPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (activeSubTab == SystemSubTab.TRACKING) {
                item(key = "sys-activity") {
                    SystemActivitySection(
                        analytics = state.analytics,
                        personalRecordsCount = state.personalRecords.totalRecords,
                        showAllSessionLogs = showAllSessionLogs,
                        onToggleShowAllLogs = { showAllSessionLogs = !showAllSessionLogs },
                        onOpenPersonalRecords = { modals = modals.copy(showPersonalRecordsSheet = true) },
                        onOpenSessionDetail = { modals = modals.copy(selectedDetailLog = it) },
                        onShareRecapClick = { recapShareLog = it },
                        onDeleteLogClick = { modals = modals.copy(pendingDeleteLog = it) }
                    )
                }
                item(key = "sys-weekly-trend") {
                    SystemWeeklyTrendSection(weeklyTrend = state.analytics.weeklyTrend)
                }
                item(key = "sys-volume") {
                    SystemWeeklyVolumeSection(
                        weeklyVolume = state.analytics.weeklyVolume,
                        activeProgram = state.activeProgram
                    )
                }
                item(key = "sys-biomechanics") { SystemBiomechanicsSection() }
            } else {
                item(key = "sys-program") {
                    SystemTrainingProgramSection(
                        activeProgram = state.activeProgram,
                        onSelectProgram = { pendingProgramSwitch = it }
                    )
                }
                item(key = "sys-timer-nowbar") {
                    SystemTimerAndCoachingSection(
                        state = state,
                        onSetKeepScreenOn = { viewModel.setKeepScreenOn(it) },
                        onSetDeloadConfig = { enabled, mode -> viewModel.setDeloadConfig(enabled, mode) },
                        onSetTimerSoundEnabled = { viewModel.setTimerSoundEnabled(it) },
                        onSetTimerVibrationEnabled = { viewModel.setTimerVibrationEnabled(it) },
                        onSetTimerDoneNotificationEnabled = { viewModel.setTimerDoneNotificationEnabled(it) },
                        onSetTimerLiveNotificationEnabled = { viewModel.setTimerLiveNotificationEnabled(it) },
                        onSetTimerPreAlertEnabled = { viewModel.setTimerPreAlertEnabled(it) },
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onOpenNowBarSettings = { NotificationPermissions.openPromotedOrNotificationSettings(context) }
                    )
                }
                item(key = "sys-backup") {
                    SystemBackupSection(
                        state = state,
                        onExportJsonClick = { createJsonLauncher.launch(AndroidFileTransfer.defaultJsonFilename()) },
                        onShareJsonClick = { viewModel.shareJsonBackup(context) },
                        onImportJsonClick = {
                            openJsonLauncher.launch(arrayOf("application/json", "text/plain", "text/html", "*/*"))
                        },
                        onCopyJsonClick = {
                            val json = BackupMigrator.encodeToJson(
                                state.snapshot.copy(activeProgram = state.activeProgram.id),
                                prettyPrint = false
                            )
                            AndroidFileTransfer.copyToClipboard(context, "Sauvegarde PPLU", json)
                            android.widget.Toast.makeText(
                                context,
                                "Sauvegarde copiée dans le presse-papiers",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        },
                        onOpenPasteDialogClick = {
                            modals = modals.copy(
                                pasteText = AndroidFileTransfer.readFromClipboard(context).orEmpty(),
                                showPasteDialog = true
                            )
                        },
                        onSetAutoBackupEnabled = { viewModel.setAutoBackupEnabled(it) },
                        onSelectAutoBackupFolderClick = { openBackupTreeLauncher.launch(null) },
                        onTriggerAutoBackupClick = {
                            if (!state.isAutoBackupRunning) viewModel.triggerAutoBackupNow()
                        }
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
                            if (!state.isHealthConnectExporting) viewModel.exportLatestSessionToHealthConnect()
                        },
                        onOpenSettingsOrInstall = { HealthConnectManager.openHealthConnectSettingsOrInstall(context) }
                    )
                }
                item(key = "sys-reset") {
                    SystemResetSection(
                        onRequestResetClick = {
                            resetFlow = SystemResetFlowState(step = 1)
                        }
                    )
                }
                item(key = "sys-footer") {
                    Text(
                        text = "PPLU Basic-Fit v${BuildConfig.VERSION_NAME} • 100 % hors-ligne",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianColors.TextMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }

    SystemModalHost(
        state = state,
        modals = modals,
        resetFlow = resetFlow,
        pendingProgramSwitch = pendingProgramSwitch,
        recapShareLog = recapShareLog,
        onPasteTextChange = { modals = modals.copy(pasteText = it) },
        onAnalyzePaste = {
            val text = modals.pasteText
            modals = modals.copy(showPasteDialog = false)
            viewModel.prepareImportFromRawText(text)
        },
        onDismissPaste = { modals = modals.copy(showPasteDialog = false) },
        onConfirmImport = { viewModel.confirmPendingImport(it) },
        onDismissImport = { viewModel.dismissPendingImport() },
        onConfirmDeleteLog = { targetLog ->
            viewModel.deleteSessionLog(targetLog)
            modals = modals.copy(pendingDeleteLog = null)
        },
        onDismissDeleteLog = { modals = modals.copy(pendingDeleteLog = null) },
        onConfirmProgramSwitch = { targetProgram ->
            viewModel.setActiveProgram(targetProgram)
            pendingProgramSwitch = null
        },
        onDismissProgramSwitch = { pendingProgramSwitch = null },
        onSelectDetailShareRecap = { detailLog ->
            modals = modals.copy(selectedDetailLog = null)
            recapShareLog = detailLog
        },
        onDismissDetail = { modals = modals.copy(selectedDetailLog = null) },
        onSelectPrRecord = { modals = modals.copy(selectedPrRecord = it) },
        onDismissPrSheet = { modals = modals.copy(showPersonalRecordsSheet = false) },
        onDismissPrHistory = { modals = modals.copy(selectedPrRecord = null) },
        onDismissRecapShare = { recapShareLog = null },
        onResetExportClick = {
            pendingExportForReset = true
            createJsonLauncher.launch(AndroidFileTransfer.defaultJsonFilename())
        },
        onResetStepChange = { resetFlow = resetFlow.copy(step = it) },
        onResetAckChange = { resetFlow = resetFlow.copy(ackChecked = it) },
        onConfirmReset = {
            resetFlow = SystemResetFlowState()
            viewModel.resetAllWorkoutData()
        }
    )
}

@Composable
private fun SystemSubTabBar(
    activeSubTab: SystemSubTab,
    onSelectSubTab: (SystemSubTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianColors.Surface,
        border = BorderStroke(1.dp, ObsidianColors.OutlineSubtle)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SystemSubTabPill(
                icon = Icons.Rounded.Insights,
                label = "Suivi",
                selected = activeSubTab == SystemSubTab.TRACKING,
                onClick = { onSelectSubTab(SystemSubTab.TRACKING) },
                modifier = Modifier.weight(1f)
            )
            SystemSubTabPill(
                icon = Icons.Rounded.Tune,
                label = "Réglages",
                selected = activeSubTab == SystemSubTab.SETTINGS,
                onClick = { onSelectSubTab(SystemSubTab.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SystemSubTabPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) ObsidianColors.PrimaryContainer else Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .pressScale(interactionSource)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = " $label",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                color = if (selected) ObsidianColors.PrimaryLight else ObsidianColors.TextSecondary
            )
        }
    }
}
