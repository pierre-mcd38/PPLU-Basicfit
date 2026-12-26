package com.basicfit.pplu.domain.model

/**
 * Définit une variante d'exercice (Principal, V1 ou V2) avec sa prise et consigne biomécanique.
 */
data class ExerciseVariant(
    val name: String,
    val grip: String,
    val bio: String,
    val shortLabel: String = "",
    val rest: String? = null,
    val restSec: Int? = null,
    val id: String = ""
) {
    fun displayTabLabel(index: Int): String =
        shortLabel.ifBlank { if (index == 0) "Principal" else "Variante V$index" }
}

/**
 * Définit un exercice dans une séance du programme PPLU.
 */
data class ExerciseDefinition(
    val muscle: String,
    val sets: String,
    val numSets: Int,
    val repMin: Int,
    val repMax: Int,
    val rir: String,
    val rest: String,
    val restSec: Int,
    val variants: List<ExerciseVariant>,
    val bio: String,
    val orderGroup: String? = null
) {
    fun effectiveRest(variant: ExerciseVariant? = null): String =
        variant?.rest?.takeIf { it.isNotBlank() } ?: rest

    fun effectiveRestSec(variant: ExerciseVariant? = null): Int =
        variant?.restSec?.takeIf { it > 0 } ?: restSec
}

/**
 * Catalogue des programmes d'entraînement supportés par l'application.
 */
enum class TrainingProgram(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val sessionsSummary: String,
    val balanceSummary: String,
    val exportTag: String
) {
    PPL_U(
        id = "ppl_u",
        displayName = "PPL + U",
        shortBadge = "PPL + U",
        sessionsSummary = "Push • Pull • Legs • Upper",
        balanceSummary = "3 séances haut • 1 séance bas • 78 séries/sem.",
        exportTag = "PPLU"
    ),
    UL_UL(
        id = "ul_ul",
        displayName = "UL + UL",
        shortBadge = "UL + UL",
        sessionsSummary = "Upper A • Lower A • Upper B • Lower B",
        balanceSummary = "2 séances haut • 2 séances bas • 75 séries/sem.",
        exportTag = "ULUL"
    );

    companion object {
        fun fromId(raw: String?): TrainingProgram =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: PPL_U
    }
}

/**
 * Définit une séance complète (ex. PUSH, PULL, LEGS, UPPER, UPPER A, LOWER A...).
 */
data class WorkoutPlan(
    val id: String,
    val shortTab: String,
    val subTab: String,
    val tab: String,
    val title: String,
    val subtitle: String,
    val exercises: List<ExerciseDefinition>,
    val compactCode: String = "",
    val widgetLabel: String = ""
) {
    fun displayWidgetLabel(): String = widgetLabel.ifBlank { shortTab }
}

/**
 * Regroupe les séances (indices globaux) et le volume cible d'un programme donné.
 */
data class ProgramDefinition(
    val program: TrainingProgram,
    val workoutIndices: List<Int>,
    val volumeData: List<VolumeMetric>
)

/**
 * Volume hebdomadaire cible par groupe musculaire.
 */
data class VolumeMetric(
    val muscle: String,
    val sets: Int,
    val target: String
)

/**
 * Règle biomécanique affichée dans l'onglet Système.
 */
data class BiomechanicsRule(
    val title: String,
    val desc: String
)
