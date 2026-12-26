package com.basicfit.pplu.ui.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.basicfit.pplu.data.prefs.AutoBackupSettings
import com.basicfit.pplu.data.prefs.HealthConnectSettings
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PersonalRecordsSummary
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.health.HealthConnectStatus
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.timer.NotificationPermissionStatus
import com.basicfit.pplu.platform.timer.NotificationPermissions
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SystemUiState(
    val activeProgram: TrainingProgram = TrainingProgram.PPL_U,
    val keepScreenOn: Boolean = false,
    val notifStatus: NotificationPermissionStatus = NotificationPermissionStatus(),
    val pendingImport: PreparedImport? = null,
    val totalRecords: Int = 0,
    val totalHistoryEntries: Int = 0,
    val lastUpdatedAt: Long = 0L,
    val snapshot: BackupSnapshot = BackupMigrator.createEmptySnapshot(),
    val analytics: AnalyticsDashboard = WorkoutAnalyticsEngine.computeDashboard(
        BackupMigrator.createEmptySnapshot(),
        System.currentTimeMillis()
    ),
    val personalRecords: PersonalRecordsSummary = PersonalRecordsSummary(),
    val autoBackup: AutoBackupSettings = AutoBackupSettings(),
    val isAutoBackupRunning: Boolean = false,
    val deloadConfig: DeloadConfig = DeloadConfig(),
    val healthConnectStatus: HealthConnectStatus = HealthConnectStatus(),
    val healthConnectSettings: HealthConnectSettings = HealthConnectSettings(),
    val isHealthConnectExporting: Boolean = false,
    val timerAlerts: TimerAlertSettings = TimerAlertSettings()
)

