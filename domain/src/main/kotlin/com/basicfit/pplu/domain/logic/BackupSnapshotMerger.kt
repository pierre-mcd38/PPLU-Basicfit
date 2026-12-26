package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import com.basicfit.pplu.domain.program.PpluProgram

/**
 * Fusion sécurisée de sauvegardes locales/importées et normalisation des journaux de séance.
 */
internal object BackupSnapshotMerger {

    fun normalizeSessionLogs(logs: List<WorkoutSessionLog>): List<WorkoutSessionLog> {
        if (logs.isEmpty()) return emptyList()
        val seenKeys = HashSet<String>()
        return logs.asSequence()
            .filter { it.workoutIdx in PpluProgram.allWorkouts.indices && it.completedAtMs > 0L }
            .map { log ->
                val resolvedId = log.id.ifBlank { "${log.workoutIdx}_${log.completedAtMs}" }
                log.copy(id = resolvedId)
            }
            .sortedByDescending { it.completedAtMs }
            .filter { log ->
                seenKeys.add("${log.workoutIdx}_${log.completedAtMs}") && seenKeys.add("id:${log.id}")
            }
            .toList()
    }

    fun mergeSnapshots(local: BackupSnapshot, incoming: BackupSnapshot): BackupSnapshot {
        val normLocal = BackupMigrator.normalize(local)
        val normIncoming = BackupMigrator.normalize(incoming)

        val mergedVariants = normLocal.selectedVariants + normIncoming.selectedVariants
        val mergedStartTimes = mergeSessionStartTimes(normLocal.sessionStartTimes, normIncoming.sessionStartTimes)
        val mergedOrder = mergeExerciseOrders(normLocal.exerciseOrder, normIncoming.exerciseOrder)
        val mergedPerformances = mergePerformanceMaps(normLocal.exercisePerformances, normIncoming.exercisePerformances)
        val mergedDrafts = mergeDraftMaps(normLocal.sessionDrafts, normIncoming.sessionDrafts)
        val mergedSessionLogs = normalizeSessionLogs(normIncoming.sessionLogs + normLocal.sessionLogs)
        val mergedProgram = if (normLocal.updatedAt == 0L && normIncoming.updatedAt > 0L) {
            normIncoming.activeProgram
        } else {
            normLocal.activeProgram
        }

        return BackupSnapshot(
            version = BackupSnapshot.CURRENT_SCHEMA_VERSION,
            updatedAt = maxOf(normLocal.updatedAt, normIncoming.updatedAt),
            selectedVariants = mergedVariants,
            sessionStartTimes = mergedStartTimes,
            exerciseOrder = mergedOrder,
            exercisePerformances = mergedPerformances,
            sessionDrafts = mergedDrafts,
            records = emptyMap(),
            sessionLogs = mergedSessionLogs,
            activeProgram = mergedProgram
        )
    }

    private fun mergeSessionStartTimes(local: Map<String, Long>, incoming: Map<String, Long>): Map<String, Long> =
        local.toMutableMap().apply {
            incoming.forEach { (k, v) ->
                val cur = this[k]
                if (cur == null || v > cur) this[k] = v
            }
        }

    private fun mergeExerciseOrders(
        local: Map<String, List<Int>>,
        incoming: Map<String, List<Int>>
    ): Map<String, List<Int>> = local.toMutableMap().apply {
        incoming.forEach { (k, v) ->
            val wIdx = k.toIntOrNull()
            if (wIdx != null && v != PpluProgram.defaultOrder(wIdx)) {
                this[k] = v
            }
        }
    }

    private fun mergePerformanceMaps(
        local: Map<String, ExercisePerformance>,
        incoming: Map<String, ExercisePerformance>
    ): Map<String, ExercisePerformance> = local.toMutableMap().apply {
        incoming.forEach { (exerciseId, incPerf) ->
            val locPerf = this[exerciseId]
            this[exerciseId] = if (locPerf == null) {
                incPerf
            } else {
                ExercisePerformanceMerger.mergePerformances(locPerf, incPerf, preferIncomingOnTie = true)
            }
        }
    }

    private fun mergeDraftMaps(
        local: Map<String, WorkoutSlotDraft>,
        incoming: Map<String, WorkoutSlotDraft>
    ): Map<String, WorkoutSlotDraft> = local.toMutableMap().apply {
        incoming.forEach { (slotKey, incDraft) ->
            val locDraft = this[slotKey]
            val incHasCurrent = SetValidationEngine.hasAnyCurrentSetData(incDraft.currentSets)
            this[slotKey] = when {
                locDraft == null -> incDraft
                incHasCurrent -> incDraft.copy(
                    currentFeeling = incDraft.currentFeeling ?: locDraft.currentFeeling
                )
                incDraft.currentFeeling != null -> locDraft.copy(currentFeeling = incDraft.currentFeeling)
                else -> locDraft
            }
        }
    }
}
