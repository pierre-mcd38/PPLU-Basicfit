package com.basicfit.pplu.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.ArchivePreview
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerState
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class WorkoutUiState(
    val snapshot: BackupSnapshot = BackupMigrator.createEmptySnapshot(),
    val activeProgram: TrainingProgram = TrainingProgram.PPL_U,
    val activeWorkoutIdx: Int = 0,
    val isScreenMode: Boolean = false,
    val keepScreenOn: Boolean = false,
    val timerState: RestTimerState = RestTimerState(),
    val sessionStats: SessionStats = SessionStats(0, 18, 0, null),
    val isCustomOrder: Boolean = false,
    val plateBarWeights: Map<EquipmentBarCategory, Double> = EquipmentBarCategory.entries.associateWith { it.defaultBarKg },
    val deloadConfig: DeloadConfig = DeloadConfig(),
    val deloadCompletion: DeloadCompletionStatus = DeloadCompletionStatus(),
    val timerAlerts: TimerAlertSettings = TimerAlertSettings()
)

class WorkoutViewModel(
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore,
    private val timerController: RestTimerController,
    private val autoBackupManager: AutoBackupManager? = null,
    private val healthConnectManager: HealthConnectManager? = null,
    private val onWidgetRefresh: (suspend () -> Unit)? = null
) : ViewModel() {

    private val selectedTabState = MutableStateFlow(0)
    private val screenModeState = MutableStateFlow(false)
    private val pendingEdits = LinkedHashMap<String, Pair<Job, suspend () -> Unit>>()

    private val minuteTickerFlow = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(20_000L)
        }
    }

    private val _messages = MutableSharedFlow<UiSnackbarMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiSnackbarMessage> = _messages.asSharedFlow()

    private val _historySheetMessages = MutableSharedFlow<UiSnackbarMessage>(extraBufferCapacity = 4)
    val historySheetMessages: SharedFlow<UiSnackbarMessage> = _historySheetMessages.asSharedFlow()

    private val _requestNotificationPermission = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val requestNotificationPermission: SharedFlow<Unit> = _requestNotificationPermission.asSharedFlow()

    private val _archivedSessionRecap = MutableSharedFlow<WorkoutSessionLog>(extraBufferCapacity = 4)
    val archivedSessionRecap: SharedFlow<WorkoutSessionLog> = _archivedSessionRecap.asSharedFlow()

    private fun emitMessage(text: String) {
        _messages.tryEmit(UiSnackbarMessage(text))
    }

    private data class LeftUiInputs(
        val snapshot: BackupSnapshot,
        val tabIdx: Int,
        val screenMode: Boolean,
        val timerAlerts: TimerAlertSettings,
        val activeProgram: TrainingProgram
    )

    private data class RightUiInputs(
        val keepScreenOn: Boolean,
        val timerState: RestTimerState,
        val nowMs: Long,
        val plateBarWeights: Map<EquipmentBarCategory, Double>,
        val deloadConfig: DeloadConfig
    )

    val uiState: StateFlow<WorkoutUiState> = combine(
        combine(
            repository.snapshotFlow,
            selectedTabState,
            screenModeState,
            preferencesStore.timerAlertSettings,
            preferencesStore.activeProgram
        ) { snapshot, tabIdx, screenMode, timerAlerts, activeProgram ->
            LeftUiInputs(snapshot, tabIdx, screenMode, timerAlerts, activeProgram)
        },
        combine(
            preferencesStore.keepScreenOn,
            timerController.state,
            minuteTickerFlow,
            preferencesStore.plateBarWeights,
            preferencesStore.deloadConfig
        ) { keepScreenOn, timerState, nowMs, plateBarWeights, deloadConfig ->
            RightUiInputs(keepScreenOn, timerState, nowMs, plateBarWeights, deloadConfig)
        }
    ) { left, right ->
        val snapshot = left.snapshot
        val activeProgram = left.activeProgram
        val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
        val tabIdx = left.tabIdx
        val screenMode = left.screenMode

        val safeWorkoutIdx = if (tabIdx in programIndices) tabIdx else programIndices.first()
        val order = snapshot.exerciseOrder[safeWorkoutIdx.toString()] ?: PpluProgram.defaultOrder(safeWorkoutIdx)
        val isCustomOrd = order != PpluProgram.defaultOrder(safeWorkoutIdx)
        val stats = SetValidationEngine.computeSessionStats(snapshot, safeWorkoutIdx, right.nowMs, right.deloadConfig)
        val deloadCompletion = WorkoutAnalyticsEngine.evaluateDeloadCompletion(
            snapshot = snapshot,
            deload = right.deloadConfig,
            nowMs = right.nowMs,
            cycleSessionsThreshold = programIndices.size
        )

        WorkoutUiState(
            snapshot = snapshot,
            activeProgram = activeProgram,
            activeWorkoutIdx = safeWorkoutIdx,
            isScreenMode = screenMode,
            keepScreenOn = right.keepScreenOn,
            timerState = right.timerState,
            sessionStats = stats,
            isCustomOrder = isCustomOrd,
            plateBarWeights = right.plateBarWeights,
            deloadConfig = right.deloadConfig,
            deloadCompletion = deloadCompletion,
            timerAlerts = left.timerAlerts
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutUiState()
    )

    suspend fun resolveInitialTab(): Int {
        val snapshot = repository.getSnapshot()
        val lastTab = preferencesStore.lastTabIndex.first()
        val activeProgram = preferencesStore.activeProgram.first()
        return WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(
            snapshot = snapshot,
            lastSavedTab = lastTab,
            nowMs = System.currentTimeMillis(),
            activeProgram = activeProgram
        )
    }

    fun persistSelectedTab(tabIdx: Int) {
        viewModelScope.launch {
            preferencesStore.setLastTabIndex(tabIdx)
        }
    }

    fun selectWorkout(workoutIdx: Int) {
        selectedTabState.value = workoutIdx.coerceIn(0, PpluProgram.allWorkouts.lastIndex)
    }

    fun toggleScreenMode() {
        val next = !screenModeState.value
        screenModeState.value = next
        emitMessage(if (next) "Mode Screen 1 écran activé" else "Mode saisie rétabli")
    }

    fun toggleKeepScreenOn() {
        viewModelScope.launch {
            val next = !uiState.value.keepScreenOn
            preferencesStore.setKeepScreenOn(next)
            emitMessage(
                if (next) "Écran maintenu allumé pour la séance"
                else "Extinction automatique d'écran rétablie"
            )
        }
    }

    fun setVariant(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.setVariant(workoutIdx, origIdx, variantIdx)
            onWidgetRefresh?.invoke()
        }
    }

    fun moveExercise(workoutIdx: Int, posIdx: Int, delta: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            if (repository.moveExerciseOrder(workoutIdx, posIdx, delta)) {
                emitMessage("Ordre des exercices ajusté")
            }
        }
    }

    fun resetOrder(workoutIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.resetWorkoutOrder(workoutIdx)
            emitMessage("Ordre initial rétabli")
        }
    }

    fun updateSetMetric(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        setIdx: Int,
        kg: String? = null,
        reps: String? = null,
        immediate: Boolean = false
    ) {
        val editKey = buildString {
            append("set_")
            append(workoutIdx).append('_')
            append(origIdx).append('_')
            append(variantIdx).append('_')
            append(setIdx).append('_')
            append(if (kg != null) "kg" else "reps")
        }
        if (immediate) {
            pendingEdits.remove(editKey)?.first?.cancel()
            viewModelScope.launch {
                repository.updateSetMetric(workoutIdx, origIdx, variantIdx, setIdx, kg, reps)
                onWidgetRefresh?.invoke()
            }
        } else {
            scheduleDebouncedEdit(editKey) {
                repository.updateSetMetric(workoutIdx, origIdx, variantIdx, setIdx, kg, reps)
                onWidgetRefresh?.invoke()
            }
        }
    }

    fun setPlateBarWeight(category: EquipmentBarCategory, weightKg: Double) {
        viewModelScope.launch {
            preferencesStore.setPlateBarWeight(category, weightKg)
        }
    }

    fun applyWeightToOpenSets(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        weightKg: String
    ) {
        viewModelScope.launch {
            flushPendingEdits()
            val updatedCount = repository.applyWeightToOpenSets(workoutIdx, origIdx, variantIdx, weightKg)
            if (updatedCount > 0) {
                onWidgetRefresh?.invoke()
                emitMessage("Charge $weightKg kg appliquée aux séries")
            } else {
                emitMessage("Toutes les séries sont déjà validées")
            }
        }
    }

    fun toggleSetDone(workoutIdx: Int, origIdx: Int, variantIdx: Int, setIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val res = repository.toggleSetDone(workoutIdx, origIdx, variantIdx, setIdx) ?: return@launch
            if (res.shouldStartRestTimer) {
                maybeRequestNotificationPermission()
                timerController.start(res.restSec)
                val ex = PpluProgram.exerciseAt(workoutIdx, origIdx)
                val variant = ex?.variants?.getOrNull(variantIdx)
                emitMessage("Série S${setIdx + 1} validée • Repos ${ex?.effectiveRest(variant).orEmpty()} lancé")
            }
            onWidgetRefresh?.invoke()
        }
    }

    fun setPulleyRatio(workoutIdx: Int, origIdx: Int, variantIdx: Int, ratio: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val convertedCount = repository.setPulleyRatio(workoutIdx, origIdx, variantIdx, ratio)
            val suffix = if (convertedCount > 0) " (saisie convertie)" else ""
            emitMessage(
                if (ratio == 2) "Poulie Double (2:1) • Charges adaptées ×2$suffix"
                else "Poulie Simple (1:1) • Charge directe$suffix"
            )
        }
    }

    fun updateNote(workoutIdx: Int, origIdx: Int, variantIdx: Int, note: String) {
        val editKey = "note_${workoutIdx}_${origIdx}_${variantIdx}"
        scheduleDebouncedEdit(editKey) {
            repository.updateNote(workoutIdx, origIdx, variantIdx, note)
        }
    }

    fun setCurrentFeeling(workoutIdx: Int, origIdx: Int, variantIdx: Int, feeling: EffortFeeling?) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.setCurrentFeeling(workoutIdx, origIdx, variantIdx, feeling)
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
                emitMessage("Mode Semaine Deload terminé • Reprise normale")
            }
        }
    }

    fun prefillFromLastSession(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val (ok, converted) = repository.prefillFromLastSession(workoutIdx, origIdx, variantIdx)
            if (!ok) {
                emitMessage("Aucune séance précédente pour cette variante")
            } else {
                emitMessage(
                    if (converted) "Charges pré-remplies et converties"
                    else "Charges pré-remplies"
                )
            }
        }
    }

    fun applyProgressionTarget(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val (applied, converted) = repository.applyProgressionTarget(
                workoutIdx,
                origIdx,
                variantIdx,
                uiState.value.deloadConfig
            )
            if (!applied) {
                emitMessage("Toutes les séries sont déjà validées ou objectif indisponible")
            } else {
                onWidgetRefresh?.invoke()
                emitMessage(
                    if (converted) "Objectif du coach appliqué (poulie convertie)"
                    else "Objectif du coach appliqué"
                )
            }
        }
    }

    fun clearCurrentSets(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val previousSets = repository.clearCurrentSets(workoutIdx, origIdx, variantIdx)
            onWidgetRefresh?.invoke()
            if (SetValidationEngine.hasAnyCurrentSetData(previousSets)) {
                _messages.tryEmit(
                    UiSnackbarMessage(
                        message = "Saisie du jour effacée",
                        actionLabel = "Annuler",
                        onAction = {
                            viewModelScope.launch {
                                repository.restoreCurrentSets(workoutIdx, origIdx, variantIdx, previousSets)
                                onWidgetRefresh?.invoke()
                                emitMessage("Saisie restaurée")
                            }
                        }
                    )
                )
            }
        }
    }

    fun restoreHistoryEntry(workoutIdx: Int, origIdx: Int, variantIdx: Int, historyIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val (date, converted) = repository.restoreHistoryEntry(workoutIdx, origIdx, variantIdx, historyIdx)
            if (date != null) {
                emitMessage(
                    if (converted) "Séance du $date copiée et convertie"
                    else "Séance du $date copiée"
                )
            }
        }
    }

    fun deleteHistoryEntry(workoutIdx: Int, origIdx: Int, variantIdx: Int, historyIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val removed = repository.deleteHistoryEntry(workoutIdx, origIdx, variantIdx, historyIdx)
                ?: return@launch
            _historySheetMessages.tryEmit(
                UiSnackbarMessage(
                    message = "Entrée du ${removed.date} supprimée",
                    actionLabel = "Annuler",
                    onAction = {
                        viewModelScope.launch {
                            repository.insertHistoryEntry(workoutIdx, origIdx, variantIdx, historyIdx, removed)
                            _historySheetMessages.tryEmit(UiSnackbarMessage("Entrée du ${removed.date} restaurée"))
                        }
                    }
                )
            )
        }
    }

    fun resetSessionTimer(workoutIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.resetSessionTimer(workoutIdx)
            onWidgetRefresh?.invoke()
            emitMessage("Durée de séance réinitialisée")
        }
    }

    fun getArchivePreview(workoutIdx: Int): ArchivePreview =
        SetValidationEngine.computeArchivePreview(uiState.value.snapshot, workoutIdx, uiState.value.deloadConfig)

    fun archiveSession(workoutIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val deload = uiState.value.deloadConfig
            val res = repository.archiveWorkoutSession(workoutIdx, deload)
            val shortName = PpluProgram.workoutAt(workoutIdx)?.shortTab ?: ""
            if (res.archivedExercisesCount == 0) {
                emitMessage("Saisissez au moins une série avant d'archiver")
            } else {
                timerController.stop()
                val prSuffix = res.createdLog?.prCount?.takeIf { it > 0 }?.let { " • $it PR" }.orEmpty()
                val deloadSuffix = if (deload.enabled) " • Deload" else ""
                emitMessage("Séance $shortName archivée (${res.archivedExercisesCount} exo(s)$prSuffix$deloadSuffix)")
                res.createdLog?.let { createdLog ->
                    _archivedSessionRecap.tryEmit(createdLog)
                    launch {
                        healthConnectManager?.exportSession(createdLog, onlyIfAutoEnabled = true)
                    }
                }
                onWidgetRefresh?.invoke()
                autoBackupManager?.backupNow(onlyIfEnabled = true)
            }
        }
    }

    private fun scheduleDebouncedEdit(key: String, writeAction: suspend () -> Unit) {
        pendingEdits[key]?.first?.cancel()
        val job = viewModelScope.launch {
            delay(EDIT_DEBOUNCE_MS)
            pendingEdits.remove(key)
            writeAction()
        }
        pendingEdits[key] = job to writeAction
    }

    private suspend fun flushPendingEdits() {
        if (pendingEdits.isEmpty()) return
        val actions = pendingEdits.values.map { (job, action) ->
            job.cancel()
            action
        }
        pendingEdits.clear()
        actions.forEach { it() }
    }

    override fun onCleared() {
        if (pendingEdits.isNotEmpty()) {
            val actions = pendingEdits.values.map { (job, action) ->
                job.cancel()
                action
            }
            pendingEdits.clear()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                actions.forEach { runCatching { it() } }
            }
        }
        super.onCleared()
    }

    private fun maybeRequestNotificationPermission() {
        val alerts = uiState.value.timerAlerts
        if (alerts.doneNotificationEnabled || alerts.liveNotificationEnabled) {
            _requestNotificationPermission.tryEmit(Unit)
        }
    }

    fun startRestTimer(seconds: Int) {
        maybeRequestNotificationPermission()
        timerController.start(seconds)
    }

    fun toggleTimerPlayPause() {
        maybeRequestNotificationPermission()
        timerController.togglePlayPause()
    }

    fun adjustRestTimer(deltaSec: Int) {
        maybeRequestNotificationPermission()
        timerController.adjust(deltaSec)
    }

    fun stopRestTimer() {
        timerController.stop()
    }

    class Factory(
        private val repository: WorkoutRepository,
        private val preferencesStore: UserPreferencesStore,
        private val timerController: RestTimerController,
        private val autoBackupManager: AutoBackupManager? = null,
        private val healthConnectManager: HealthConnectManager? = null,
        private val onWidgetRefresh: (suspend () -> Unit)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkoutViewModel(
                repository = repository,
                preferencesStore = preferencesStore,
                timerController = timerController,
                autoBackupManager = autoBackupManager,
                healthConnectManager = healthConnectManager,
                onWidgetRefresh = onWidgetRefresh
            ) as T
        }
    }

    private companion object {
        const val EDIT_DEBOUNCE_MS = 250L
    }
}
