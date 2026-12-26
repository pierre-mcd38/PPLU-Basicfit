package com.basicfit.pplu.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExerciseHistoryEntryEntity
import com.basicfit.pplu.data.local.entities.ExercisePerformanceEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import com.basicfit.pplu.data.local.entities.WorkoutSessionLogEntity
import com.basicfit.pplu.data.local.entities.WorkoutSlotDraftEntity

@Database(
    entities = [
        BackupMetadataEntity::class,
        WorkoutOrderEntity::class,
        SelectedVariantEntity::class,
        SessionStateEntity::class,
        ExercisePerformanceEntity::class,
        ExerciseHistoryEntryEntity::class,
        WorkoutSlotDraftEntity::class,
        WorkoutSessionLogEntity::class
    ],
    version = 5,
    exportSchema = true
)
abstract class PpluDatabase : RoomDatabase() {
    abstract fun workoutConfigDao(): WorkoutConfigDao
    abstract fun sessionLogDao(): SessionLogDao
    abstract fun exerciseDataDao(): ExerciseDataDao

    companion object {
        private const val DB_NAME = "pplu_basicfit.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workout_session_log` (
                        `id` TEXT NOT NULL,
                        `workout_idx` INTEGER NOT NULL,
                        `completed_at_ms` INTEGER NOT NULL,
                        `date_label` TEXT NOT NULL,
                        `duration_min` INTEGER,
                        `completed_sets` INTEGER NOT NULL,
                        `total_sets` INTEGER NOT NULL,
                        `exercises_count` INTEGER NOT NULL,
                        `total_volume_kg` REAL NOT NULL,
                        `pr_count` INTEGER NOT NULL,
                        `sets_by_volume_group_json` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_session_log_completed_at_ms` ON `workout_session_log` (`completed_at_ms`)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `exercise_record` ADD COLUMN `weight_increment_kg` REAL")
                db.execSQL("ALTER TABLE `exercise_record` ADD COLUMN `current_feeling` TEXT")
                db.execSQL("ALTER TABLE `exercise_record` ADD COLUMN `last_feeling` TEXT")
                db.execSQL("ALTER TABLE `history_entry` ADD COLUMN `feeling` TEXT")
                db.execSQL("ALTER TABLE `history_entry` ADD COLUMN `is_deload` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `workout_session_log` ADD COLUMN `is_deload` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `workout_session_log` ADD COLUMN `pr_highlights_json` TEXT NOT NULL DEFAULT '[]'"
                )
            }
        }

        val MIGRATION_4_5: Migration = PpluDatabaseMigration4To5.MIGRATION_4_5

        @Volatile
        private var instance: PpluDatabase? = null

        fun getInstance(context: Context): PpluDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PpluDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
