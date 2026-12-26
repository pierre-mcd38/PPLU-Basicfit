package com.basicfit.pplu.data.local

import androidx.room.withTransaction
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExerciseHistoryEntryEntity
import com.basicfit.pplu.data.local.entities.ExercisePerformanceEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import com.basicfit.pplu.data.local.entities.WorkoutSessionLogEntity
import com.basicfit.pplu.data.local.entities.WorkoutSlotDraftEntity
import com.basicfit.pplu.domain.model.RecordKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class RoomSnapshotBundle(
    val metadata: BackupMetadataEntity?,
    val workoutOrders: List<WorkoutOrderEntity>,
    val selectedVariants: List<SelectedVariantEntity>,
    val sessionStates: List<SessionStateEntity>,
    val exercisePerformances: List<ExercisePerformanceEntity>,
    val historyEntries: List<ExerciseHistoryEntryEntity>,
    val slotDrafts: List<WorkoutSlotDraftEntity>,
    val sessionLogs: List<WorkoutSessionLogEntity> = emptyList()
)

data class ExerciseHistoryReplacement(
    val exerciseId: String,
    val entries: List<ExerciseHistoryEntryEntity>
)

/**
 * Coordinateur transactionnel Room regroupant les 3 DAOs ciblés
 * ([WorkoutConfigDao], [SessionLogDao], [ExerciseDataDao]).
 */
class PpluLocalStore(private val database: PpluDatabase) {

    val configDao: WorkoutConfigDao = database.workoutConfigDao()
    val sessionLogDao: SessionLogDao = database.sessionLogDao()
    val exerciseDataDao: ExerciseDataDao = database.exerciseDataDao()

    private data class BundleLeft(
        val metadata: BackupMetadataEntity?,
        val orders: List<WorkoutOrderEntity>,
        val variants: List<SelectedVariantEntity>,
        val sessions: List<SessionStateEntity>
    )

    private data class BundleRight(
        val performances: List<ExercisePerformanceEntity>,
        val history: List<ExerciseHistoryEntryEntity>,
        val drafts: List<WorkoutSlotDraftEntity>,
        val sessionLogs: List<WorkoutSessionLogEntity>
    )

    fun observeSnapshotBundle(): Flow<RoomSnapshotBundle> = combine(
        combine(
            configDao.observeMetadata(),
            configDao.observeWorkoutOrders(),
            configDao.observeSelectedVariants(),
            sessionLogDao.observeSessionStates()
        ) { metadata, orders, variants, sessions ->
            BundleLeft(metadata, orders, variants, sessions)
        },
        combine(
            exerciseDataDao.observeExercisePerformances(),
            exerciseDataDao.observeHistoryEntries(),
            exerciseDataDao.observeSlotDrafts(),
            sessionLogDao.observeSessionLogs()
        ) { performances, history, drafts, sessionLogs ->
            BundleRight(performances, history, drafts, sessionLogs)
        }
    ) { left, right ->
        RoomSnapshotBundle(
            metadata = left.metadata,
            workoutOrders = left.orders,
            selectedVariants = left.variants,
            sessionStates = left.sessions,
            exercisePerformances = right.performances,
            historyEntries = right.history,
            slotDrafts = right.drafts,
            sessionLogs = right.sessionLogs
        )
    }

    suspend fun getSnapshotBundle(): RoomSnapshotBundle = database.withTransaction {
        RoomSnapshotBundle(
            metadata = configDao.getMetadata(),
            workoutOrders = configDao.getWorkoutOrders(),
            selectedVariants = configDao.getSelectedVariants(),
            sessionStates = sessionLogDao.getSessionStates(),
            exercisePerformances = exerciseDataDao.getExercisePerformances(),
            historyEntries = exerciseDataDao.getHistoryEntries(),
            slotDrafts = exerciseDataDao.getSlotDrafts(),
            sessionLogs = sessionLogDao.getSessionLogs()
        )
    }

    suspend fun archiveSessionTargeted(
        workoutIdx: Int,
        updatedPerformances: List<ExercisePerformanceEntity>,
        historyReplacements: List<ExerciseHistoryReplacement>,
        clearedDraftKeys: List<RecordKey>,
        sessionLog: WorkoutSessionLogEntity,
        metadata: BackupMetadataEntity
    ) = database.withTransaction {
        if (updatedPerformances.isNotEmpty()) {
            exerciseDataDao.upsertExercisePerformances(updatedPerformances)
        }
        historyReplacements.forEach { replacement ->
            exerciseDataDao.replaceHistoryForExercise(replacement.exerciseId, replacement.entries)
        }
        clearedDraftKeys.forEach { key ->
            exerciseDataDao.deleteSlotDraft(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)
        }
        sessionLogDao.upsertSessionLog(sessionLog)
        sessionLogDao.deleteSessionState(workoutIdx)
        configDao.upsertMetadata(metadata)
    }

    suspend fun replaceAllSnapshot(bundle: RoomSnapshotBundle) = database.withTransaction {
        sessionLogDao.clearSessionLogs()
        exerciseDataDao.clearSlotDrafts()
        exerciseDataDao.clearHistoryEntries()
        exerciseDataDao.clearExercisePerformances()
        sessionLogDao.clearSessionStates()
        configDao.clearSelectedVariants()
        configDao.clearWorkoutOrders()
        configDao.clearMetadata()

        bundle.metadata?.let { configDao.upsertMetadata(it) }
        if (bundle.workoutOrders.isNotEmpty()) configDao.upsertWorkoutOrders(bundle.workoutOrders)
        if (bundle.selectedVariants.isNotEmpty()) configDao.upsertSelectedVariants(bundle.selectedVariants)
        if (bundle.sessionStates.isNotEmpty()) sessionLogDao.upsertSessionStates(bundle.sessionStates)
        if (bundle.exercisePerformances.isNotEmpty()) exerciseDataDao.upsertExercisePerformances(bundle.exercisePerformances)
        if (bundle.historyEntries.isNotEmpty()) exerciseDataDao.insertHistoryEntries(bundle.historyEntries)
        if (bundle.slotDrafts.isNotEmpty()) exerciseDataDao.upsertSlotDrafts(bundle.slotDrafts)
        if (bundle.sessionLogs.isNotEmpty()) sessionLogDao.upsertSessionLogs(bundle.sessionLogs)
    }
}
