package com.basicfit.pplu.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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

@Dao
interface PpluDao {

    @Query("SELECT * FROM backup_metadata WHERE id = 1")
    fun observeMetadata(): Flow<BackupMetadataEntity?>

    @Query("SELECT * FROM workout_order ORDER BY workout_idx ASC")
    fun observeWorkoutOrders(): Flow<List<WorkoutOrderEntity>>

    @Query("SELECT * FROM selected_variant")
    fun observeSelectedVariants(): Flow<List<SelectedVariantEntity>>

    @Query("SELECT * FROM session_state")
    fun observeSessionStates(): Flow<List<SessionStateEntity>>

    @Query("SELECT * FROM exercise_performance")
    fun observeExercisePerformances(): Flow<List<ExercisePerformanceEntity>>

    @Query("SELECT * FROM exercise_history_entry ORDER BY exercise_id ASC, sort_order ASC")
    fun observeHistoryEntries(): Flow<List<ExerciseHistoryEntryEntity>>

    @Query("SELECT * FROM workout_slot_draft")
    fun observeSlotDrafts(): Flow<List<WorkoutSlotDraftEntity>>

    @Query("SELECT * FROM workout_session_log ORDER BY completed_at_ms DESC")
    fun observeSessionLogs(): Flow<List<WorkoutSessionLogEntity>>

    @Query("SELECT * FROM backup_metadata WHERE id = 1")
    suspend fun getMetadata(): BackupMetadataEntity?

    @Query("SELECT * FROM workout_order ORDER BY workout_idx ASC")
    suspend fun getWorkoutOrders(): List<WorkoutOrderEntity>

    @Query("SELECT * FROM workout_order WHERE workout_idx = :workoutIdx")
    suspend fun getWorkoutOrder(workoutIdx: Int): WorkoutOrderEntity?

    @Query("SELECT * FROM selected_variant")
    suspend fun getSelectedVariants(): List<SelectedVariantEntity>

    @Query("SELECT * FROM session_state")
    suspend fun getSessionStates(): List<SessionStateEntity>

    @Query("SELECT * FROM session_state WHERE workout_idx = :workoutIdx")
    suspend fun getSessionState(workoutIdx: Int): SessionStateEntity?

    @Query("SELECT * FROM exercise_performance")
    suspend fun getExercisePerformances(): List<ExercisePerformanceEntity>

    @Query("SELECT * FROM exercise_performance WHERE exercise_id = :exerciseId")
    suspend fun getExercisePerformance(exerciseId: String): ExercisePerformanceEntity?

    @Query("SELECT * FROM exercise_history_entry ORDER BY exercise_id ASC, sort_order ASC")
    suspend fun getHistoryEntries(): List<ExerciseHistoryEntryEntity>

    @Query("SELECT * FROM exercise_history_entry WHERE exercise_id = :exerciseId ORDER BY sort_order ASC")
    suspend fun getHistoryForExercise(exerciseId: String): List<ExerciseHistoryEntryEntity>

    @Query("SELECT * FROM workout_slot_draft")
    suspend fun getSlotDrafts(): List<WorkoutSlotDraftEntity>

    @Query("SELECT * FROM workout_slot_draft WHERE workout_idx = :workoutIdx AND exercise_orig_idx = :origIdx AND variant_idx = :variantIdx")
    suspend fun getSlotDraft(workoutIdx: Int, origIdx: Int, variantIdx: Int): WorkoutSlotDraftEntity?

