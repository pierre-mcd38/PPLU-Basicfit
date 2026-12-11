package com.basicfit.pplu.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExerciseRecordEntity
import com.basicfit.pplu.data.local.entities.HistoryEntryEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import com.basicfit.pplu.data.local.entities.WorkoutSessionLogEntity
import kotlinx.coroutines.flow.Flow

data class RoomSnapshotBundle(
    val metadata: BackupMetadataEntity?,
    val workoutOrders: List<WorkoutOrderEntity>,
    val selectedVariants: List<SelectedVariantEntity>,
    val sessionStates: List<SessionStateEntity>,
    val exerciseRecords: List<ExerciseRecordEntity>,
    val historyEntries: List<HistoryEntryEntity>,
    val sessionLogs: List<WorkoutSessionLogEntity> = emptyList()
)

data class VariantHistoryReplacement(
    val workoutIdx: Int,
    val origIdx: Int,
    val variantIdx: Int,
    val entries: List<HistoryEntryEntity>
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

    @Query("SELECT * FROM exercise_record")
    fun observeExerciseRecords(): Flow<List<ExerciseRecordEntity>>

    @Query("SELECT * FROM history_entry ORDER BY workout_idx ASC, exercise_orig_idx ASC, variant_idx ASC, sort_order ASC")
    fun observeHistoryEntries(): Flow<List<HistoryEntryEntity>>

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

    @Query("SELECT * FROM exercise_record")
    suspend fun getExerciseRecords(): List<ExerciseRecordEntity>

    @Query("SELECT * FROM exercise_record WHERE workout_idx = :workoutIdx AND exercise_orig_idx = :origIdx AND variant_idx = :variantIdx")
    suspend fun getExerciseRecord(workoutIdx: Int, origIdx: Int, variantIdx: Int): ExerciseRecordEntity?

    @Query("SELECT * FROM history_entry ORDER BY workout_idx ASC, exercise_orig_idx ASC, variant_idx ASC, sort_order ASC")
    suspend fun getHistoryEntries(): List<HistoryEntryEntity>

    @Query("SELECT * FROM history_entry WHERE workout_idx = :workoutIdx AND exercise_orig_idx = :origIdx AND variant_idx = :variantIdx ORDER BY sort_order ASC")
    suspend fun getHistoryForVariant(workoutIdx: Int, origIdx: Int, variantIdx: Int): List<HistoryEntryEntity>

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
    suspend fun upsertExerciseRecord(entity: ExerciseRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExerciseRecords(entities: List<ExerciseRecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistoryEntries(entities: List<HistoryEntryEntity>)

    @Query("DELETE FROM history_entry WHERE workout_idx = :workoutIdx AND exercise_orig_idx = :origIdx AND variant_idx = :variantIdx")
    suspend fun deleteHistoryForVariant(workoutIdx: Int, origIdx: Int, variantIdx: Int)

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

    @Query("DELETE FROM exercise_record")
    suspend fun clearExerciseRecords()

    @Query("DELETE FROM history_entry")
    suspend fun clearHistoryEntries()

    @Query("DELETE FROM workout_session_log")
    suspend fun clearSessionLogs()

    @Transaction
    suspend fun getSnapshotBundle(): RoomSnapshotBundle = RoomSnapshotBundle(
        metadata = getMetadata(),
        workoutOrders = getWorkoutOrders(),
        selectedVariants = getSelectedVariants(),
        sessionStates = getSessionStates(),
        exerciseRecords = getExerciseRecords(),
        historyEntries = getHistoryEntries(),
        sessionLogs = getSessionLogs()
    )

    @Transaction
    suspend fun replaceHistoryForVariant(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        entries: List<HistoryEntryEntity>
    ) {
        deleteHistoryForVariant(workoutIdx, origIdx, variantIdx)
        if (entries.isNotEmpty()) {
            insertHistoryEntries(entries)
        }
    }

    @Transaction
    suspend fun archiveSessionTargeted(
        workoutIdx: Int,
        updatedRecords: List<ExerciseRecordEntity>,
        historyReplacements: List<VariantHistoryReplacement>,
        sessionLog: WorkoutSessionLogEntity,
        metadata: BackupMetadataEntity
    ) {
        if (updatedRecords.isNotEmpty()) {
            upsertExerciseRecords(updatedRecords)
        }
        historyReplacements.forEach { replacement ->
            deleteHistoryForVariant(replacement.workoutIdx, replacement.origIdx, replacement.variantIdx)
            if (replacement.entries.isNotEmpty()) {
                insertHistoryEntries(replacement.entries)
            }
        }
        upsertSessionLog(sessionLog)
        deleteSessionState(workoutIdx)
        upsertMetadata(metadata)
    }

    @Transaction
    suspend fun replaceAllSnapshot(bundle: RoomSnapshotBundle) {
        clearSessionLogs()
        clearHistoryEntries()
        clearExerciseRecords()
        clearSessionStates()
        clearSelectedVariants()
        clearWorkoutOrders()
        clearMetadata()

        bundle.metadata?.let { upsertMetadata(it) }
        if (bundle.workoutOrders.isNotEmpty()) upsertWorkoutOrders(bundle.workoutOrders)
        if (bundle.selectedVariants.isNotEmpty()) upsertSelectedVariants(bundle.selectedVariants)
        if (bundle.sessionStates.isNotEmpty()) upsertSessionStates(bundle.sessionStates)
        if (bundle.exerciseRecords.isNotEmpty()) upsertExerciseRecords(bundle.exerciseRecords)
        if (bundle.historyEntries.isNotEmpty()) insertHistoryEntries(bundle.historyEntries)
        if (bundle.sessionLogs.isNotEmpty()) upsertSessionLogs(bundle.sessionLogs)
    }
}
