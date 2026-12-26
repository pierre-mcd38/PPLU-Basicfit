package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.WorkoutPlan

internal val ppluUpperWorkout: WorkoutPlan = WorkoutPlan(
    id = "upper",
    shortTab = "UPPER",
    subTab = "7 Exos • 21 S.",
    tab = "4. UPPER (7 Exos)",
    title = "SÉANCE 4 : UPPER",
    subtitle = "Alternance Pecs / Dos • Épaules • Biceps Étiré • Triceps Pushdown",
    compactCode = "U",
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
                ExerciseVariant(
                    id = "incline_press_db",
                    name = "Développé incliné haltères (30°)",
                    grip = "Prise semi-pronation à 30-45°",
                    bio = "Banc incliné à 30° : descends profondément (2s) de chaque côté du haut des pectoraux pour un étirement maximal du faisceau claviculaire.",
                    shortLabel = "Haltères"
                ),
                ExerciseVariant(
                    id = "incline_press_machine",
                    name = "Machine Développé incliné convergente",
                    grip = "Poignées ergonomiques pronation ou semi-pronation, épaules basses",
                    bio = "Stabilité maximale et trajectoire convergente : règle le siège pour obtenir un étirement complet du haut des pecs en bas avant de pousser.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "incline_press_smith",
                    name = "Développé incliné cadre guidé (30°)",
                    grip = "Prise pronation 1,5x largeur d'épaules, poignets alignés",
                    bio = "Banc à 30°, descends la barre sous contrôle (2s) jusqu'à effleurer le haut du torse avant de pousser de manière explosive.",
                    shortLabel = "Guidé"
                )
            ),
            bio = "Banc incliné à 30° : descends profondément (2s) de chaque côté du haut des pectoraux pour un étirement maximal du faisceau claviculaire.",
            orderGroup = "upper_primary"
        ),
        ExerciseDefinition(
            muscle = "Grand Dorsal (Fibres basses)",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1-2",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                ExerciseVariant(
                    id = "lat_pulldown_close_grip",
                    name = "Tirage vertical prise serrée",
                    grip = "Triangle double (poignée V) en prise neutre serrée",
                    bio = "Laisse les bras s'étirer complètement en haut, puis tire les coudes devant toi dans le plan sagittal vers les hanches pour recruter le grand dorsal bas.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "pullups",
                    name = "Tractions lestées / assistées",
                    grip = "Poignées parallèles prise neutre ou pronation",
                    bio = "Amplitude complète bras tendus en bas pour un étirement maximal du grand dorsal, puis monte le torse vers la barre sous contrôle.",
                    shortLabel = "Tractions",
                    rest = "3 min",
                    restSec = 180
                ),
                ExerciseVariant(
                    id = "lat_pulldown_unilateral",
                    name = "Tirage poulie haute unilatéral",
                    grip = "Poignée D ou sangle en prise neutre",
                    bio = "Étirement complet en haut puis tirage du coude vers la hanche dans le plan sagittal, buste fixe.",
                    shortLabel = "Unilatéral"
                )
            ),
            bio = "Laisse les bras s'étirer complètement en haut, puis tire les coudes devant toi dans le plan sagittal vers les hanches pour recruter le grand dorsal bas.",
            orderGroup = "upper_primary"
        ),
        ExerciseDefinition(
            muscle = "Pectoraux (Isolation & Étirement)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                ExerciseVariant(
                    id = "pec_deck",
                    name = "Pec Deck assis (Butterfly)",
                    grip = "Poignées verticales ou horizontales, coudes légèrement fléchis",
                    bio = "Règle les bras en arrière pour aller chercher un étirement profond et contrôlé des pectoraux (2s), puis rassemble les coudes devant la poitrine.",
                    shortLabel = "Pec Deck"
                ),
                ExerciseVariant(
                    id = "cable_fly_mid",
                    name = "Écarté poulie vis-à-vis (banc assis ou debout)",
                    grip = "Poignées D ou sangles (poulies hauteur d'épaules/pectoraux)",
                    bio = "Dos calé sur un banc à 80° (ou debout stable) : ouvre grand les bras en arrière pour étirer les pecs au maximum, puis ferme devant le sternum.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "weighted_dips",
                    name = "Dips lestés (buste penché)",
                    grip = "Barres parallèles largeur moyenne, buste incliné à 30° en avant",
                    bio = "Descends profondément en ouvrant légèrement les coudes pour un étirement massif des pectoraux, puis repousse sans verrouiller brusquement.",
                    shortLabel = "Dips",
                    rest = "2m30",
                    restSec = 150
                )
            ),
            bio = "Règle les bras en arrière pour aller chercher un étirement profond et contrôlé des pectoraux (2s), puis rassemble les coudes devant la poitrine.",
            orderGroup = "upper_secondary"
        ),
        ExerciseDefinition(
            muscle = "Haut du Dos & Arrière d'Épaule",
            sets = "3 x 8-10",
            numSets = 3,
            repMin = 8,
            repMax = 10,
            rir = "RIR 1",
            rest = "2m30",
            restSec = 150,
            variants = listOf(
                ExerciseVariant(
                    id = "wide_cable_row",
                    name = "Rowing poulie basse barre large / MAG",
                    grip = "Barre large pronation ou barre MAG large",
                    bio = "Laisse les omoplates partir en protraction complète en avant, puis tire vers le bas du sternum coudes ouverts à 45-60°.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "tbar_row_supported",
                    name = "Rowing T-Bar appuyé",
                    grip = "Poignées larges en pronation ou semi-pronation",
                    bio = "Poitrine collée à l'appui : étirement complet en bas (protraction) puis tirage coudes ouverts à 45-60° en serrant les omoplates.",
                    shortLabel = "T-Bar"
                ),
                ExerciseVariant(
                    id = "upper_back_row_machine",
                    name = "Machine Rowing haut du dos (convergente)",
                    grip = "Poignées hautes pronation/semi-pronation, coudes à 45-60°",
                    bio = "Siège réglé pour tirer à hauteur du sternum avec étirement profond en avant et contraction nette du haut du dos.",
                    shortLabel = "Machine"
                )
            ),
            bio = "Laisse les omoplates partir en protraction complète en avant, puis tire vers le bas du sternum coudes ouverts à 45-60°.",
            orderGroup = "upper_secondary"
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
                ExerciseVariant(
                    id = "lateral_raise_machine",
                    name = "Élévations latérales machine",
                    grip = "Mains ouvertes relâchées, poussée uniquement par les coudes",
                    bio = "Pousse uniquement avec les coudes contre les boudins jusqu'à l'horizontale avec un contrôle de 2s à la descente pour isoler le deltoïde moyen.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "lateral_raise_cable",
                    name = "Élévations latérales poulie (hauteur hanche)",
                    grip = "Poignée D ou sangle, poulie réglée à hauteur de hanche",
                    bio = "Tension maximale en position étirée : croise devant la cuisse puis élève dans le plan scapulaire (30° avant) jusqu'à l'horizontale.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "lateral_raise_db",
                    name = "Élévations latérales haltères",
                    grip = "Prise neutre, paumes tournées vers les cuisses",
                    bio = "Monte dans le plan scapulaire (30° vers l'avant) jusqu'à l'horizontale sans élan du buste ni haussement d'épaules.",
                    shortLabel = "Haltères"
                )
            ),
            bio = "Pousse uniquement avec les coudes contre les boudins jusqu'à l'horizontale avec un contrôle de 2s à la descente pour isoler le deltoïde moyen.",
            orderGroup = "upper_isolations"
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
                ExerciseVariant(
                    id = "bayesian_curl",
                    name = "Bayesian Curl (dos à la poulie basse)",
                    grip = "Poignée D ou sangle en supination • Dos à la poulie basse (unilatéral ou bilatéral)",
                    bio = "Fais un pas en avant dos à la poulie pour placer le coude derrière le buste : étirement maximal du chef long du biceps sous tension continue tout au long du mouvement.",
                    shortLabel = "Bayesian"
                ),
                ExerciseVariant(
                    id = "incline_curl_db",
                    name = "Curl incliné haltères (banc 45°)",
                    grip = "Prise supination, bras pendants verticalement derrière le buste",
                    bio = "Dos calé sur un banc à 45°, garde les coudes fixes légèrement en arrière du torse pour un étirement maximal du chef long à chaque rep.",
                    shortLabel = "Haltères"
                ),
                ExerciseVariant(
                    id = "cable_curl_ez",
                    name = "Curl poulie basse barre EZ (face poulie)",
                    grip = "Barre EZ courte sur le pli extérieur en semi-supination",
                    bio = "Face à la poulie basse, coudes fixes le long des côtes : flexion complète et retour contrôlé sur 2s avec tension constante.",
                    shortLabel = "Barre EZ"
                )
            ),
            bio = "Fais un pas en avant dos à la poulie pour placer le coude derrière le buste : étirement maximal du chef long du biceps sous tension continue tout au long du mouvement.",
            orderGroup = "upper_isolations"
        ),
        ExerciseDefinition(
            muscle = "Triceps (Chefs Latéral & Médial — Pushdown)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                ExerciseVariant(
                    id = "triceps_pushdown_bar",
                    name = "Extensions poulie haute (barre V ou corde)",
                    grip = "Barre en V ou corde double en prise neutre/semi-pronation",
                    bio = "Coudes verrouillés le long des côtes : extension complète vers le bas avec phase négative contrôlée de 2s.",
                    shortLabel = "Pushdown"
                ),
                ExerciseVariant(
                    id = "triceps_overhead_unilateral",
                    name = "Extensions triceps Overhead poulie unilatéral",
                    grip = "Sangle, poignée D ou boule du câble • Coude fixe aligné au câble",
                    bio = "Un bras à la fois, bras au-dessus de la tête aligné au câble : flexion complète du coude en bas pour étirer au maximum le chef long, puis extension complète.",
                    shortLabel = "Unilatéral"
                ),
                ExerciseVariant(
                    id = "triceps_overhead_rope",
                    name = "Extensions triceps Overhead poulie (corde)",
                    grip = "Corde double en prise neutre • Dos à la poulie (hauteur bassin/milieu)",
                    bio = "Dos à la poulie, coudes fixes pointés vers le haut : laisse la corde descendre loin derrière la nuque (étirement complet) puis tends fermement les bras.",
                    shortLabel = "Overhead"
                )
            ),
            bio = "Coudes verrouillés le long des côtes : extension complète vers le bas avec phase négative contrôlée de 2s.",
            orderGroup = "upper_isolations"
        )
    )
)
