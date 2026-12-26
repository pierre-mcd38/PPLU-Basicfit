package com.basicfit.pplu.ui.workout

import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class WorkoutEditorCallbacks(
    val currentDeloadConfig: () -> DeloadConfig,
    val onStartRestTimer: (Int) -> Unit,
    val onWidgetRefresh: (suspend () -> Unit)?,
    val onMessage: (UiSnackbarMessage) -> Unit,
    val onHistoryMessage: (UiSnackbarMessage) -> Unit
)

/**
 * Gestionnaire d'édition des exercices, séries, notes, poulies et historique
 * avec mise en file *debounce* 250 ms et annulation (*Undo*).
 */
class WorkoutExerciseEditor internal constructor(
    private val scope: CoroutineScope,
    private val repository: WorkoutRepository,
    private val preferencesStore: UserPreferencesStore,
    private val callbacks: WorkoutEditorCallbacks
) {

    private val pendingEdits = LinkedHashMap<String, Pair<Job, suspend () -> Unit>>()

    private fun emitMessage(text: String) {
        callbacks.onMessage(UiSnackbarMessage(text))
    }

    fun setVariant(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        scope.launch {
            flush()
            repository.setVariant(workoutIdx, origIdx, variantIdx)
            callbacks.onWidgetRefresh?.invoke()
        }
    }

    fun moveExercise(workoutIdx: Int, posIdx: Int, delta: Int) {
        scope.launch {
            flush()
            if (repository.moveExerciseOrder(workoutIdx, posIdx, delta)) {
                emitMessage("Ordre des exercices ajusté")
            }
        }
    }

    fun resetOrder(workoutIdx: Int) {
        scope.launch {
            flush()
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
            scope.launch {
                repository.updateSetMetric(workoutIdx, origIdx, variantIdx, setIdx, kg, reps)
                callbacks.onWidgetRefresh?.invoke()
            }
        } else {
            scheduleDebouncedEdit(editKey) {
                repository.updateSetMetric(workoutIdx, origIdx, variantIdx, setIdx, kg, reps)
                callbacks.onWidgetRefresh?.invoke()
            }
        }
    }

    fun setPlateBarWeight(category: EquipmentBarCategory, weightKg: Double) {
        scope.launch {
            preferencesStore.setPlateBarWeight(category, weightKg)
        }
    }

    fun applyWeightToOpenSets(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        weightKg: String
    ) {
        scope.launch {
            flush()
            val updatedCount = repository.applyWeightToOpenSets(workoutIdx, origIdx, variantIdx, weightKg)
            if (updatedCount > 0) {
                callbacks.onWidgetRefresh?.invoke()
                emitMessage("Charge $weightKg kg appliquée aux séries")
            } else {
                emitMessage("Toutes les séries sont déjà validées")
            }
        }
    }

    fun toggleSetDone(workoutIdx: Int, origIdx: Int, variantIdx: Int, setIdx: Int) {
        scope.launch {
            flush()
            val res = repository.toggleSetDone(workoutIdx, origIdx, variantIdx, setIdx) ?: return@launch
            if (res.shouldStartRestTimer) {
                callbacks.onStartRestTimer(res.restSec)
                val ex = PpluProgram.exerciseAt(workoutIdx, origIdx)
                val variant = ex?.variants?.getOrNull(variantIdx)
                emitMessage("Série S${setIdx + 1} validée • Repos ${ex?.effectiveRest(variant).orEmpty()} lancé")
            }
            callbacks.onWidgetRefresh?.invoke()
        }
    }

    fun setPulleyRatio(workoutIdx: Int, origIdx: Int, variantIdx: Int, ratio: Int) {
        scope.launch {
            flush()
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
        scope.launch {
            flush()
            repository.setCurrentFeeling(workoutIdx, origIdx, variantIdx, feeling)
        }
    }

    fun prefillFromLastSession(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        scope.launch {
            flush()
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
        scope.launch {
            flush()
            val (applied, converted) = repository.applyProgressionTarget(
                workoutIdx,
                origIdx,
                variantIdx,
                callbacks.currentDeloadConfig()
            )
            if (!applied) {
                emitMessage("Toutes les séries sont déjà validées ou objectif indisponible")
            } else {
                callbacks.onWidgetRefresh?.invoke()
                emitMessage(
                    if (converted) "Objectif du coach appliqué (poulie convertie)"
                    else "Objectif du coach appliqué"
                )
            }
        }
    }

    fun clearCurrentSets(workoutIdx: Int, origIdx: Int, variantIdx: Int) {
        scope.launch {
            flush()
            val previousSets = repository.clearCurrentSets(workoutIdx, origIdx, variantIdx)
            callbacks.onWidgetRefresh?.invoke()
            if (SetValidationEngine.hasAnyCurrentSetData(previousSets)) {
                callbacks.onMessage(
                    UiSnackbarMessage(
                        message = "Saisie du jour effacée",
                        actionLabel = "Annuler",
                        onAction = {
                            scope.launch {
                                repository.restoreCurrentSets(workoutIdx, origIdx, variantIdx, previousSets)
                                callbacks.onWidgetRefresh?.invoke()
                                emitMessage("Saisie restaurée")
                            }
                        }
                    )
                )
            }
        }
    }

    fun restoreHistoryEntry(workoutIdx: Int, origIdx: Int, variantIdx: Int, historyIdx: Int) {
        scope.launch {
            flush()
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
        scope.launch {
            flush()
            val removed = repository.deleteHistoryEntry(workoutIdx, origIdx, variantIdx, historyIdx)
                ?: return@launch
            callbacks.onHistoryMessage(
                UiSnackbarMessage(
                    message = "Entrée du ${removed.date} supprimée",
                    actionLabel = "Annuler",
                    onAction = {
                        scope.launch {
                            repository.insertHistoryEntry(workoutIdx, origIdx, variantIdx, historyIdx, removed)
                            callbacks.onHistoryMessage(UiSnackbarMessage("Entrée du ${removed.date} restaurée"))
                        }
                    }
                )
            )
        }
    }

    internal suspend fun flush() {
        if (pendingEdits.isEmpty()) return
        val actions = pendingEdits.values.map { (job, action) ->
            job.cancel()
            action
        }
        pendingEdits.clear()
        actions.forEach { it() }
    }

    internal fun flushOnCleared() {
        if (pendingEdits.isEmpty()) return
        val actions = pendingEdits.values.map { (job, action) ->
            job.cancel()
            action
        }
        pendingEdits.clear()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            actions.forEach { runCatching { it() } }
        }
    }

    private fun scheduleDebouncedEdit(key: String, writeAction: suspend () -> Unit) {
        pendingEdits[key]?.first?.cancel()
        val job = scope.launch {
            delay(EDIT_DEBOUNCE_MS)
            pendingEdits.remove(key)
            writeAction()
        }
        pendingEdits[key] = job to writeAction
    }

    private companion object {
        const val EDIT_DEBOUNCE_MS = 250L
    }
}
