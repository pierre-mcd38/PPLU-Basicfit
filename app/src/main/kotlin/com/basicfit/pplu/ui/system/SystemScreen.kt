package com.basicfit.pplu.ui.system

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.basicfit.pplu.BuildConfig
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VariantPersonalRecord
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.timer.NotificationPermissions
import com.basicfit.pplu.ui.components.HistoryBottomSheet
import com.basicfit.pplu.ui.story.RecapStoryBottomSheet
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
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var showAllSessionLogs by remember { mutableStateOf(false) }
    var pendingDeleteLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var selectedDetailLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var showPersonalRecordsSheet by remember { mutableStateOf(false) }
    var selectedPrRecord by remember { mutableStateOf<VariantPersonalRecord?>(null) }
    var recapShareLog by remember { mutableStateOf<WorkoutSessionLog?>(null) }
    var pendingProgramSwitch by remember { mutableStateOf<TrainingProgram?>(null) }
    var activeSubTab by rememberSaveable { mutableStateOf(SystemSubTab.TRACKING) }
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

    Column(modifier = modifier.fillMaxSize()) {
        SystemSubTabBar(
            activeSubTab = activeSubTab,
            onSelectSubTab = { activeSubTab = it },
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 4.dp,
                bottom = bottomInsetPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (activeSubTab == SystemSubTab.TRACKING) {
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

                item(key = "sys-weekly-trend") {
                    SystemWeeklyTrendSection(weeklyTrend = state.analytics.weeklyTrend)
                }

                item(key = "sys-volume") {
                    SystemWeeklyVolumeSection(
                        weeklyVolume = state.analytics.weeklyVolume,
                        activeProgram = state.activeProgram
                    )
                }

                item(key = "sys-biomechanics") {
                    SystemBiomechanicsSection()
                }
            } else {
                item(key = "sys-program") {
                    SystemTrainingProgramSection(
                        activeProgram = state.activeProgram,
                        onSelectProgram = { target ->
                            pendingProgramSwitch = target
                        }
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
                                "Code JSON copié dans le presse-papiers",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        },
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

    pendingProgramSwitch?.let { targetProgram ->
        ProgramSwitchConfirmationDialog(
            currentProgram = state.activeProgram,
            targetProgram = targetProgram,
            onConfirm = {
                viewModel.setActiveProgram(targetProgram)
                pendingProgramSwitch = null
            },
            onDismiss = { pendingProgramSwitch = null }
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

    if (showPersonalRecordsSheet && selectedPrRecord == null) {
        PersonalRecordsBottomSheet(
            summary = state.personalRecords,
            onSelectRecord = { selectedPrRecord = it },
            onDismiss = { showPersonalRecordsSheet = false }
        )
    }

    selectedPrRecord?.let { pr ->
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
                onDismiss = { selectedPrRecord = null }
            )
        }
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SystemSubTabPill(
                icon = Icons.Rounded.Insights,
                label = "Suivi",
                selected = activeSubTab == SystemSubTab.TRACKING,
                activeColor = ObsidianColors.PrimaryLight,
                activeBg = ObsidianColors.PrimaryContainer,
                onClick = { onSelectSubTab(SystemSubTab.TRACKING) },
                modifier = Modifier.weight(1f)
            )
            SystemSubTabPill(
                icon = Icons.Rounded.Tune,
                label = "Réglages",
                selected = activeSubTab == SystemSubTab.SETTINGS,
                activeColor = ObsidianColors.InfoLight,
                activeBg = ObsidianColors.InfoContainer,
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
    activeColor: Color,
    activeBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) activeBg else Color.Transparent,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) activeColor else ObsidianColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = " $label",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                color = if (selected) activeColor else ObsidianColors.TextSecondary
            )
        }
    }
}