    @Query("SELECT * FROM workout_session_log ORDER BY completed_at_ms DESC")
    suspend fun getSessionLogs(): List<WorkoutSessionLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMetadata(entity: BackupMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkoutOrder(entity: WorkoutOrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkoutOrders(entities: List<WorkoutOrderEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSelectedVariant(entity: SelectedVariantEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSelectedVariants(entities: List<SelectedVariantEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionState(entity: SessionStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionStates(entities: List<SessionStateEntity>)

    @Query("DELETE FROM session_state WHERE workout_idx = :workoutIdx")
    suspend fun deleteSessionState(workoutIdx: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExercisePerformance(entity: ExercisePerformanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExercisePerformances(entities: List<ExercisePerformanceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntries(entities: List<ExerciseHistoryEntryEntity>)

    @Query("DELETE FROM exercise_history_entry WHERE exercise_id = :exerciseId")
    suspend fun deleteHistoryForExercise(exerciseId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlotDraft(entity: WorkoutSlotDraftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlotDrafts(entities: List<WorkoutSlotDraftEntity>)

    @Query("DELETE FROM workout_slot_draft WHERE workout_idx = :workoutIdx AND exercise_orig_idx = :origIdx AND variant_idx = :variantIdx")
    suspend fun deleteSlotDraft(workoutIdx: Int, origIdx: Int, variantIdx: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionLog(entity: WorkoutSessionLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionLogs(entities: List<WorkoutSessionLogEntity>)

    @Query("DELETE FROM workout_session_log WHERE id = :id")
    suspend fun deleteSessionLog(id: String)

    @Query("DELETE FROM backup_metadata")
    suspend fun clearMetadata()

    @Query("DELETE FROM workout_order")
    suspend fun clearWorkoutOrders()

    @Query("DELETE FROM selected_variant")
    suspend fun clearSelectedVariants()

    @Query("DELETE FROM session_state")
    suspend fun clearSessionStates()

    @Query("DELETE FROM exercise_performance")
    suspend fun clearExercisePerformances()

    @Query("DELETE FROM exercise_history_entry")
    suspend fun clearHistoryEntries()

    @Query("DELETE FROM workout_slot_draft")
    suspend fun clearSlotDrafts()

    @Query("DELETE FROM workout_session_log")
    suspend fun clearSessionLogs()

    @Transaction
    suspend fun getSnapshotBundle(): RoomSnapshotBundle = RoomSnapshotBundle(
        metadata = getMetadata(),
        workoutOrders = getWorkoutOrders(),
        selectedVariants = getSelectedVariants(),
        sessionStates = getSessionStates(),
        exercisePerformances = getExercisePerformances(),
        historyEntries = getHistoryEntries(),
        slotDrafts = getSlotDrafts(),
        sessionLogs = getSessionLogs()
    )

    @Transaction
    suspend fun replaceHistoryForExercise(
        exerciseId: String,
        entries: List<ExerciseHistoryEntryEntity>
    ) {
        deleteHistoryForExercise(exerciseId)
        if (entries.isNotEmpty()) {
            insertHistoryEntries(entries)
        }
    }

    @Transaction
    suspend fun archiveSessionTargeted(
        workoutIdx: Int,
        updatedPerformances: List<ExercisePerformanceEntity>,
        historyReplacements: List<ExerciseHistoryReplacement>,
        clearedDraftKeys: List<RecordKey>,
        sessionLog: WorkoutSessionLogEntity,
        metadata: BackupMetadataEntity
    ) {
        if (updatedPerformances.isNotEmpty()) {
            upsertExercisePerformances(updatedPerformances)
        }
        historyReplacements.forEach { replacement ->
            deleteHistoryForExercise(replacement.exerciseId)
            if (replacement.entries.isNotEmpty()) {
                insertHistoryEntries(replacement.entries)
            }
        }
        clearedDraftKeys.forEach { key ->
            deleteSlotDraft(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)
        }
        upsertSessionLog(sessionLog)
        deleteSessionState(workoutIdx)
        upsertMetadata(metadata)
    }

    @Transaction
    suspend fun replaceAllSnapshot(bundle: RoomSnapshotBundle) {
        clearSessionLogs()
        clearSlotDrafts()
        clearHistoryEntries()
        clearExercisePerformances()
        clearSessionStates()
        clearSelectedVariants()
        clearWorkoutOrders()
        clearMetadata()

        bundle.metadata?.let { upsertMetadata(it) }
        if (bundle.workoutOrders.isNotEmpty()) upsertWorkoutOrders(bundle.workoutOrders)
        if (bundle.selectedVariants.isNotEmpty()) upsertSelectedVariants(bundle.selectedVariants)
        if (bundle.sessionStates.isNotEmpty()) upsertSessionStates(bundle.sessionStates)
        if (bundle.exercisePerformances.isNotEmpty()) upsertExercisePerformances(bundle.exercisePerformances)
        if (bundle.historyEntries.isNotEmpty()) insertHistoryEntries(bundle.historyEntries)
        if (bundle.slotDrafts.isNotEmpty()) upsertSlotDrafts(bundle.slotDrafts)
        if (bundle.sessionLogs.isNotEmpty()) upsertSessionLogs(bundle.sessionLogs)
    }
}
