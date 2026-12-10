package com.basicfit.pplu.ui.system

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.basicfit.pplu.data.prefs.AutoBackupSettings
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.AnalyticsDashboard
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.timer.NotificationPermissionStatus
import com.basicfit.pplu.platform.timer.NotificationPermissions
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SystemUiState(
    val keepScreenOn: Boolean = false,
    val notifStatus: NotificationPermissionStatus = NotificationPermissionStatus(),
    val pendingImport: PreparedImport? = null,
    val totalRecords: Int = 0,
    val totalHistoryEntries: Int = 0,
    val lastUpdatedAt: Long = 0L,
    val analytics: AnalyticsDashboard = WorkoutAnalyticsEngine.computeDashboard(
        BackupMigrator.createEmptySnapshot(),
        System.currentTimeMillis()
    ),
    val autoBackup: AutoBackupSettings = AutoBackupSettings(),
    val isAutoBackupRunning: Boolean = false,
    val deloadConfig: DeloadConfig = DeloadConfig()
)

class SystemViewModel(
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore,
    private val autoBackupManager: AutoBackupManager? = null
) : ViewModel() {

    private val notifStatusState = MutableStateFlow(NotificationPermissionStatus())
    private val pendingImportState = MutableStateFlow<PreparedImport?>(null)
    private val autoBackupRunningState = MutableStateFlow(false)

    private val _messages = MutableSharedFlow<UiSnackbarMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiSnackbarMessage> = _messages.asSharedFlow()

    private fun emitMessage(text: String) {
        _messages.tryEmit(UiSnackbarMessage(text))
    }

    private data class RightSysInputs(
        val notifStatus: NotificationPermissionStatus,
        val pendingImport: PreparedImport?,
        val isAutoBackupRunning: Boolean,
        val deloadConfig: DeloadConfig
    )

    val uiState: StateFlow<SystemUiState> = combine(
        combine(
            repository.snapshotFlow,
            preferencesStore.keepScreenOn,
            preferencesStore.autoBackupSettings
        ) { snapshot, keepScreenOn, autoBackup ->
            Triple(snapshot, keepScreenOn, autoBackup)
        },
        combine(
            notifStatusState,
            pendingImportState,
            autoBackupRunningState,
            preferencesStore.deloadConfig
        ) { notifStatus, pendingImport, isAutoBackupRunning, deloadConfig ->
            RightSysInputs(notifStatus, pendingImport, isAutoBackupRunning, deloadConfig)
        }
    ) { left, right ->
        val (snapshot, keepScreenOn, autoBackup) = left
        SystemUiState(
            keepScreenOn = keepScreenOn,
            notifStatus = right.notifStatus,
            pendingImport = right.pendingImport,
            totalRecords = snapshot.records.size,
            totalHistoryEntries = snapshot.records.values.sumOf { it.history.size },
            lastUpdatedAt = snapshot.updatedAt,
            analytics = WorkoutAnalyticsEngine.computeDashboard(snapshot, System.currentTimeMillis()),
            autoBackup = autoBackup,
            isAutoBackupRunning = right.isAutoBackupRunning,
            deloadConfig = right.deloadConfig
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SystemUiState()
    )

    fun refreshNotificationStatus(context: Context) {
        notifStatusState.value = NotificationPermissions.getStatus(context)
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

    fun setDeloadConfig(enabled: Boolean, mode: DeloadMode) {
        viewModelScope.launch {
            preferencesStore.setDeloadConfig(enabled, mode)
            if (enabled) {
                val modeLabel = if (mode == DeloadMode.LOAD_MINUS_15) "-15 % charge" else "-1 série"
                emitMessage("Mode Semaine Deload activé ($modeLabel)")
            } else {
                emitMessage("Mode Semaine Deload désactivé")
            }
        }
    }

    fun exportJsonToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) { repository.exportJsonSnapshot(prettyPrint = true) }
            val result = withContext(Dispatchers.IO) { AndroidFileTransfer.writeTextToUri(context, uri, json) }
            emitMessage(
                if (result.isSuccess) "Sauvegarde JSON enregistrée"
                else "Échec de l'enregistrement : ${result.exceptionOrNull()?.message}"
            )
        }
    }

    fun shareJsonBackup(context: Context) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) { repository.exportJsonSnapshot(prettyPrint = true) }
            runCatching {
                AndroidFileTransfer.shareJsonFile(context, json)
            }.onFailure {
                emitMessage("Impossible d'ouvrir le partage : ${it.message}")
            }
        }
    }

    fun copyJsonToClipboard(context: Context) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) { repository.exportJsonSnapshot(prettyPrint = false) }
            AndroidFileTransfer.copyToClipboard(context, "Sauvegarde PPLU", json)
            emitMessage("Code JSON copié dans le presse-papiers")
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
            repository.importPreparedBackup(prepared, mode)
            pendingImportState.value = null
            emitMessage(
                if (mode == ImportMode.REPLACE) {
                    if (prepared.preview.migratedFromV5) "Sauvegarde v${prepared.preview.sourceVersion} migrée vers v7 et importée dans Room"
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
            _messages.tryEmit(
                UiSnackbarMessage(
                    message = "Séance du ${log.dateLabel} retirée du journal",
                    actionLabel = "Annuler",
                    onAction = {
                        viewModelScope.launch {
                            repository.restoreSessionLog(log)
                            emitMessage("Séance restaurée dans le journal")
                        }
                    }
                )
            )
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
        private val autoBackupManager: AutoBackupManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SystemViewModel(repository, preferencesStore, autoBackupManager) as T
        }
    }
}
