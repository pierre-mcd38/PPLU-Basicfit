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
 * Définit une séance complète (PUSH, PULL, LEGS, UPPER).
 */
data class WorkoutPlan(
    val id: String,
    val shortTab: String,
    val subTab: String,
    val tab: String,
    val title: String,
    val subtitle: String,
    val exercises: List<ExerciseDefinition>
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