class SystemViewModel(
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore,
    private val autoBackupManager: AutoBackupManager? = null,
    private val healthConnectManager: HealthConnectManager? = null,
    private val timerController: RestTimerController? = null,
    private val onWidgetRefresh: (suspend () -> Unit)? = null,
    private val onShortcutsSync: ((TrainingProgram) -> Unit)? = null
) : ViewModel() {

    private val notifStatusState = MutableStateFlow(NotificationPermissionStatus())
    private val pendingImportState = MutableStateFlow<PreparedImport?>(null)
    private val autoBackupRunningState = MutableStateFlow(false)
    private val healthConnectStatusState = MutableStateFlow(HealthConnectStatus())
    private val healthConnectExportingState = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<UiSnackbarMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiSnackbarMessage> = _messages.asSharedFlow()

    private fun emitMessage(text: String) {
        _messages.tryEmit(UiSnackbarMessage(text))
    }

    private data class RightSysInputs(
        val notifStatus: NotificationPermissionStatus,
        val pendingImport: PreparedImport?,
        val isAutoBackupRunning: Boolean,
        val deloadConfig: DeloadConfig,
        val healthConnectStatus: HealthConnectStatus,
        val healthConnectSettings: HealthConnectSettings,
        val isHealthConnectExporting: Boolean,
        val timerAlerts: TimerAlertSettings
    )

    private data class LeftSysInputs(
        val snapshot: BackupSnapshot,
        val keepScreenOn: Boolean,
        val autoBackup: AutoBackupSettings,
        val activeProgram: TrainingProgram
    )

    val uiState: StateFlow<SystemUiState> = combine(
        combine(
            repository.snapshotFlow,
            preferencesStore.keepScreenOn,
            preferencesStore.autoBackupSettings,
            preferencesStore.activeProgram
        ) { snapshot, keepScreenOn, autoBackup, activeProgram ->
            LeftSysInputs(snapshot, keepScreenOn, autoBackup, activeProgram)
        },
        combine(
            combine(
                notifStatusState,
                pendingImportState,
                autoBackupRunningState,
                preferencesStore.deloadConfig
            ) { notifStatus, pendingImport, isAutoBackupRunning, deloadConfig ->
                listOf(notifStatus, pendingImport, isAutoBackupRunning, deloadConfig)
            },
            combine(
                healthConnectStatusState,
                preferencesStore.healthConnectSettings,
                healthConnectExportingState,
                preferencesStore.timerAlertSettings
            ) { hcStatus, hcSettings, hcExporting, timerAlerts ->
                listOf(hcStatus, hcSettings, hcExporting, timerAlerts)
            }
        ) { a, hc ->
            RightSysInputs(
                notifStatus = a[0] as NotificationPermissionStatus,
                pendingImport = a[1] as PreparedImport?,
                isAutoBackupRunning = a[2] as Boolean,
                deloadConfig = a[3] as DeloadConfig,
                healthConnectStatus = hc[0] as HealthConnectStatus,
                healthConnectSettings = hc[1] as HealthConnectSettings,
                isHealthConnectExporting = hc[2] as Boolean,
                timerAlerts = hc[3] as TimerAlertSettings
            )
        }
    ) { left, right ->
        val snapshot = left.snapshot
        val activeProgram = left.activeProgram
        SystemUiState(
            activeProgram = activeProgram,
            keepScreenOn = left.keepScreenOn,
            notifStatus = right.notifStatus,
            pendingImport = right.pendingImport,
            totalRecords = snapshot.exercisePerformances.size,
            totalHistoryEntries = snapshot.exercisePerformances.values.sumOf { it.history.size },
            lastUpdatedAt = snapshot.updatedAt,
            snapshot = snapshot,
            analytics = WorkoutAnalyticsEngine.computeDashboard(
                snapshot = snapshot,
                nowMs = System.currentTimeMillis(),
                activeProgram = activeProgram
            ),
            personalRecords = WorkoutAnalyticsEngine.computePersonalRecords(
                snapshot = snapshot,
                activeProgram = activeProgram
            ),
            autoBackup = left.autoBackup,
            isAutoBackupRunning = right.isAutoBackupRunning,
            deloadConfig = right.deloadConfig,
            healthConnectStatus = right.healthConnectStatus,
            healthConnectSettings = right.healthConnectSettings,
            isHealthConnectExporting = right.isHealthConnectExporting,
            timerAlerts = right.timerAlerts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SystemUiState()
    )

    fun refreshNotificationStatus(context: Context) {
        notifStatusState.value = NotificationPermissions.getStatus(context)
    }

    fun refreshHealthConnectStatus() {
        val manager = healthConnectManager ?: return
        viewModelScope.launch {
            healthConnectStatusState.value = manager.getStatus()
        }
    }

    fun onHealthConnectPermissionsResult(granted: Set<String>) {
        viewModelScope.launch {
            val allGranted = HealthConnectManager.REQUIRED_PERMISSIONS.all { it in granted }
            refreshHealthConnectStatus()
            if (allGranted) {
                preferencesStore.setHealthConnectAutoExportEnabled(true)
                emitMessage("Health Connect connecté • Export automatique activé")
            } else {
                emitMessage("Permission Health Connect refusée")
            }
        }
    }

    fun setHealthConnectAutoExportEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setHealthConnectAutoExportEnabled(enabled)
            emitMessage(
                if (enabled) "Export Health Connect activé après chaque séance"
                else "Export automatique Health Connect mis en pause"
            )
        }
    }

    fun exportLatestSessionToHealthConnect() {
        val manager = healthConnectManager ?: return
        if (healthConnectExportingState.value) return
        viewModelScope.launch {
            val latest = uiState.value.analytics.recentLogs.firstOrNull()
            if (latest == null) {
                emitMessage("Aucune séance archivée à exporter")
                return@launch
            }
            healthConnectExportingState.value = true
            try {
                val res = withContext(Dispatchers.IO) {
                    manager.exportSession(latest, onlyIfAutoEnabled = false)
                }
                res.onSuccess {
                    emitMessage("Séance du ${latest.dateLabel} exportée vers Health Connect")
                }.onFailure { err ->
                    emitMessage(err.message ?: "Échec de l'export Health Connect")
                }
            } finally {
                healthConnectExportingState.value = false
                refreshHealthConnectStatus()
            }
        }
    }

    fun setActiveProgram(program: TrainingProgram) {
        if (program == uiState.value.activeProgram) return
        viewModelScope.launch {
            preferencesStore.setActiveProgram(program)
            onShortcutsSync?.invoke(program)
            onWidgetRefresh?.invoke()
            autoBackupManager?.backupNow(onlyIfEnabled = true)
            emitMessage("Programme ${program.displayName} activé • Tes données et ta flamme sont conservées")
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setKeepScreenOn(enabled)
            emitMessage(
                if (enabled) "Écran maintenu allumé en séance"
                else "Extinction automatique d'écran rétablie"
            )
        }
    }

    fun setTimerSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setTimerSoundEnabled(enabled)
            emitMessage(
                if (enabled) "Son de fin de repos activé"
                else "Son de fin de repos coupé"
            )
        }
    }

    fun setTimerVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setTimerVibrationEnabled(enabled)
            emitMessage(
                if (enabled) "Vibration de fin de repos activée"
                else "Vibration de fin de repos coupée"
            )
        }
    }

    fun setTimerPreAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setTimerPreAlertEnabled(enabled)
            emitMessage(
                if (enabled) "Pré-alerte -10 s activée"
                else "Pré-alerte -10 s désactivée"
            )
        }
    }

    fun setTimerDoneNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setTimerDoneNotificationEnabled(enabled)
            if (!enabled) {
                timerController?.clearDoneNotification()
            }
            emitMessage(
                if (enabled) "Notification de fin de repos activée"
                else "Notification de fin de repos coupée"
            )
        }
    }

    fun setTimerLiveNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setTimerLiveNotificationEnabled(enabled)
            timerController?.syncLiveNotificationVisibility()
            emitMessage(
                if (enabled) "Chrono en direct / Now Bar activé"
                else "Chrono en direct / Now Bar coupé"
            )
        }
    }

    fun setDeloadConfig(enabled: Boolean, mode: DeloadMode) {
        viewModelScope.launch {
            preferencesStore.setDeloadConfig(enabled, mode)
            onWidgetRefresh?.invoke()
            if (enabled) {
                val modeLabel = if (mode == DeloadMode.LOAD_MINUS_15) "-15 % charge" else "-1 série"
                emitMessage("Mode Semaine Deload activé ($modeLabel)")
            } else {
                emitMessage("Mode Semaine Deload désactivé")
            }
        }
    }

    fun exportJsonToUri(context: Context, uri: Uri, onSuccess: (() -> Unit)? = null) {
        viewModelScope.launch {
            val activeProgram = preferencesStore.activeProgram.first()
            val json = withContext(Dispatchers.IO) {
                repository.exportJsonSnapshot(prettyPrint = true, activeProgram = activeProgram)
            }
            val result = withContext(Dispatchers.IO) { AndroidFileTransfer.writeTextToUri(context, uri, json) }
            if (result.isSuccess) {
                onSuccess?.invoke()
                emitMessage("Sauvegarde JSON enregistrée")
            } else {
                emitMessage("Échec de l'enregistrement : ${result.exceptionOrNull()?.message}")
            }
        }
    }

    fun shareJsonBackup(context: Context) {
        viewModelScope.launch {
            val activeProgram = preferencesStore.activeProgram.first()
            val json = withContext(Dispatchers.IO) {
                repository.exportJsonSnapshot(prettyPrint = true, activeProgram = activeProgram)
            }
            runCatching {
                AndroidFileTransfer.shareJsonFile(context, json)
            }.onFailure {
                emitMessage("Impossible d'ouvrir le partage : ${it.message}")
            }
        }
    }

    fun prepareImportFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) { AndroidFileTransfer.readTextFromUri(context, uri) }
            readResult.onSuccess { raw ->
                prepareImportFromRawText(raw)
            }.onFailure {
                emitMessage("Erreur de lecture du fichier : ${it.message}")
            }
        }
    }

    fun prepareImportFromRawText(rawText: String) {
        val parsed = BackupMigrator.parseAndPrepareImport(rawText)
        parsed.onSuccess { prepared ->
            pendingImportState.value = prepared
        }.onFailure { err ->
            emitMessage(err.message ?: "Code JSON invalide ou corrompu")
        }
    }

    fun dismissPendingImport() {
        pendingImportState.value = null
    }

    fun confirmPendingImport(mode: ImportMode) {
        val prepared = pendingImportState.value ?: return
        viewModelScope.launch {
            val wasEmpty = repository.getSnapshot().updatedAt == 0L
            val imported = repository.importPreparedBackup(prepared, mode)
            if (mode == ImportMode.REPLACE || wasEmpty) {
                val restoredProgram = imported.resolvedActiveProgram()
                preferencesStore.setActiveProgram(restoredProgram)
                onShortcutsSync?.invoke(restoredProgram)
            }
            pendingImportState.value = null
            onWidgetRefresh?.invoke()
            emitMessage(
                if (mode == ImportMode.REPLACE) {
                    if (prepared.preview.migratedFromV5) "Sauvegarde v${prepared.preview.sourceVersion} migrée vers v${BackupSnapshot.CURRENT_SCHEMA_VERSION} et importée dans Room"
                    else "Sauvegarde importée avec succès"
                } else {
                    "Sauvegarde fusionnée sans écraser les données locales"
                }
            )
        }
    }

    fun onAutoBackupFolderSelected(context: Context, uri: Uri) {
        viewModelScope.launch {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val permResult = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            if (permResult.isFailure) {
                emitMessage("Impossible de conserver l'accès à ce dossier")
                return@launch
            }
            val label = AutoBackupManager.extractReadableFolderLabel(uri)
            preferencesStore.setAutoBackupFolder(uri.toString(), label)
            runAutoBackupInternal(
                successMsg = "Dossier configuré ($label) • Sauvegarde test réussie",
                onlyIfEnabled = false
            )
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setAutoBackupEnabled(enabled)
            emitMessage(
                if (enabled) "Auto-sauvegarde activée après chaque séance"
                else "Auto-sauvegarde mise en pause"
            )
        }
    }

    fun triggerAutoBackupNow() {
        viewModelScope.launch {
            runAutoBackupInternal(
                successMsg = "Auto-sauvegarde mise à jour",
                onlyIfEnabled = false
            )
        }
    }

    fun deleteSessionLog(log: WorkoutSessionLog) {
        viewModelScope.launch {
            repository.deleteSessionLog(log.id)
            onWidgetRefresh?.invoke()
            _messages.tryEmit(
                UiSnackbarMessage(
                    message = "Séance du ${log.dateLabel} retirée du journal",
                    actionLabel = "Annuler",
                    onAction = {
                        viewModelScope.launch {
                            repository.restoreSessionLog(log)
                            onWidgetRefresh?.invoke()
                            emitMessage("Séance restaurée dans le journal")
                        }
                    }
                )
            )
        }
    }

    fun resetAllWorkoutData() {
        viewModelScope.launch {
            timerController?.stop()
            repository.resetAllData()
            preferencesStore.resetWorkoutPreferences()
            onShortcutsSync?.invoke(TrainingProgram.PPL_U)
            onWidgetRefresh?.invoke()
            emitMessage("Données d'entraînement et réglages de séance réinitialisés")
        }
    }

    private suspend fun runAutoBackupInternal(successMsg: String, onlyIfEnabled: Boolean) {
        val manager = autoBackupManager ?: return
        autoBackupRunningState.value = true
        try {
            val res = manager.backupNow(onlyIfEnabled = onlyIfEnabled)
            res.onSuccess {
                emitMessage(successMsg)
            }.onFailure { err ->
                emitMessage(err.message ?: "Échec de l'auto-sauvegarde")
            }
        } finally {
            autoBackupRunningState.value = false
        }
    }

    class Factory(
        private val repository: WorkoutRepository,
        private val preferencesStore: UserPreferencesStore,
        private val autoBackupManager: AutoBackupManager? = null,
        private val healthConnectManager: HealthConnectManager? = null,
        private val timerController: RestTimerController? = null,
        private val onWidgetRefresh: (suspend () -> Unit)? = null,
        private val onShortcutsSync: ((TrainingProgram) -> Unit)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SystemViewModel(
                repository = repository,
                preferencesStore = preferencesStore,
                autoBackupManager = autoBackupManager,
                healthConnectManager = healthConnectManager,
                timerController = timerController,
                onWidgetRefresh = onWidgetRefresh,
                onShortcutsSync = onShortcutsSync
            ) as T
        }
    }
}
