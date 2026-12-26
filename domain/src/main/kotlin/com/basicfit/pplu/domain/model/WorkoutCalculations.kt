package com.basicfit.pplu.domain.model

import kotlinx.serialization.Serializable

/**
 * Stratégie de semaine Deload temporaire.
 */
enum class DeloadMode {
    LOAD_MINUS_15,
    SETS_MINUS_1
}

/**
 * État du mode Semaine Deload.
 */
data class DeloadConfig(
    val enabled: Boolean = false,
    val mode: DeloadMode = DeloadMode.LOAD_MINUS_15,
    val activatedAtMs: Long? = null
)

/**
 * État de fin de cycle Deload pour rappel doux (4 séances ou 7 jours).
 */
data class DeloadCompletionStatus(
    val shouldSuggestExit: Boolean = false,
    val deloadSessionsCount: Int = 0,
    val elapsedDays: Int = 0,
    val cycleSessionsThreshold: Int = 4
)

/**
 * État de détection de stagnation sur une variante.
 */
data class StagnationStatus(
    val isStagnating: Boolean,
    val plateauSessions: Int
)

/**
 * Conseil du coach Double Progression.
 */
sealed interface ProgressionAdvice {
    data class UpWeight(
        val nextKg: Double?,
        val stepKg: Double,
        val targetRepMin: Int,
        val text: String
    ) : ProgressionAdvice

    data class UpReps(
        val targetRepMax: Int,
        val repDelta: Int = 1,
        val text: String
    ) : ProgressionAdvice

    data class Maintain(
        val targetKg: Double?,
        val targetReps: Int?,
        val text: String
    ) : ProgressionAdvice

    data class Deload(
        val targetKg: Double?,
        val reducedSets: Int?,
        val mode: DeloadMode,
        val text: String
    ) : ProgressionAdvice
}

/**
 * Palier individuel d'échauffement.
 */
data class WarmupStep(
    val badge: String,
    val load: String,
    val desc: String,
    val restLabel: String,
    val restSec: Int
)

/**
 * Plan d'échauffement calculé pour un exercice donné.
 */
data class WarmupPlan(
    val isCold: Boolean,
    val title: String,
    val subtitle: String,
    val steps: List<WarmupStep>
)

/**
 * Statistiques en direct de la séance active.
 */
data class SessionStats(
    val doneSets: Int,
    val totalSets: Int,
    val pct: Int,
    val elapsedMin: Int?
)

/**
 * Aperçu avant confirmation d'archivage de séance.
 */
data class ArchivePreview(
    val filledExercises: Int,
    val doneSets: Int,
    val totalSets: Int
)

/**
 * Point d'évolution chronologique pour le graphique d'historique.
 */
data class HistoryPoint(
    val dateLabel: String,
    val maxKgNormalized: Double,
    val bestEstimated1Rm: Double,
    val maxReps: Int = 0
)

/**
 * Synthèse des records personnels (PR) d'une variante.
 */
data class PrSummary(
    val bestWeightKg: Double,
    val bestEstimated1Rm: Double,
    val currentBeatsPr: Boolean,
    val bestReps: Int = 0,
    val isBodyweightMode: Boolean = false
)

/**
 * État d'une journée dans le calendrier d'activité sur 28 jours.
 */
data class CalendarDayStatus(
    val epochDay: Long,
    val dayOfMonth: Int,
    val dayOfWeekIso: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
    val workoutIndices: List<Int>
)

/**
 * Volume hebdomadaire réel (7 derniers jours) comparé à la cible scientifique.
 */
data class WeeklyMuscleVolume(
    val groupIndex: Int,
    val muscle: String,
    val actualSets: Int,
    val targetSets: Int,
    val targetLabel: String
)

data class WeeklyTrendBucket(
    val weekStartEpochDay: Long,
    val weekLabel: String,
    val sessionsCount: Int,
    val totalVolumeKg: Double,
    val isCurrentWeek: Boolean
)

/**
 * Agrégats du tableau de bord Activité & Régularité.
 */
