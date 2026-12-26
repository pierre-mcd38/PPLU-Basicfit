package com.basicfit.pplu.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutSessionLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionLogDao {

    @Query("SELECT * FROM session_state")
    fun observeSessionStates(): Flow<List<SessionStateEntity>>

    @Query("SELECT * FROM workout_session_log ORDER BY completed_at_ms DESC")
    fun observeSessionLogs(): Flow<List<WorkoutSessionLogEntity>>

    @Query("SELECT * FROM session_state")
    suspend fun getSessionStates(): List<SessionStateEntity>

    @Query("SELECT * FROM session_state WHERE workout_idx = :workoutIdx")
    suspend fun getSessionState(workoutIdx: Int): SessionStateEntity?

    @Query("SELECT * FROM workout_session_log ORDER BY completed_at_ms DESC")
    suspend fun getSessionLogs(): List<WorkoutSessionLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionState(entity: SessionStateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionStates(entities: List<SessionStateEntity>)

    @Query("DELETE FROM session_state WHERE workout_idx = :workoutIdx")
    suspend fun deleteSessionState(workoutIdx: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionLog(entity: WorkoutSessionLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionLogs(entities: List<WorkoutSessionLogEntity>)

    @Query("DELETE FROM workout_session_log WHERE id = :id")
    suspend fun deleteSessionLog(id: String)

    @Query("DELETE FROM session_state")
    suspend fun clearSessionStates()

    @Query("DELETE FROM workout_session_log")
    suspend fun clearSessionLogs()
}
