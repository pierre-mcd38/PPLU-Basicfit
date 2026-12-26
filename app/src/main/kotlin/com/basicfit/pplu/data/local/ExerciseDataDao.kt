package com.basicfit.pplu.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.basicfit.pplu.data.local.entities.ExerciseHistoryEntryEntity
import com.basicfit.pplu.data.local.entities.ExercisePerformanceEntity
import com.basicfit.pplu.data.local.entities.WorkoutSlotDraftEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDataDao {

    @Query("SELECT * FROM exercise_performance")
    fun observeExercisePerformances(): Flow<List<ExercisePerformanceEntity>>

    @Query("SELECT * FROM exercise_history_entry ORDER BY exercise_id ASC, sort_order ASC")
    fun observeHistoryEntries(): Flow<List<ExerciseHistoryEntryEntity>>

    @Query("SELECT * FROM workout_slot_draft")
    fun observeSlotDrafts(): Flow<List<WorkoutSlotDraftEntity>>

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

    @Query("DELETE FROM exercise_performance")
    suspend fun clearExercisePerformances()

    @Query("DELETE FROM exercise_history_entry")
    suspend fun clearHistoryEntries()

    @Query("DELETE FROM workout_slot_draft")
    suspend fun clearSlotDrafts()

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
}
