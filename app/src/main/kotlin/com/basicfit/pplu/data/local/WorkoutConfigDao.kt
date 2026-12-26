package com.basicfit.pplu.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutConfigDao {

    @Query("SELECT * FROM backup_metadata WHERE id = 1")
    fun observeMetadata(): Flow<BackupMetadataEntity?>

    @Query("SELECT * FROM workout_order ORDER BY workout_idx ASC")
    fun observeWorkoutOrders(): Flow<List<WorkoutOrderEntity>>

    @Query("SELECT * FROM selected_variant")
    fun observeSelectedVariants(): Flow<List<SelectedVariantEntity>>

    @Query("SELECT * FROM backup_metadata WHERE id = 1")
    suspend fun getMetadata(): BackupMetadataEntity?

    @Query("SELECT * FROM workout_order ORDER BY workout_idx ASC")
    suspend fun getWorkoutOrders(): List<WorkoutOrderEntity>

    @Query("SELECT * FROM workout_order WHERE workout_idx = :workoutIdx")
    suspend fun getWorkoutOrder(workoutIdx: Int): WorkoutOrderEntity?

    @Query("SELECT * FROM selected_variant")
    suspend fun getSelectedVariants(): List<SelectedVariantEntity>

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

    @Query("DELETE FROM backup_metadata")
    suspend fun clearMetadata()

    @Query("DELETE FROM workout_order")
    suspend fun clearWorkoutOrders()

    @Query("DELETE FROM selected_variant")
    suspend fun clearSelectedVariants()
}
