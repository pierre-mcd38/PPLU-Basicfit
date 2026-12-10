package com.basicfit.pplu.ui.system

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.platform.share.AndroidFileTransfer
import com.basicfit.pplu.platform.timer.NotificationPermissionStatus
import com.basicfit.pplu.platform.timer.NotificationPermissions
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
    val lastUpdatedAt: Long = 0L
)

class SystemViewModel(
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    private val notifStatusState = MutableStateFlow(NotificationPermissionStatus())
    private val pendingImportState = MutableStateFlow<PreparedImport?>(null)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val uiState: StateFlow<SystemUiState> = combine(
        repository.snapshotFlow,
        preferencesStore.keepScreenOn,
        notifStatusState,
        pendingImportState
    ) { snapshot, keepScreenOn, notifStatus, pendingImport ->
        SystemUiState(
            keepScreenOn = keepScreenOn,
            notifStatus = notifStatus,
            pendingImport = pendingImport,
            totalRecords = snapshot.records.size,
            totalHistoryEntries = snapshot.records.values.sumOf { it.history.size },
            lastUpdatedAt = snapshot.updatedAt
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
            _messages.tryEmit(
                if (enabled) "Écran maintenu allumé en séance"
                else "Extinction automatique d'écran rétablie"
            )
        }
    }

    fun exportJsonToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) { repository.exportJsonSnapshot(prettyPrint = true) }
            val result = withContext(Dispatchers.IO) { AndroidFileTransfer.writeTextToUri(context, uri, json) }
            _messages.tryEmit(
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
                _messages.tryEmit("Impossible d'ouvrir le partage : ${it.message}")
            }
        }
    }

    fun copyJsonToClipboard(context: Context) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) { repository.exportJsonSnapshot(prettyPrint = false) }
            AndroidFileTransfer.copyToClipboard(context, "Sauvegarde PPLU", json)
            _messages.tryEmit("Code JSON copié dans le presse-papiers")
        }
    }

    fun prepareImportFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) { AndroidFileTransfer.readTextFromUri(context, uri) }
            readResult.onSuccess { raw ->
                prepareImportFromRawText(raw)
            }.onFailure {
                _messages.tryEmit("Erreur de lecture du fichier : ${it.message}")
            }
        }
    }

    fun prepareImportFromRawText(rawText: String) {
        val parsed = BackupMigrator.parseAndPrepareImport(rawText)
        parsed.onSuccess { prepared ->
            pendingImportState.value = prepared
        }.onFailure { err ->
            _messages.tryEmit(err.message ?: "Code JSON invalide ou corrompu")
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
            _messages.tryEmit(
                if (mode == ImportMode.REPLACE) {
                    if (prepared.preview.migratedFromV5) "Sauvegarde v${prepared.preview.sourceVersion} migrée vers v7 et importée dans Room"
                    else "Sauvegarde importée avec succès"
                } else {
                    "Sauvegarde fusionnée sans écraser les données locales"
                }
            )
        }
    }

    class Factory(
        private val repository: WorkoutRepository,
        private val preferencesStore: UserPreferencesStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SystemViewModel(repository, preferencesStore) as T
        }
    }
}
