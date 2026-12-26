package com.basicfit.pplu.ui.workout

import androidx.compose.runtime.Immutable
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
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerState
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import com.basicfit.pplu.ui.navigation.resolveRecommendedWorkoutTabIdx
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

@Immutable
data class WorkoutUiState(
    val snapshot: BackupSnapshot = BackupMigrator.createEmptySnapshot(),
    val activeProgram: TrainingProgram = TrainingProgram.PPL_U,
    val activeWorkoutIdx: Int = 0,
    val isScreenMode: Boolean = false,
    val keepScreenOn: Boolean = false,
    val sessionStats: SessionStats = SessionStats(0, 18, 0, null),
    val isCustomOrder: Boolean = false,
    val plateBarWeights: Map<EquipmentBarCategory, Double> = EquipmentBarCategory.entries.associateWith { it.defaultBarKg },
    val deloadConfig: DeloadConfig = DeloadConfig(),
    val deloadCompletion: DeloadCompletionStatus = DeloadCompletionStatus(),
    val timerAlerts: TimerAlertSettings = TimerAlertSettings(),
    val recommendedWorkoutTabIdx: Int = 0,
    val archivePreview: ArchivePreview = ArchivePreview(0, 0, 18)
)

class WorkoutViewModel(
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore,
    private val timerController: RestTimerController,
    private val autoBackupManager: AutoBackupManager? = null,
    private val healthConnectManager: HealthConnectManager? = null,
    private val onWidgetRefresh: (suspend () -> Unit)? = null
) : ViewModel() {

    val timerState: StateFlow<RestTimerState> = timerController.state

    private val selectedTabState = MutableStateFlow(0)
    private val screenModeState = MutableStateFlow(false)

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

    val exerciseEditor: WorkoutExerciseEditor = WorkoutExerciseEditor(
        scope = viewModelScope,
        repository = repository,
        preferencesStore = preferencesStore,
        callbacks = WorkoutEditorCallbacks(
            currentDeloadConfig = { uiState.value.deloadConfig },
            onStartRestTimer = ::startRestTimer,
            onWidgetRefresh = onWidgetRefresh,
            onMessage = { _messages.tryEmit(it) },
            onHistoryMessage = { _historySheetMessages.tryEmit(it) }
        )
    )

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
            minuteTickerFlow,
            preferencesStore.plateBarWeights,
            preferencesStore.deloadConfig
        ) { keepScreenOn, nowMs, plateBarWeights, deloadConfig ->
            RightUiInputs(keepScreenOn, nowMs, plateBarWeights, deloadConfig)
        }
    ) { left, right ->
        val snapshot = left.snapshot
        val activeProgram = left.activeProgram
        val programIndices = PpluProgram.workoutIndicesFor(activeProgram)
        val safeWorkoutIdx = if (left.tabIdx in programIndices) left.tabIdx else programIndices.first()
        val order = snapshot.exerciseOrder[safeWorkoutIdx.toString()] ?: PpluProgram.defaultOrder(safeWorkoutIdx)
        val stats = SetValidationEngine.computeSessionStats(snapshot, safeWorkoutIdx, right.nowMs, right.deloadConfig)
        val archivePreview = SetValidationEngine.computeArchivePreview(snapshot, safeWorkoutIdx, right.deloadConfig)
        val recommendedTabIdx = resolveRecommendedWorkoutTabIdx(snapshot, activeProgram, right.nowMs)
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
            isScreenMode = left.screenMode,
            keepScreenOn = right.keepScreenOn,
            sessionStats = stats,
            isCustomOrder = order != PpluProgram.defaultOrder(safeWorkoutIdx),
            plateBarWeights = right.plateBarWeights,
            deloadConfig = right.deloadConfig,
            deloadCompletion = deloadCompletion,
            timerAlerts = left.timerAlerts,
            recommendedWorkoutTabIdx = recommendedTabIdx,
            archivePreview = archivePreview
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

    fun resetSessionTimer(workoutIdx: Int) {
        viewModelScope.launch {
            exerciseEditor.flush()
            repository.resetSessionTimer(workoutIdx)
            onWidgetRefresh?.invoke()
            emitMessage("Durée de séance réinitialisée")
        }
    }

    fun getArchivePreview(workoutIdx: Int): ArchivePreview =
        SetValidationEngine.computeArchivePreview(uiState.value.snapshot, workoutIdx, uiState.value.deloadConfig)

    fun archiveSession(workoutIdx: Int) {
        viewModelScope.launch {
            exerciseEditor.flush()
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

    override fun onCleared() {
        exerciseEditor.flushOnCleared()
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
}