data class AnalyticsDashboard(
    val sessionsThisWeek: Int,
    val streakWeeks: Int,
    val averageDurationMin: Int?,
    val volume7DaysKg: Double,
    val calendarDays: List<CalendarDayStatus>,
    val weeklyVolume: List<WeeklyMuscleVolume>,
    val recentLogs: List<WorkoutSessionLog>,
    val logsByEpochDay: Map<Long, List<WorkoutSessionLog>> = emptyMap(),
    val weeklyTrend: List<WeeklyTrendBucket> = emptyList()
)

/**
 * Répartition des séries validées par groupe musculaire pour une séance archivée.
 */
data class SessionMuscleBreakdown(
    val groupIndex: Int,
    val muscle: String,
    val setsCount: Int,
    val weeklyTargetSets: Int
)

/**
 * Détail d'un exercice effectué lors d'une séance archivée.
 */
data class ArchivedSessionExerciseDetail(
    val exerciseOrigIdx: Int,
    val variantIdx: Int,
    val muscle: String,
    val variantName: String,
    val sets: List<ArchivedSetEntry>,
    val pulleyRatio: Int? = null,
    val feeling: EffortFeeling? = null,
    val isDeload: Boolean = false,
    val prLabel: String? = null,
    val note: String = ""
)

/**
 * Détail complet d'une séance archivée (KPIs, répartition musculaire, exercices et PR).
 */
data class ArchivedSessionDetail(
    val log: WorkoutSessionLog,
    val workoutShortTab: String,
    val workoutTitle: String,
    val muscleBreakdown: List<SessionMuscleBreakdown>,
    val exercises: List<ArchivedSessionExerciseDetail>,
    val prHighlights: List<SessionPrHighlight>
)

/**
 * Meilleur record personnel historique pour une variante pratiquée.
 */
data class VariantPersonalRecord(
    val workoutIdx: Int,
    val exerciseOrigIdx: Int,
    val variantIdx: Int,
    val muscle: String,
    val variantName: String,
    val bestWeightKg: Double,
    val bestEstimated1Rm: Double,
    val bestReps: Int = 0,
    val isBodyweightMode: Boolean = false,
    val isPulley: Boolean = false,
    val pulleyRatio: Int? = null,
    val bestWeightDate: String? = null,
    val best1RmDate: String? = null,
    val sessionsCount: Int = 0,
    val exerciseId: String = ""
)

/**
 * Groupe des records personnels rattachés à une séance (PUSH, PULL, LEGS, UPPER).
 */
data class WorkoutPersonalRecordsGroup(
    val workoutIdx: Int,
    val workoutShortTab: String,
    val workoutTitle: String,
    val records: List<VariantPersonalRecord>
)

/**
 * Synthèse globale des records personnels historiques de l'utilisateur.
 */
data class PersonalRecordsSummary(
    val totalRecords: Int = 0,
    val groups: List<WorkoutPersonalRecordsGroup> = emptyList()
)

/**
 * État de la série hebdomadaire (style Duolingo).
 */
@Serializable
enum class StreakStatus {
    SECURED_THIS_WEEK,
    AT_RISK,
    INACTIVE
}

/**
 * Synthèse prête à afficher dans le widget écran d'accueil (prochaine séance + streak).
 */
@Serializable
data class WidgetDashboardSummary(
    val nextWorkoutIdx: Int,
    val nextWorkoutShortTab: String,
    val nextWorkoutTitle: String,
    val nextWorkoutSubTab: String = "",
    val isSessionInProgress: Boolean,
    val inProgressDoneSets: Int,
    val inProgressTotalSets: Int,
    val streakWeeks: Int,
    val streakStatus: StreakStatus,
    val sessionsThisWeek: Int,
    val completedWorkoutIndicesThisWeek: Set<Int>,
    val lastSessionDateLabel: String?,
    val volume7DaysKg: Double = 0.0,
    val trainedWeekdaysThisWeek: Set<Int> = emptySet(),
    val todayDayOfWeekIso: Int = 1,
    val activeProgramId: String = TrainingProgram.PPL_U.id,
    val weeklySessionsTarget: Int = 4
)
