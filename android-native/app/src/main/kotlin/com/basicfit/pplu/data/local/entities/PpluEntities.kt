package com.basicfit.pplu.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "backup_metadata")
data class BackupMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,
    @ColumnInfo(name = "schema_version")
    val schemaVersion: Int = 6,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = 0L
)

@Entity(tableName = "workout_order")
data class WorkoutOrderEntity(
    @PrimaryKey
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int,
    @ColumnInfo(name = "order_csv")
    val orderCsv: String
)

@Entity(
    tableName = "selected_variant",
    primaryKeys = ["workout_idx", "exercise_orig_idx"]
)
data class SelectedVariantEntity(
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int,
    @ColumnInfo(name = "exercise_orig_idx")
    val exerciseOrigIdx: Int,
    @ColumnInfo(name = "variant_idx")
    val variantIdx: Int
)

@Entity(tableName = "session_state")
data class SessionStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int,
    @ColumnInfo(name = "started_at_ms")
    val startedAtMs: Long
)

@Entity(
    tableName = "exercise_record",
    primaryKeys = ["workout_idx", "exercise_orig_idx", "variant_idx"]
)
data class ExerciseRecordEntity(
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int,
    @ColumnInfo(name = "exercise_orig_idx")
    val exerciseOrigIdx: Int,
    @ColumnInfo(name = "variant_idx")
    val variantIdx: Int,
    @ColumnInfo(name = "current_sets_json")
    val currentSetsJson: String,
    @ColumnInfo(name = "last_sets_json")
    val lastSetsJson: String,
    @ColumnInfo(name = "last_date")
    val lastDate: String?,
    @ColumnInfo(name = "note")
    val note: String,
    @ColumnInfo(name = "pulley_ratio")
    val pulleyRatio: Int?,
    @ColumnInfo(name = "last_pulley_ratio")
    val lastPulleyRatio: Int?
)

@Entity(
    tableName = "history_entry",
    indices = [
        androidx.room.Index(
            value = ["workout_idx", "exercise_orig_idx", "variant_idx", "sort_order"]
        )
    ]
)
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int,
    @ColumnInfo(name = "exercise_orig_idx")
    val exerciseOrigIdx: Int,
    @ColumnInfo(name = "variant_idx")
    val variantIdx: Int,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "date_label")
    val dateLabel: String,
    @ColumnInfo(name = "sets_json")
    val setsJson: String,
    @ColumnInfo(name = "pulley_ratio")
    val pulleyRatio: Int?
)
