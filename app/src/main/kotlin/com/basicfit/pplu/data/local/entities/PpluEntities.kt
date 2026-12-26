package com.basicfit.pplu.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.basicfit.pplu.domain.model.BackupSnapshot

@Entity(tableName = "backup_metadata")
data class BackupMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: Int = 1,
    @ColumnInfo(name = "schema_version")
    val schemaVersion: Int = BackupSnapshot.CURRENT_SCHEMA_VERSION,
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

@Entity(tableName = "exercise_performance")
data class ExercisePerformanceEntity(
    @PrimaryKey
    @ColumnInfo(name = "exercise_id")
    val exerciseId: String,
    @ColumnInfo(name = "last_sets_json")
    val lastSetsJson: String,
    @ColumnInfo(name = "last_date")
    val lastDate: String?,
    @ColumnInfo(name = "note")
    val note: String,
    @ColumnInfo(name = "pulley_ratio")
    val pulleyRatio: Int?,
    @ColumnInfo(name = "last_pulley_ratio")
    val lastPulleyRatio: Int?,
    @ColumnInfo(name = "last_feeling")
    val lastFeeling: String? = null
)

@Entity(
    tableName = "exercise_history_entry",
    indices = [
        Index(value = ["exercise_id", "sort_order"])
    ]
)
data class ExerciseHistoryEntryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "exercise_id")
    val exerciseId: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "date_label")
    val dateLabel: String,
    @ColumnInfo(name = "sets_json")
    val setsJson: String,
    @ColumnInfo(name = "pulley_ratio")
    val pulleyRatio: Int?,
    @ColumnInfo(name = "feeling")
    val feeling: String? = null,
    @ColumnInfo(name = "is_deload", defaultValue = "0")
    val isDeload: Boolean = false,
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int? = null
)

@Entity(
    tableName = "workout_slot_draft",
    primaryKeys = ["workout_idx", "exercise_orig_idx", "variant_idx"]
)
data class WorkoutSlotDraftEntity(
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int,
    @ColumnInfo(name = "exercise_orig_idx")
    val exerciseOrigIdx: Int,
    @ColumnInfo(name = "variant_idx")
    val variantIdx: Int,
    @ColumnInfo(name = "current_sets_json")
    val currentSetsJson: String,
    @ColumnInfo(name = "current_feeling")
    val currentFeeling: String? = null
)

@Entity(
    tableName = "workout_session_log",
    indices = [
        androidx.room.Index(value = ["completed_at_ms"])
    ]
)
data class WorkoutSessionLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "workout_idx")
    val workoutIdx: Int,
    @ColumnInfo(name = "completed_at_ms")
    val completedAtMs: Long,
    @ColumnInfo(name = "date_label")
    val dateLabel: String,
    @ColumnInfo(name = "duration_min")
    val durationMin: Int?,
    @ColumnInfo(name = "completed_sets")
    val completedSets: Int,
    @ColumnInfo(name = "total_sets")
    val totalSets: Int,
    @ColumnInfo(name = "exercises_count")
    val exercisesCount: Int,
    @ColumnInfo(name = "total_volume_kg")
    val totalVolumeKg: Double,
    @ColumnInfo(name = "pr_count")
    val prCount: Int,
    @ColumnInfo(name = "sets_by_volume_group_json")
    val setsByVolumeGroupJson: String,
    @ColumnInfo(name = "is_deload", defaultValue = "0")
    val isDeload: Boolean = false,
    @ColumnInfo(name = "pr_highlights_json", defaultValue = "'[]'")
    val prHighlightsJson: String = "[]"
)
