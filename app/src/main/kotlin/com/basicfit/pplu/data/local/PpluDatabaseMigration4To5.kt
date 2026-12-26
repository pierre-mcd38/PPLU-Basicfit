package com.basicfit.pplu.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.basicfit.pplu.data.mapper.BackupRoomMapper
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.WorkoutSlotDraft

/**
 * Migration Room v4 -> v5 sans perte :
 * - Crée `exercise_performance`, `exercise_history_entry` et `workout_slot_draft`
 * - Applique toute migration de schéma domaine en attente (v5/v6/v7 -> v8 -> v9)
 * - Fusionne proprement les exercices communs par identifiant canonique
 * - Conserve les brouillons de séance isolés par emplacement
 */
internal object PpluDatabaseMigration4To5 {

    private val json = BackupMigrator.compactJson

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            createNewTables(db)

            val (hasMetadataRow, schemaVersion) = readMetadataVersion(db)
            val legacySelectedVariants = readSelectedVariants(db)
            val legacyHistoryByKey = readLegacyHistoryByKey(db)
            val legacyRecords = readLegacyRecords(db, legacyHistoryByKey)

            val legacySnapshot = BackupSnapshot(
                version = schemaVersion,
                selectedVariants = legacySelectedVariants,
                records = legacyRecords
            )
            val normalized = BackupMigrator.normalize(legacySnapshot)

            if (schemaVersion < 8 && normalized.selectedVariants != legacySelectedVariants) {
                rewriteSelectedVariants(db, normalized.selectedVariants)
            }

            insertPerformancesAndHistory(db, normalized.exercisePerformances)
            insertSlotDrafts(db, normalized.sessionDrafts)

            if (hasMetadataRow) {
                val values = ContentValues().apply {
                    put("schema_version", BackupSnapshot.CURRENT_SCHEMA_VERSION)
                }
                db.update("backup_metadata", SQLiteDatabase.CONFLICT_REPLACE, values, "id = ?", arrayOf("1"))
            }

