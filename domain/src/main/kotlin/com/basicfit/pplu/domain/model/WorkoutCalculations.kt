package com.basicfit.pplu.domain.model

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
    val bestEstimated1Rm: Double
)

/**
 * Synthèse des records personnels (PR) d'une variante.
 */
data class PrSummary(
    val bestWeightKg: Double,
    val bestEstimated1Rm: Double,
    val currentBeatsPr: Boolean
)
