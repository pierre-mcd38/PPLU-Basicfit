package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.BiomechanicsRule
import com.basicfit.pplu.domain.model.ProgramDefinition
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VolumeMetric

/**
 * Volumes hebdomadaires cibles, définitions de programmes, règles biomécaniques
 * et correspondance exercice -> groupe musculaire.
 */
internal object PpluProgramRules {

    val ppluVolumeData: List<VolumeMetric> = listOf(
        VolumeMetric("Pectoraux (Moyen & Claviculaire)", 12, "10-14 séries (6 Push + 6 Upper)"),
        VolumeMetric("Dos (Grand Dorsal, Trapèzes, Rhomboïdes)", 15, "12-16 séries (9 Pull + 6 Upper)"),
        VolumeMetric("Épaules (Antérieur, Latéral, Postérieur)", 12, "10-14 séries (6 Push + 3 Pull + 3 Upper)"),
        VolumeMetric("Biceps & Brachio-radial (Avant-bras)", 9, "8-12 séries (6 Pull + 3 Upper)"),
        VolumeMetric("Triceps (Chef Long, Latéral & Médial)", 9, "8-12 séries (6 Push + 3 Upper)"),
        VolumeMetric("Quadriceps, Fessiers & Adducteurs", 9, "6 Quads + 3 Adducteurs (Haute intensité)"),
        VolumeMetric("Ischios, Mollets & Sangle Abdominale", 12, "6 Ischios/Fessiers + 3 Mollets + 3 Abdos")
    )

    private val ululVolumeData: List<VolumeMetric> = listOf(
        VolumeMetric("Pectoraux (Moyen & Claviculaire)", 9, "8-12 séries (6 Upper A + 3 Upper B)"),
        VolumeMetric("Dos (Grand Dorsal, Trapèzes, Rhomboïdes)", 12, "12-16 séries (6 Upper A + 6 Upper B)"),
        VolumeMetric("Épaules (Antérieur, Latéral, Postérieur)", 9, "8-12 séries (3 Upper A + 6 Upper B)"),
        VolumeMetric("Biceps & Brachio-radial (Avant-bras)", 6, "6-9 séries (3 Upper A + 3 Upper B)"),
        VolumeMetric("Triceps (Chef Long, Latéral & Médial)", 6, "6-9 séries (3 Upper A + 3 Upper B)"),
        VolumeMetric("Quadriceps, Fessiers & Adducteurs", 12, "9 Lower A + 3 Lower B (Fréquence ×2)"),
        VolumeMetric("Ischios, Mollets & Sangle Abdominale", 21, "9 Lower A + 12 Lower B (Fréquence ×2)")
    )

    val programDefinitions: Map<TrainingProgram, ProgramDefinition> = mapOf(
        TrainingProgram.PPL_U to ProgramDefinition(
            program = TrainingProgram.PPL_U,
            workoutIndices = listOf(0, 1, 2, 3),
            volumeData = ppluVolumeData
        ),
        TrainingProgram.UL_UL to ProgramDefinition(
            program = TrainingProgram.UL_UL,
            workoutIndices = listOf(4, 5, 6, 7),
            volumeData = ululVolumeData
        )
    )

    val biomechanicsRules: List<BiomechanicsRule> = listOf(
        BiomechanicsRule(
            title = "3 séries effectives (Zéro Junk Volume)",
            desc = "100 % des exercices sont calibrés en 3 séries (6-12 reps, RIR 0-2, repos 2 à 3 min) pour maximiser le recrutement moteur sans fatigue parasite."
        ),
        BiomechanicsRule(
            title = "Amplitude complète & Étirement sous tension",
            desc = "Descends sous contrôle (2s) jusqu'à l'étirement maximal du muscle cible sur chaque exercice (pectoraux, dos, ischios, biceps, triceps Overhead)."
        ),
        BiomechanicsRule(
            title = "Stabilité & Surcharge Progressive",
            desc = "Priorité aux machines guidées/convergentes, poulies et appuis thoraciques pour pousser proche de l'échec en sécurité et progresser séance après séance."
        ),
        BiomechanicsRule(
            title = "Profils de résistance complémentaires",
            desc = "Chaque muscle est stimulé en position étirée (Overhead, Bayesian, RDL, Incliné) et en position raccourcie/milieu (Pupitre, Pushdown, Pec Deck)."
        )
    )

    private val volumeGroupMap: Map<Pair<Int, Int>, Int> = mapOf(
        // PPL + U (0..3)
        (0 to 0) to 0, (0 to 2) to 0, // PUSH: Pectoraux
        (0 to 1) to 2, (0 to 3) to 2, // PUSH: Épaules
        (0 to 4) to 4, (0 to 5) to 4, // PUSH: Triceps
        (1 to 0) to 1, (1 to 1) to 1, (1 to 2) to 1, // PULL: Dos
        (1 to 3) to 2,                // PULL: Épaules (Deltoïdes postérieurs)
        (1 to 4) to 3, (1 to 5) to 3, // PULL: Biceps & Avant-bras
        (2 to 0) to 5, (2 to 3) to 5, (2 to 4) to 5, // LEGS: Quadriceps & Adducteurs
        (2 to 1) to 6, (2 to 2) to 6, (2 to 5) to 6, (2 to 6) to 6, // LEGS: Ischios, Mollets & Abdos
        (3 to 0) to 0, (3 to 2) to 0, // UPPER: Pectoraux
        (3 to 1) to 1, (3 to 3) to 1, // UPPER: Dos
        (3 to 4) to 2,                // UPPER: Épaules
        (3 to 5) to 3,                // UPPER: Biceps
        (3 to 6) to 4,                // UPPER: Triceps
        // UL + UL (4..7)
        (4 to 0) to 0, (4 to 2) to 0, // UPPER A: Pectoraux
        (4 to 1) to 1, (4 to 3) to 1, // UPPER A: Dos
        (4 to 4) to 2,                // UPPER A: Épaules
        (4 to 5) to 4,                // UPPER A: Triceps
        (4 to 6) to 3,                // UPPER A: Biceps
        (5 to 0) to 5, (5 to 2) to 5, (5 to 3) to 5, // LOWER A: Quads & Adducteurs
        (5 to 1) to 6, (5 to 4) to 6, (5 to 5) to 6, // LOWER A: Ischios, Mollets & Abdos
        (6 to 0) to 0,                // UPPER B: Pectoraux
        (6 to 1) to 1, (6 to 3) to 1, // UPPER B: Dos
        (6 to 2) to 2, (6 to 4) to 2, // UPPER B: Épaules
        (6 to 5) to 3,                // UPPER B: Biceps
        (6 to 6) to 4,                // UPPER B: Triceps
        (7 to 0) to 6, (7 to 2) to 6, (7 to 3) to 6, (7 to 4) to 6, // LOWER B: Ischios, Mollets & Abdos
        (7 to 1) to 5                 // LOWER B: Quadriceps & Fessiers
    )

    fun volumeGroupIndexFor(workoutIdx: Int, origIdx: Int): Int? =
        volumeGroupMap[workoutIdx to origIdx]
}
