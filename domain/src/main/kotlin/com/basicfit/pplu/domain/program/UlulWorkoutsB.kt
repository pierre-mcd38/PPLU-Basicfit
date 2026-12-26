package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.WorkoutPlan
import com.basicfit.pplu.domain.program.PpluCatalogQueries.reuseVariant

internal val ululUpperBWorkout: WorkoutPlan by lazy {
    WorkoutPlan(
    id = "upper_b",
    shortTab = "UPPER B",
    subTab = "7 Exos • 21 S.",
    tab = "3. UPPER B (7 Exos)",
    title = "SÉANCE 3 : UPPER B",
    subtitle = "Pecs Incliné • 2 Dos • Épaules Ant./Post. • Biceps Étiré • Triceps Pushdown",
    compactCode = "UB",
    widgetLabel = "UP B",
    exercises = listOf(
        ExerciseDefinition(
            muscle = "Pectoraux (Claviculaire)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1-2",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant("incline_press_db"),
                reuseVariant("incline_press_machine"),
                reuseVariant("incline_press_smith")
            ),
            bio = "Banc incliné à 30° : descends profondément (2s) de chaque côté du haut des pectoraux pour un étirement maximal du faisceau claviculaire.",
            orderGroup = "upper_b_primary"
        ),
        ExerciseDefinition(
            muscle = "Grand Dorsal (Épaisseur basse)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1-2",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant("chest_supported_row_machine"),
                reuseVariant("seated_cable_row_vbar"),
                reuseVariant("single_arm_db_row")
            ),
            bio = "Poitrine collée au boudin, laisse les épaules partir en protraction en avant pour étirer le grand dorsal, puis tire les coudes vers les hanches.",
            orderGroup = "upper_b_primary"
        ),
        ExerciseDefinition(
            muscle = "Deltoïdes Antérieurs & Moyens",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1-2",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant("shoulder_press_machine"),
                reuseVariant("shoulder_press_db"),
                reuseVariant("shoulder_press_smith")
            ),
            bio = "Pousse dans le plan scapulaire (coudes à 30° devant soi) avec une descente contrôlée (2s) en amplitude complète jusqu'à hauteur des épaules/oreilles.",
            orderGroup = "upper_b_secondary"
        ),
        ExerciseDefinition(
            muscle = "Haut du Dos (Trapèzes & Rhomboïdes)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant(
                    "wide_cable_row",
                    overrideName = "Rowing coudes ouverts poulie basse barre large / MAG"
                ),
                reuseVariant("tbar_row_supported"),
                reuseVariant("upper_back_row_machine")
            ),
            bio = "Laisse les omoplates partir en protraction complète en avant, puis tire vers le bas du sternum coudes ouverts à 45-60°.",
            orderGroup = "upper_b_secondary"
        ),
        ExerciseDefinition(
            muscle = "Deltoïdes Postérieurs",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("reverse_pec_deck"),
                reuseVariant("cross_cable_rear_delt"),
                reuseVariant("seated_facepull")
            ),
            bio = "Pousse les mains vers l'arrière et l'extérieur en gardant les omoplates stables (sans les écraser excessivement) pour isoler le deltoïde postérieur.",
            orderGroup = "upper_b_isolations"
        ),
        ExerciseDefinition(
            muscle = "Biceps (Chef Long — Étirement)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("bayesian_curl"),
                reuseVariant("incline_curl_db"),
                reuseVariant("cable_curl_ez")
            ),
            bio = "Fais un pas en avant dos à la poulie pour placer le coude derrière le buste : étirement maximal du chef long du biceps sous tension continue tout au long du mouvement.",
            orderGroup = "upper_b_isolations"
        ),
        ExerciseDefinition(
            muscle = "Triceps (Chefs Latéral & Médial)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                reuseVariant("triceps_pushdown_bar"),
                reuseVariant("triceps_pushdown_unilateral"),
                reuseVariant("triceps_pushdown_rope")
            ),
            bio = "Coudes verrouillés contre les côtes et épaules fixes : laisse remonter les avant-bras jusqu'à flexion complète puis verrouille fermement en bas.",
            orderGroup = "upper_b_isolations"
        )
    )
)
}

internal val ululLowerBWorkout: WorkoutPlan by lazy {
    WorkoutPlan(
    id = "lower_b",
    shortTab = "LOWER B",
    subTab = "5 Exos • 15 S.",
    tab = "4. LOWER B (5 Exos)",
    title = "SÉANCE 4 : LOWER B (CHAÎNE POSTÉRIEURE)",
    subtitle = "6 Ischios/Fessiers • 3 Quads Volume • 3 Mollets • 3 Abdos",
    compactCode = "LB",
    widgetLabel = "LOW B",
    exercises = listOf(
        ExerciseDefinition(
            muscle = "Chaîne Postérieure (Ischios & Fessiers)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1-2",
            rest = "3 min",
            restSec = 180,
            variants = listOf(
                reuseVariant("rdl_smith"),
                reuseVariant("hip_thrust_machine"),
                reuseVariant("good_morning_lever")
            ),
            bio = "Genoux très légèrement déverrouillés et dos plat : pousse les hanches loin en arrière en descendant lentement (2-3s) jusqu'à l'étirement maximal des ischios (mi-tibia), puis contracte les fessiers pour remonter.",
            orderGroup = null
        ),
        ExerciseDefinition(
            muscle = "Quadriceps & Fessiers (Volume)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1-2",
            rest = "3 min",
            restSec = 180,
            variants = listOf(
                reuseVariant("leg_press_45"),
                reuseVariant("bulgarian_split_squat"),
                reuseVariant("hack_squat")
            ),
            bio = "Bas du dos et bassin plaqués au dossier en permanence : descends en amplitude complète sous contrôle (2s) pour stimuler les quadriceps et fessiers en volume.",
            orderGroup = null
        ),
        ExerciseDefinition(
            muscle = "Ischio-jambiers (Flexion genou)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                reuseVariant("lying_leg_curl"),
                reuseVariant("seated_leg_curl"),
                reuseVariant("seated_leg_curl_unilateral")
            ),
            bio = "Maintiens fermement les hanches collées au banc sans cambrer les lombaires, fléchis complètement les genoux et retiens 2s le retour.",
            orderGroup = null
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
                reuseVariant("calf_raise_standing_machine"),
                reuseVariant("calf_raise_leg_press"),
                reuseVariant("calf_raise_smith")
            ),
            bio = "Genoux tendus et gainés : descends talons au plus bas avec 2s de pause en étirement avant une poussée explosive sur le gros orteil.",
            orderGroup = "lower_b_finishers"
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
                reuseVariant("hanging_leg_raise"),
                reuseVariant("cable_crunch"),
                reuseVariant("crunch_machine")
            ),
            bio = "Enroule activement le bassin vers le sternum en haut du mouvement (flexion spinale pure, pas seulement lever les jambes) et retiens 2s la descente.",
            orderGroup = "lower_b_finishers"
        )
    )
)
}
