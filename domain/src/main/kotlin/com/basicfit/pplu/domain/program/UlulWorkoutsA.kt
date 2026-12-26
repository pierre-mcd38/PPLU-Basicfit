package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.program.PpluCatalogQueries.reuseVariant

internal val ululUpperAWorkout: WorkoutPlan by lazy {
    WorkoutPlan(
    id = "upper_a",
    shortTab = "UPPER A",
    subTab = "7 Exos • 21 S.",
    tab = "1. UPPER A (7 Exos)",
    title = "SÉANCE 1 : UPPER A",
    subtitle = "2 Pectoraux • 2 Dos • Épaules Lat. • Triceps Overhead • Biceps Pupitre",
    compactCode = "UA",
    widgetLabel = "UP A",
    exercises = listOf(
        ExerciseDefinition(
            muscle = "Pectoraux (Faisceau moyen)",
            sets = "3 x 6-8",
            numSets = 3,
            repMin = 6,
            repMax = 8,
            rir = "RIR 1-2",
            rest = "3 min",
            restSec = 180,
            variants = listOf(
                reuseVariant("chest_press_machine"),
                reuseVariant("flat_bench_db"),
                reuseVariant("flat_bench_smith")
            ),
            bio = "Descends lentement (2s) jusqu'à l'étirement complet des pectoraux en bas, puis pousse de manière explosive sans décoller les épaules du dossier.",
            orderGroup = "upper_a_primary"
        ),
        ExerciseDefinition(
            muscle = "Grand Dorsal (Largeur)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1-2",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant("lat_pulldown_machine"),
                reuseVariant("pullups", overrideRest = "3 min", overrideRestSec = 180),
                reuseVariant("lat_pulldown_unilateral")
            ),
            bio = "Laisse les épaules monter en haut pour un étirement complet du grand dorsal, puis tire les coudes vers le bas et les hanches le long de la trajectoire convergente.",
            orderGroup = "upper_a_primary"
        ),
        ExerciseDefinition(
            muscle = "Haut des Pectoraux (Claviculaire)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("low_cable_fly"),
                reuseVariant("incline_press_db", overrideRest = "2m30", overrideRestSec = 150),
                reuseVariant("incline_press_smith", overrideRest = "2m30", overrideRestSec = 150)
            ),
            bio = "Trajectoire diagonale de bas en haut alignée sur les fibres claviculaires : laisse les bras s'étirer pleinement en bas/arrière (2s) puis rassemble les mains devant le haut du sternum.",
            orderGroup = "upper_a_secondary"
        ),
        ExerciseDefinition(
            muscle = "Trapèzes Moyens & Rhomboïdes",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant("tbar_row_supported"),
                reuseVariant("wide_cable_row"),
                reuseVariant("incline_db_row")
            ),
            bio = "Poitrine calée sur l'appui : laisse les omoplates s'écarter complètement en bas (étirement maximal), puis tire coudes ouverts en resserrant fort le haut du dos.",
            orderGroup = "upper_a_secondary"
        ),
        ExerciseDefinition(
            muscle = "Deltoïdes Latéraux",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("lateral_raise_cable"),
                reuseVariant("lateral_raise_machine"),
                reuseVariant("lateral_raise_db")
            ),
            bio = "Poulie réglée à hauteur de hanche pour placer la tension maximale en position étirée : croise légèrement devant la cuisse puis élève dans le plan scapulaire (30° avant) jusqu'à l'horizontale.",
            orderGroup = "upper_a_isolations"
        ),
        ExerciseDefinition(
            muscle = "Triceps (Chef Long — Étirement)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("triceps_overhead_rope"),
                reuseVariant("triceps_overhead_unilateral"),
                reuseVariant("triceps_overhead_ez")
            ),
            bio = "Dos à la poulie, buste légèrement penché et coudes fixes pointés vers l'avant/haut : laisse les avant-bras plier au maximum derrière la tête pour un étirement complet du chef long, puis étends à fond.",
            orderGroup = "upper_a_isolations"
        ),
        ExerciseDefinition(
            muscle = "Biceps (Flexion complète)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("preacher_curl_ez"),
                reuseVariant("preacher_curl_machine"),
                reuseVariant("preacher_curl_db")
            ),
            bio = "Bras plaqués sur le pupitre pour une stabilité maximale : descends lentement (2s) jusqu'à l'extension complète contrôlée (sans claquer le coude) pour maximiser l'étirement.",
            orderGroup = "upper_a_isolations"
        )
    )
)
}

