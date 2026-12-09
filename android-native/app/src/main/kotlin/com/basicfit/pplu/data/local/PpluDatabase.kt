package com.basicfit.pplu.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExerciseRecordEntity
import com.basicfit.pplu.data.local.entities.HistoryEntryEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity

@Database(
    entities = [
        BackupMetadataEntity::class,
        WorkoutOrderEntity::class,
        SelectedVariantEntity::class,
        SessionStateEntity::class,
        ExerciseRecordEntity::class,
        HistoryEntryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PpluDatabase : RoomDatabase() {
    abstract fun ppluDao(): PpluDao

    companion object {
        private const val DB_NAME = "pplu_basicfit.db"

        @Volatile
        private var instance: PpluDatabase? = null

        fun getInstance(context: Context): PpluDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PpluDatabase::class.java,
                    DB_NAME
                ).build().also { instance = it }
            }
        }
    }
}