            db.execSQL("DROP TABLE IF EXISTS `history_entry`")
            db.execSQL("DROP TABLE IF EXISTS `exercise_record`")
        }
    }

    private fun createNewTables(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `exercise_performance` (
                `exercise_id` TEXT NOT NULL,
                `last_sets_json` TEXT NOT NULL,
                `last_date` TEXT,
                `note` TEXT NOT NULL,
                `pulley_ratio` INTEGER,
                `last_pulley_ratio` INTEGER,
                `last_feeling` TEXT,
                PRIMARY KEY(`exercise_id`)
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `exercise_history_entry` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `exercise_id` TEXT NOT NULL,
                `sort_order` INTEGER NOT NULL,
                `date_label` TEXT NOT NULL,
                `sets_json` TEXT NOT NULL,
                `pulley_ratio` INTEGER,
                `feeling` TEXT,
                `is_deload` INTEGER NOT NULL DEFAULT 0,
                `workout_idx` INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_exercise_history_entry_exercise_id_sort_order` " +
                "ON `exercise_history_entry` (`exercise_id`, `sort_order`)"
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `workout_slot_draft` (
                `workout_idx` INTEGER NOT NULL,
                `exercise_orig_idx` INTEGER NOT NULL,
                `variant_idx` INTEGER NOT NULL,
                `current_sets_json` TEXT NOT NULL,
                `current_feeling` TEXT,
                PRIMARY KEY(`workout_idx`, `exercise_orig_idx`, `variant_idx`)
            )
            """.trimIndent()
        )
    }

    private fun readMetadataVersion(db: SupportSQLiteDatabase): Pair<Boolean, Int> {
        db.query("SELECT `schema_version` FROM `backup_metadata` WHERE `id` = 1").use { cursor ->
            return if (cursor.moveToFirst()) {
                true to cursor.getInt(0)
            } else {
                false to 8
            }
        }
    }

    private fun readSelectedVariants(db: SupportSQLiteDatabase): Map<String, Int> {
        val result = linkedMapOf<String, Int>()
        db.query("SELECT `workout_idx`, `exercise_orig_idx`, `variant_idx` FROM `selected_variant`").use { cursor ->
            while (cursor.moveToNext()) {
                val wIdx = cursor.getInt(0)
                val origIdx = cursor.getInt(1)
                val vIdx = cursor.getInt(2)
                result["${wIdx}_$origIdx"] = vIdx
            }
        }
        return result
    }

    private fun readLegacyHistoryByKey(db: SupportSQLiteDatabase): Map<String, List<HistoryEntry>> {
        val result = linkedMapOf<String, MutableList<HistoryEntry>>()
        db.query(
            "SELECT `workout_idx`, `exercise_orig_idx`, `variant_idx`, `date_label`, `sets_json`, " +
                "`pulley_ratio`, `feeling`, `is_deload` " +
                "FROM `history_entry` " +
                "ORDER BY `workout_idx` ASC, `exercise_orig_idx` ASC, `variant_idx` ASC, `sort_order` ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val wIdx = cursor.getInt(0)
                val origIdx = cursor.getInt(1)
                val vIdx = cursor.getInt(2)
                val dateLabel = cursor.getString(3) ?: ""
                val setsJson = cursor.getString(4) ?: "[]"
                val pulleyRatio = if (cursor.isNull(5)) null else cursor.getInt(5)
                val feeling = if (cursor.isNull(6)) null else EffortFeeling.fromStorage(cursor.getString(6))
                val isDeload = cursor.getInt(7) != 0
                val key = RecordKey(wIdx, origIdx, vIdx).toStorageKey()
                val sets = decodeJsonList<ArchivedSetEntry>(setsJson)
                result.getOrPut(key) { mutableListOf() }.add(
                    HistoryEntry(
                        date = dateLabel,
                        sets = sets,
                        pulleyRatio = pulleyRatio,
                        feeling = feeling,
                        isDeload = isDeload,
                        workoutIdx = wIdx
                    )
                )
            }
        }
        return result
    }

    private fun readLegacyRecords(
        db: SupportSQLiteDatabase,
        historyByKey: Map<String, List<HistoryEntry>>
    ): Map<String, ExerciseRecord> {
        val result = linkedMapOf<String, ExerciseRecord>()
        db.query(
            "SELECT `workout_idx`, `exercise_orig_idx`, `variant_idx`, `current_sets_json`, `last_sets_json`, " +
                "`last_date`, `note`, `pulley_ratio`, `last_pulley_ratio`, `current_feeling`, `last_feeling` " +
                "FROM `exercise_record`"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val key = RecordKey(cursor.getInt(0), cursor.getInt(1), cursor.getInt(2)).toStorageKey()
                val currentSets = decodeJsonList<CurrentSetEntry>(cursor.getString(3) ?: "[]")
                val lastSets = decodeJsonList<ArchivedSetEntry>(cursor.getString(4) ?: "[]")
                val lastDate = if (cursor.isNull(5)) null else cursor.getString(5)
                val note = cursor.getString(6) ?: ""
                val pulleyRatio = if (cursor.isNull(7)) null else cursor.getInt(7)
                val lastPulleyRatio = if (cursor.isNull(8)) null else cursor.getInt(8)
                val currentFeeling = if (cursor.isNull(9)) null else EffortFeeling.fromStorage(cursor.getString(9))
                val lastFeeling = if (cursor.isNull(10)) null else EffortFeeling.fromStorage(cursor.getString(10))
                result[key] = ExerciseRecord(
                    currentSets = currentSets,
                    lastSets = lastSets,
                    lastDate = lastDate,
                    note = note,
                    pulleyRatio = pulleyRatio,
                    lastPulleyRatio = lastPulleyRatio,
                    currentFeeling = currentFeeling,
                    lastFeeling = lastFeeling,
                    history = historyByKey[key].orEmpty()
                )
            }
        }
        historyByKey.forEach { (key, entries) ->
            if (!result.containsKey(key)) {
                result[key] = ExerciseRecord(history = entries)
            }
        }
        return result
    }

    private fun rewriteSelectedVariants(db: SupportSQLiteDatabase, variants: Map<String, Int>) {
        db.execSQL("DELETE FROM `selected_variant`")
        variants.forEach { (svKey, vIdx) ->
            val parts = svKey.split("_")
            if (parts.size != 2) return@forEach
            val wIdx = parts[0].toIntOrNull() ?: return@forEach
            val origIdx = parts[1].toIntOrNull() ?: return@forEach
            val values = ContentValues().apply {
                put("workout_idx", wIdx)
                put("exercise_orig_idx", origIdx)
                put("variant_idx", vIdx)
            }
            db.insert("selected_variant", SQLiteDatabase.CONFLICT_REPLACE, values)
        }
    }

    private fun insertPerformancesAndHistory(
        db: SupportSQLiteDatabase,
        performances: Map<String, ExercisePerformance>
    ) {
        performances.forEach { (exerciseId, perf) ->
            val perfValues = ContentValues().apply {
                put("exercise_id", exerciseId)
                put("last_sets_json", BackupRoomMapper.encodeArchivedSets(perf.lastSets))
                put("last_date", perf.lastDate)
                put("note", perf.note)
                put("pulley_ratio", perf.pulleyRatio)
                put("last_pulley_ratio", perf.lastPulleyRatio)
                put("last_feeling", perf.lastFeeling?.name)
            }
            db.insert("exercise_performance", SQLiteDatabase.CONFLICT_REPLACE, perfValues)

            perf.history.forEachIndexed { sortOrder, entry ->
                val histValues = ContentValues().apply {
                    put("exercise_id", exerciseId)
                    put("sort_order", sortOrder)
                    put("date_label", entry.date)
                    put("sets_json", BackupRoomMapper.encodeArchivedSets(entry.sets))
                    put("pulley_ratio", entry.pulleyRatio)
                    put("feeling", entry.feeling?.name)
                    put("is_deload", if (entry.isDeload) 1 else 0)
                    put("workout_idx", entry.workoutIdx)
                }
                db.insert("exercise_history_entry", SQLiteDatabase.CONFLICT_REPLACE, histValues)
            }
        }
    }

    private fun insertSlotDrafts(
        db: SupportSQLiteDatabase,
        drafts: Map<String, WorkoutSlotDraft>
    ) {
        drafts.forEach { (slotKey, draft) ->
            val key = RecordKey.parse(slotKey) ?: return@forEach
            val values = ContentValues().apply {
                put("workout_idx", key.workoutIdx)
                put("exercise_orig_idx", key.exerciseOrigIdx)
                put("variant_idx", key.variantIdx)
                put("current_sets_json", BackupRoomMapper.encodeCurrentSets(draft.currentSets))
                put("current_feeling", draft.currentFeeling?.name)
            }
            db.insert("workout_slot_draft", SQLiteDatabase.CONFLICT_REPLACE, values)
        }
    }

    private inline fun <reified T> decodeJsonList(raw: String): List<T> =
        runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
}