internal val ululLowerAWorkout: WorkoutPlan by lazy {
    WorkoutPlan(
    id = "lower_a",
    shortTab = "LOWER A",
    subTab = "6 Exos • 18 S.",
    tab = "2. LOWER A (6 Exos)",
    title = "SÉANCE 2 : LOWER A (DOMINANTE QUADS)",
    subtitle = "6 Quads • 3 Ischios • 3 Adducteurs • 3 Mollets • 3 Abdos",
    compactCode = "LA",
    widgetLabel = "LOW A",
    exercises = listOf(
        ExerciseDefinition(
            muscle = "Quadriceps (3 Vastes) & Fessiers",
            sets = "3 x 6-8",
            numSets = 3,
            repMin = 6,
            repMax = 8,
            rir = "RIR 1-2",
            rest = "3 min",
            restSec = 180,
            variants = listOf(
                reuseVariant("hack_squat"),
                reuseVariant("leg_press_45"),
                reuseVariant("smith_squat_heels_elevated")
            ),
            bio = "Amplitude complète (mollets contre ischios) sous contrôle (2s) : maximise la flexion de genou et l'étirement des quadriceps et fessiers sans fatigue lombaire.",
            orderGroup = null
        ),
        ExerciseDefinition(
            muscle = "Ischio-jambiers (Flexion genou)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 0-1",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant("seated_leg_curl"),
                reuseVariant("lying_leg_curl"),
                reuseVariant("seated_leg_curl_unilateral")
            ),
            bio = "Hanches fléchies (buste légèrement penché en avant) pour étirer les ischios au maximum : flexion explosive et retour contrôlé sur 2s.",
            orderGroup = "lower_a_isolations"
        ),
        ExerciseDefinition(
            muscle = "Quadriceps (Droit Fémoral)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("leg_extension"),
                reuseVariant("leg_extension_unilateral"),
                reuseVariant("bulgarian_split_squat", overrideRest = "3 min", overrideRestSec = 180)
            ),
            bio = "Reculer le dossier ouvre l'angle de la hanche et cible spécifiquement le droit fémoral (seul chef du quadriceps peu recruté par le Hack Squat).",
            orderGroup = "lower_a_isolations"
        ),
        ExerciseDefinition(
            muscle = "Adducteurs (Intérieur cuisse)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("hip_adduction_machine"),
                reuseVariant("hip_adduction_cable"),
                reuseVariant("leg_press_45_sumo", overrideRest = "2m30", overrideRestSec = 150)
            ),
            bio = "Laisse les boudins s'ouvrir lentement (2s) jusqu'à un étirement profond de l'intérieur des cuisses, marque une micro-pause puis resserre avec contrôle.",
            orderGroup = "lower_a_isolations"
        ),
        ExerciseDefinition(
            muscle = "Mollets (Jambes tendues)",
            sets = "3 x 8-12",
            numSets = 3,
            repMin = 8,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("calf_raise_leg_press"),
                reuseVariant("calf_raise_standing_machine"),
                reuseVariant("calf_raise_smith")
            ),
            bio = "Genoux tendus (sans hyperextension) : marque 2 secondes complètes d'arrêt en bas en étirement profond pour dissiper le rebond du tendon d'Achille.",
            orderGroup = "lower_a_finishers"
        ),
        ExerciseDefinition(
            muscle = "Sangle Abdominale",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("cable_crunch"),
                reuseVariant("hanging_leg_raise"),
                reuseVariant("crunch_machine")
            ),
            bio = "Enroule la colonne lombaire (sternum vers pubis) hanches fixes sans tirer avec les bras, puis remonte en contrôlant l'étirement.",
            orderGroup = "lower_a_finishers"
        )
    )
)
}
