package com.basicfit.pplu.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.local.entities.WorkoutSessionLogEntity
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PpluDatabaseMigrationTest {

    private lateinit var context: Context
    private val dbName = "migration_test_pplu.db"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    @Test
    fun migrate1To2PreservesExistingV1DataAndAllowsSessionLogs() = runTest {
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create genuine v1 SQLite database matching version 1 schema
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlite ->
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `backup_metadata` (`id` INTEGER NOT NULL, `schema_version` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `workout_order` (`workout_idx` INTEGER NOT NULL, `order_csv` TEXT NOT NULL, PRIMARY KEY(`workout_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `selected_variant` (`workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, PRIMARY KEY(`workout_idx`, `exercise_orig_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `session_state` (`workout_idx` INTEGER NOT NULL, `started_at_ms` INTEGER NOT NULL, PRIMARY KEY(`workout_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `exercise_record` (`workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, `current_sets_json` TEXT NOT NULL, `last_sets_json` TEXT NOT NULL, `last_date` TEXT, `note` TEXT NOT NULL, `pulley_ratio` INTEGER, `last_pulley_ratio` INTEGER, PRIMARY KEY(`workout_idx`, `exercise_orig_idx`, `variant_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `history_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, `date_label` TEXT NOT NULL, `sets_json` TEXT NOT NULL, `pulley_ratio` INTEGER)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_history_entry_workout_idx_exercise_orig_idx_variant_idx_sort_order` ON `history_entry` (`workout_idx`, `exercise_orig_idx`, `variant_idx`, `sort_order`)")

            sqlite.execSQL("INSERT INTO `backup_metadata` (`id`, `schema_version`, `updated_at`) VALUES (1, 7, 1765280000000)")
            sqlite.execSQL("INSERT INTO `selected_variant` (`workout_idx`, `exercise_orig_idx`, `variant_idx`) VALUES (0, 0, 1)")
            sqlite.execSQL(
                """
                INSERT INTO `exercise_record`
                (`workout_idx`, `exercise_orig_idx`, `variant_idx`, `current_sets_json`, `last_sets_json`, `last_date`, `note`, `pulley_ratio`, `last_pulley_ratio`)
                VALUES (0, 0, 1, '[{"kg":"35","reps":"8","done":true}]', '[{"kg":"32.5","reps":"8"}]', '05/12/26', 'Banc cran 2', NULL, NULL)
                """.trimIndent()
            )
            sqlite.version = 1
        }

        val migratedDb = Room.databaseBuilder(context, PpluDatabase::class.java, dbName)
            .addMigrations(PpluDatabase.MIGRATION_1_2, PpluDatabase.MIGRATION_2_3, PpluDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = WorkoutRepository(migratedDb.ppluDao())
            val snapshot = repo.getSnapshot()
            assertEquals(1, snapshot.selectedVariants["0_0"])
            assertEquals("Banc cran 2", snapshot.records["0_0_1"]?.note)
            assertEquals("35", snapshot.records["0_0_1"]?.currentSets?.firstOrNull()?.kg)

            migratedDb.ppluDao().upsertSessionLog(
                WorkoutSessionLogEntity(
                    id = "0_1765300000000",
                    workoutIdx = 0,
                    completedAtMs = 1765300000000L,
                    dateLabel = "10/12/26",
                    durationMin = 44,
                    completedSets = 18,
                    totalSets = 18,
                    exercisesCount = 6,
                    totalVolumeKg = 4800.0,
                    prCount = 1,
                    setsByVolumeGroupJson = "{\"0\":6}"
                )
            )
            val afterLog = repo.getSnapshot()
            assertEquals(1, afterLog.sessionLogs.size)
            assertEquals(44, afterLog.sessionLogs[0].durationMin)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun migrate2To3PreservesExistingV2DataAndSupportsCoachingFields() = runTest {
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlite ->
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `backup_metadata` (`id` INTEGER NOT NULL, `schema_version` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `workout_order` (`workout_idx` INTEGER NOT NULL, `order_csv` TEXT NOT NULL, PRIMARY KEY(`workout_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `selected_variant` (`workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, PRIMARY KEY(`workout_idx`, `exercise_orig_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `session_state` (`workout_idx` INTEGER NOT NULL, `started_at_ms` INTEGER NOT NULL, PRIMARY KEY(`workout_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `exercise_record` (`workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, `current_sets_json` TEXT NOT NULL, `last_sets_json` TEXT NOT NULL, `last_date` TEXT, `note` TEXT NOT NULL, `pulley_ratio` INTEGER, `last_pulley_ratio` INTEGER, PRIMARY KEY(`workout_idx`, `exercise_orig_idx`, `variant_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `history_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, `date_label` TEXT NOT NULL, `sets_json` TEXT NOT NULL, `pulley_ratio` INTEGER)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_history_entry_workout_idx_exercise_orig_idx_variant_idx_sort_order` ON `history_entry` (`workout_idx`, `exercise_orig_idx`, `variant_idx`, `sort_order`)")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `workout_session_log` (`id` TEXT NOT NULL, `workout_idx` INTEGER NOT NULL, `completed_at_ms` INTEGER NOT NULL, `date_label` TEXT NOT NULL, `duration_min` INTEGER, `completed_sets` INTEGER NOT NULL, `total_sets` INTEGER NOT NULL, `exercises_count` INTEGER NOT NULL, `total_volume_kg` REAL NOT NULL, `pr_count` INTEGER NOT NULL, `sets_by_volume_group_json` TEXT NOT NULL, PRIMARY KEY(`id`))")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_session_log_completed_at_ms` ON `workout_session_log` (`completed_at_ms`)")

            sqlite.execSQL("INSERT INTO `backup_metadata` (`id`, `schema_version`, `updated_at`) VALUES (1, 7, 1765280000000)")
            sqlite.execSQL(
                """
                INSERT INTO `exercise_record`
                (`workout_idx`, `exercise_orig_idx`, `variant_idx`, `current_sets_json`, `last_sets_json`, `last_date`, `note`, `pulley_ratio`, `last_pulley_ratio`)
                VALUES (0, 0, 0, '[{"kg":"40","reps":"8","done":true}]', '[{"kg":"38","reps":"8"}]', '06/12/26', 'Haltères', NULL, NULL)
                """.trimIndent()
            )
            sqlite.execSQL(
                """
                INSERT INTO `workout_session_log`
                (`id`, `workout_idx`, `completed_at_ms`, `date_label`, `duration_min`, `completed_sets`, `total_sets`, `exercises_count`, `total_volume_kg`, `pr_count`, `sets_by_volume_group_json`)
                VALUES ('0_1765280000000', 0, 1765280000000, '06/12/26', 42, 18, 18, 6, 4200.0, 0, '{"0":6}')
                """.trimIndent()
            )
            sqlite.version = 2
        }

        val migratedDb = Room.databaseBuilder(context, PpluDatabase::class.java, dbName)
            .addMigrations(PpluDatabase.MIGRATION_1_2, PpluDatabase.MIGRATION_2_3, PpluDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = WorkoutRepository(migratedDb.ppluDao())
            val snap = repo.getSnapshot()
            assertEquals("Haltères", snap.records["0_0_0"]?.note)
            assertEquals(false, snap.sessionLogs.single().isDeload)

            repo.setCurrentFeeling(0, 0, 0, EffortFeeling.EASY)
            val updated = requireNotNull(repo.getSnapshot().records["0_0_0"])
            assertEquals(EffortFeeling.EASY, updated.currentFeeling)
        } finally {
            migratedDb.close()
        }
    }

    @Test
    fun migrate3To4PreservesExistingV3DataAndSupportsPrHighlights() = runTest {
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlite ->
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `backup_metadata` (`id` INTEGER NOT NULL, `schema_version` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `workout_order` (`workout_idx` INTEGER NOT NULL, `order_csv` TEXT NOT NULL, PRIMARY KEY(`workout_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `selected_variant` (`workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, PRIMARY KEY(`workout_idx`, `exercise_orig_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `session_state` (`workout_idx` INTEGER NOT NULL, `started_at_ms` INTEGER NOT NULL, PRIMARY KEY(`workout_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `exercise_record` (`workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, `current_sets_json` TEXT NOT NULL, `last_sets_json` TEXT NOT NULL, `last_date` TEXT, `note` TEXT NOT NULL, `pulley_ratio` INTEGER, `last_pulley_ratio` INTEGER, `weight_increment_kg` REAL, `current_feeling` TEXT, `last_feeling` TEXT, PRIMARY KEY(`workout_idx`, `exercise_orig_idx`, `variant_idx`))")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `history_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `workout_idx` INTEGER NOT NULL, `exercise_orig_idx` INTEGER NOT NULL, `variant_idx` INTEGER NOT NULL, `sort_order` INTEGER NOT NULL, `date_label` TEXT NOT NULL, `sets_json` TEXT NOT NULL, `pulley_ratio` INTEGER, `feeling` TEXT, `is_deload` INTEGER NOT NULL DEFAULT 0)")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_history_entry_workout_idx_exercise_orig_idx_variant_idx_sort_order` ON `history_entry` (`workout_idx`, `exercise_orig_idx`, `variant_idx`, `sort_order`)")
            sqlite.execSQL("CREATE TABLE IF NOT EXISTS `workout_session_log` (`id` TEXT NOT NULL, `workout_idx` INTEGER NOT NULL, `completed_at_ms` INTEGER NOT NULL, `date_label` TEXT NOT NULL, `duration_min` INTEGER, `completed_sets` INTEGER NOT NULL, `total_sets` INTEGER NOT NULL, `exercises_count` INTEGER NOT NULL, `total_volume_kg` REAL NOT NULL, `pr_count` INTEGER NOT NULL, `sets_by_volume_group_json` TEXT NOT NULL, `is_deload` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`id`))")
            sqlite.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_session_log_completed_at_ms` ON `workout_session_log` (`completed_at_ms`)")

            sqlite.execSQL("INSERT INTO `backup_metadata` (`id`, `schema_version`, `updated_at`) VALUES (1, 7, 1765280000000)")
            sqlite.execSQL(
                """
                INSERT INTO `workout_session_log`
                (`id`, `workout_idx`, `completed_at_ms`, `date_label`, `duration_min`, `completed_sets`, `total_sets`, `exercises_count`, `total_volume_kg`, `pr_count`, `sets_by_volume_group_json`, `is_deload`)
                VALUES ('0_1765280000000', 0, 1765280000000, '06/12/26', 45, 18, 18, 6, 4800.0, 1, '{"0":6}', 0)
                """.trimIndent()
            )
            sqlite.version = 3
        }

        val migratedDb = Room.databaseBuilder(context, PpluDatabase::class.java, dbName)
            .addMigrations(PpluDatabase.MIGRATION_1_2, PpluDatabase.MIGRATION_2_3, PpluDatabase.MIGRATION_3_4)
            .allowMainThreadQueries()
            .build()

        try {
            val repo = WorkoutRepository(migratedDb.ppluDao())
            val snap = repo.getSnapshot()
            assertEquals(1, snap.sessionLogs.size)
            assertEquals(emptyList<SessionPrHighlight>(), snap.sessionLogs.single().prHighlights)

            val newLog = WorkoutSessionLog(
                id = "1_1765366400000",
                workoutIdx = 1,
                completedAtMs = 1765366400000L,
                dateLabel = "11/12/26",
                durationMin = 50,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 5200.0,
                prCount = 1,
                setsByVolumeGroup = mapOf(1 to 6),
                isDeload = false,
                prHighlights = listOf(SessionPrHighlight("Tirage vertical", "75 kg × 10"))
            )
            repo.restoreSessionLog(newLog)
            val logs = repo.getSnapshot().sessionLogs
            assertEquals(2, logs.size)
            assertEquals("Tirage vertical", logs.first().prHighlights.single().exerciseName)
            assertEquals("75 kg × 10", logs.first().prHighlights.single().bestSetLabel)
        } finally {
            migratedDb.close()
        }
    }
}
