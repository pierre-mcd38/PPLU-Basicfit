package com.basicfit.pplu.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.ArchivePreview
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerState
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
    val activeWorkoutIdx: Int = 0,
    val isScreenMode: Boolean = false,
    val keepScreenOn: Boolean = false,
    val timerState: RestTimerState = RestTimerState(),
    val sessionStats: SessionStats = SessionStats(0, 18, 0, null),
    val isCustomOrder: Boolean = false
)

class WorkoutViewModel(
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore,
    private val timerController: RestTimerController,
    private val autoBackupManager: AutoBackupManager? = null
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

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _requestNotificationPermission = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val requestNotificationPermission: SharedFlow<Unit> = _requestNotificationPermission.asSharedFlow()

    val uiState: StateFlow<WorkoutUiState> = combine(
        combine(
            repository.snapshotFlow,
            selectedTabState,
            screenModeState
        ) { snapshot, tabIdx, screenMode ->
            Triple(snapshot, tabIdx, screenMode)
        },
        combine(
            preferencesStore.keepScreenOn,
            timerController.state,
            minuteTickerFlow
        ) { keepScreenOn, timerState, nowMs ->
            Triple(keepScreenOn, timerState, nowMs)
        }
    ) { left, right ->
        val (snapshot, tabIdx, screenMode) = left
        val (keepScreenOn, timerState, nowMs) = right

        val safeWorkoutIdx = tabIdx.coerceIn(0, PpluProgram.workouts.lastIndex)
        val order = snapshot.exerciseOrder[safeWorkoutIdx.toString()] ?: PpluProgram.defaultOrder(safeWorkoutIdx)
        val isCustomOrd = order != PpluProgram.defaultOrder(safeWorkoutIdx)
        val stats = SetValidationEngine.computeSessionStats(snapshot, safeWorkoutIdx, nowMs)

        WorkoutUiState(
            snapshot = snapshot,
            activeWorkoutIdx = safeWorkoutIdx,
            isScreenMode = screenMode,
            keepScreenOn = keepScreenOn,
            timerState = timerState,
            sessionStats = stats,
            isCustomOrder = isCustomOrd
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutUiState()
    )

    suspend fun resolveInitialTab(): Int {
        val snapshot = repository.getSnapshot()
        val lastTab = preferencesStore.lastTabIndex.first()
        return WorkoutAnalyticsEngine.suggestInitialWorkoutIdx(
            snapshot = snapshot,
            lastSavedTab = lastTab,
            nowMs = System.currentTimeMillis()
        )
    }

    fun persistSelectedTab(tabIdx: Int) {
        viewModelScope.launch {
            preferencesStore.setLastTabIndex(tabIdx)
        }
    }

    fun selectWorkout(workoutIdx: Int) {
        selectedTabState.value = workoutIdx.coerceIn(0, PpluProgram.workouts.lastIndex)
    }

    fun toggleScreenMode() {
        val next = !screenModeState.value
        screenModeState.value = next
        _messages.tryEmit(if (next) "Mode Screen 1 écran activé" else "Mode saisie rétabli")
    }

    fun toggleKeepScreenOn() {
        viewModelScope.launch {
            val next = !uiState.value.keepScreenOn
            preferencesStore.setKeepScreenOn(next)
            _messages.tryEmit(
                if (next) "Écran maintenu allumé pour la séance"
                else "Extinction automatique d'écran rétablie"
            )
        }
    }

    fun setVariant(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.setVariant(workoutIdx, origIdx, variantIdx)
        }
    }

    fun moveExercise(workoutIdx: Int, posIdx: Int, delta: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            if (repository.moveExerciseOrder(workoutIdx, posIdx, delta)) {
                _messages.tryEmit("Ordre des exercices ajusté")
            }
        }
    }

    fun resetOrder(workoutIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.resetWorkoutOrder(workoutIdx)
            _messages.tryEmit("Ordre initial rétabli")
        }
    }

    fun updateSetMetric(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        setIdx: Int,
        kg: String? = null,
        reps: String? = null
    ) {
        val editKey = buildString {
            append("set_")
            append(workoutIdx).append('_')
            append(origIdx).append('_')
            append(variantIdx).append('_')
            append(setIdx).append('_')
            append(if (kg != null) "kg" else "reps")
        }
        scheduleDebouncedEdit(editKey) {
            repository.updateSetMetric(workoutIdx, origIdx, variantIdx, setIdx, kg, reps)
        }
    }

    fun toggleSetDone(workoutIdx: Int, origIdx: Int, variantIdx: Int, setIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val res = repository.toggleSetDone(workoutIdx, origIdx, variantIdx, setIdx) ?: return@launch
            if (res.shouldStartRestTimer) {
                _requestNotificationPermission.tryEmit(Unit)
                timerController.start(res.restSec)
                val ex = PpluProgram.exerciseAt(workoutIdx, origIdx)
                _messages.tryEmit("Série S${setIdx + 1} validée • Repos ${ex?.rest.orEmpty()} lancé")
            }
        }
    }

    fun setPulleyRatio(workoutIdx: Int, origIdx: Int, variantIdx: Int, ratio: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val convertedCount = repository.setPulleyRatio(workoutIdx, origIdx, variantIdx, ratio)
            val suffix = if (convertedCount > 0) " (saisie convertie)" else ""
            _messages.tryEmit(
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

    fun prefillFromLastSession(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val (ok, converted) = repository.prefillFromLastSession(workoutIdx, origIdx, variantIdx)
            if (!ok) {
                _messages.tryEmit("Aucune séance précédente pour cette variante")
            } else {
                _messages.tryEmit(
                    if (converted) "Charges pré-remplies et converties"
                    else "Charges pré-remplies"
                )
            }
        }
    }

    fun applyProgressionTarget(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val (applied, converted) = repository.applyProgressionTarget(workoutIdx, origIdx, variantIdx)
            if (!applied) {
                _messages.tryEmit("Toutes les séries sont déjà validées ou objectif indisponible")
            } else {
                _messages.tryEmit(
                    if (converted) "Objectif du coach appliqué (poulie convertie)"
                    else "Objectif du coach appliqué"
                )
            }
        }
    }

    fun clearCurrentSets(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.clearCurrentSets(workoutIdx, origIdx, variantIdx)
            _messages.tryEmit("Saisie du jour effacée")
        }
    }

    fun restoreHistoryEntry(workoutIdx: Int, origIdx: Int, variantIdx: Int, historyIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val (date, converted) = repository.restoreHistoryEntry(workoutIdx, origIdx, variantIdx, historyIdx)
            if (date != null) {
                _messages.tryEmit(
                    if (converted) "Séance du $date copiée et convertie"
                    else "Séance du $date copiée"
                )
            }
        }
    }

    fun deleteHistoryEntry(workoutIdx: Int, origIdx: Int, variantIdx: Int, historyIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.deleteHistoryEntry(workoutIdx, origIdx, variantIdx, historyIdx)
            _messages.tryEmit("Entrée supprimée de l'historique")
        }
    }

    fun resetSessionTimer(workoutIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            repository.resetSessionTimer(workoutIdx)
            _messages.tryEmit("Durée de séance réinitialisée")
        }
    }

    fun getArchivePreview(workoutIdx: Int): ArchivePreview =
        SetValidationEngine.computeArchivePreview(uiState.value.snapshot, workoutIdx)

    fun archiveSession(workoutIdx: Int) {
        viewModelScope.launch {
            flushPendingEdits()
            val res = repository.archiveWorkoutSession(workoutIdx)
            val shortName = PpluProgram.workouts.getOrNull(workoutIdx)?.shortTab ?: ""
            if (res.archivedExercisesCount == 0) {
                _messages.tryEmit("Saisissez au moins une série avant d'archiver")
            } else {
                val prSuffix = res.createdLog?.prCount?.takeIf { it > 0 }?.let { " • $it PR" }.orEmpty()
                _messages.tryEmit("Séance $shortName archivée (${res.archivedExercisesCount} exo(s)$prSuffix)")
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

    fun startRestTimer(seconds: Int) {
        _requestNotificationPermission.tryEmit(Unit)
        timerController.start(seconds)
    }

    fun toggleTimerPlayPause() {
        _requestNotificationPermission.tryEmit(Unit)
        timerController.togglePlayPause()
    }

    fun adjustRestTimer(deltaSec: Int) {
        _requestNotificationPermission.tryEmit(Unit)
        timerController.adjust(deltaSec)
    }

    fun stopRestTimer() {
        timerController.stop()
    }

    class Factory(
        private val repository: WorkoutRepository,
        private val preferencesStore: UserPreferencesStore,
        private val timerController: RestTimerController,
        private val autoBackupManager: AutoBackupManager? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return WorkoutViewModel(repository, preferencesStore, timerController, autoBackupManager) as T
        }
    }

    private companion object {
        const val EDIT_DEBOUNCE_MS = 250L
    }
}
