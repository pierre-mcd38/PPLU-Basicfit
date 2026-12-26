package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.WorkoutPlan

internal val ppluPushWorkout: WorkoutPlan = WorkoutPlan(
    id = "push",
    shortTab = "PUSH",
    subTab = "6 Exos • 18 S.",
    tab = "1. PUSH (6 Exos)",
    title = "SÉANCE 1 : PUSH",
    subtitle = "2 Pectoraux • 2 Épaules • 2 Triceps (3 séries effectives • Amplitude complète)",
    compactCode = "P",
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
                ExerciseVariant(
                    id = "chest_press_machine",
                    name = "Chest Press convergente / assise",
                    grip = "Poignées horizontales ou semi-pronation, épaules basses et omoplates serrées",
                    bio = "Descends lentement (2s) jusqu'à l'étirement complet des pectoraux en bas, puis pousse de manière explosive sans décoller les épaules du dossier.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "flat_bench_db",
                    name = "Développé couché haltères",
                    grip = "Prise semi-pronation à 30-45° (haltères légèrement en biais)",
                    bio = "Coudes à 45° du buste, descends les haltères sous la ligne du torse pour un étirement profond des pectoraux (2s), puis remonte en convergeant légèrement.",
                    shortLabel = "Haltères"
                ),
                ExerciseVariant(
                    id = "flat_bench_smith",
                    name = "Cadre guidé plat",
                    grip = "Prise pronation 1,5x largeur d'épaules, poignets alignés",
                    bio = "Coudes à 45°, contrôle la descente (2s) jusqu'à effleurer le milieu des pectoraux pour maximiser l'étirement sous tension.",
                    shortLabel = "Guidé"
                )
            ),
            bio = "Descends lentement (2s) jusqu'à l'étirement complet des pectoraux en bas, puis pousse de manière explosive sans décoller les épaules du dossier.",
            orderGroup = null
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
                ExerciseVariant(
                    id = "shoulder_press_machine",
                    name = "Shoulder Press machine (convergente)",
                    grip = "Poignées ergonomiques pronation ou neutres, coudes légèrement devant le buste",
                    bio = "Pousse dans le plan scapulaire (coudes à 30° devant soi) avec une descente contrôlée (2s) en amplitude complète jusqu'à hauteur des épaules/oreilles.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "shoulder_press_db",
                    name = "Développé épaules haltères (75-80°)",
                    grip = "Prise pronation ou semi-pronation, coudes à 30° devant le buste",
                    bio = "Dossier à 75-80°, descends les haltères en amplitude complète jusqu'aux épaules/oreilles pour étirer les deltoïdes, puis pousse sans cambrer les lombaires.",
                    shortLabel = "Haltères"
                ),
                ExerciseVariant(
                    id = "shoulder_press_smith",
                    name = "Développé militaire cadre guidé assis",
                    grip = "Prise pronation légèrement plus large que les épaules",
                    bio = "Banc à 80° devant la barre, descends sous contrôle jusqu'au niveau du menton/clavicules pour une surcharge maximale très stable.",
                    shortLabel = "Guidé"
                )
            ),
            bio = "Pousse dans le plan scapulaire (coudes à 30° devant soi) avec une descente contrôlée (2s) en amplitude complète jusqu'à hauteur des épaules/oreilles.",
            orderGroup = "push_secondary"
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
                ExerciseVariant(
                    id = "low_cable_fly",
                    name = "Écarté poulie basse (de bas en haut)",
                    grip = "Poignées D en prise neutre/semi-supination, coudes légèrement fléchis (15-20°)",
                    bio = "Trajectoire diagonale de bas en haut alignée sur les fibres claviculaires : laisse les bras s'étirer pleinement en bas/arrière (2s) puis rassemble les mains devant le haut du sternum.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "incline_press_db",
                    name = "Développé incliné haltères (30°)",
                    grip = "Prise semi-pronation à 30-45°",
                    bio = "Banc incliné à 30° : descends profondément de chaque côté du haut des pectoraux (2s) pour maximiser l'étirement du faisceau claviculaire.",
                    shortLabel = "Haltères",
                    rest = "2m30",
                    restSec = 150
                ),
                ExerciseVariant(
                    id = "incline_press_smith",
                    name = "Cadre guidé incliné (30°)",
                    grip = "Prise pronation 1,5x largeur d'épaules, poignets alignés",
                    bio = "Banc à 30°, descends la barre sous contrôle jusqu'à effleurer le haut des pectoraux (sous les clavicules) avant de pousser.",
                    shortLabel = "Guidé",
                    rest = "2m30",
                    restSec = 150
                )
            ),
            bio = "Trajectoire diagonale de bas en haut alignée sur les fibres claviculaires : laisse les bras s'étirer pleinement en bas/arrière (2s) puis rassemble les mains devant le haut du sternum.",
            orderGroup = "push_secondary"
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
                    id = "lateral_raise_cable",
                    name = "Élévations latérales poulie (hauteur hanche)",
                    grip = "Poignée D ou sangle de poignet (poulie réglée hauteur de hanche/poignet)",
                    bio = "Poulie réglée à hauteur de hanche pour placer la tension maximale en position étirée : croise légèrement devant la cuisse puis élève dans le plan scapulaire (30° avant) jusqu'à l'horizontale.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "lateral_raise_machine",
                    name = "Machine élévations latérales",
                    grip = "Mains relâchées, poussée directe par les coudes",
                    bio = "Pousse uniquement avec les coudes contre les boudins jusqu'à l'horizontale avec une phase négative contrôlée (2s) sans hausser les trapèzes.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "lateral_raise_db",
                    name = "Élévations latérales haltères assis",
                    grip = "Prise neutre, paumes vers les cuisses",
                    bio = "Buste gainé sans élan, monte dans le plan scapulaire (30° devant soi) jusqu'à l'horizontale et retiens 2s à la descente.",
                    shortLabel = "Haltères"
                )
            ),
            bio = "Poulie réglée à hauteur de hanche pour placer la tension maximale en position étirée : croise légèrement devant la cuisse puis élève dans le plan scapulaire (30° avant) jusqu'à l'horizontale.",
            orderGroup = "push_isolations"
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
                ExerciseVariant(
                    id = "triceps_overhead_rope",
                    name = "Extensions triceps Overhead poulie (corde)",
                    grip = "Corde double en prise neutre • Dos à la poulie (hauteur bassin/milieu)",
                    bio = "Dos à la poulie, buste légèrement penché et coudes fixes pointés vers l'avant/haut : laisse les avant-bras plier au maximum derrière la tête pour un étirement complet du chef long, puis étends à fond.",
                    shortLabel = "Corde"
                ),
                ExerciseVariant(
                    id = "triceps_overhead_unilateral",
                    name = "Extensions triceps Overhead poulie unilatéral",
                    grip = "Sangle, poignée D ou boule du câble • Un bras, coude fixe aligné au câble",
                    bio = "Bras au-dessus de la tête aligné dans l'axe du câble : flexion complète du coude en bas pour étirer le chef long au maximum, puis extension complète.",
                    shortLabel = "Unilatéral"
                ),
                ExerciseVariant(
                    id = "triceps_overhead_ez",
                    name = "Extensions triceps Overhead poulie (barre EZ)",
                    grip = "Barre EZ courte à la poulie • Dos à la poulie, coudes serrés",
                    bio = "Excellente stabilité pour charger lourd en position étirée : garde les coudes fixes et descends les mains loin derrière la tête avant d'étendre complètement.",
                    shortLabel = "Barre EZ"
                )
            ),
            bio = "Dos à la poulie, buste légèrement penché et coudes fixes pointés vers l'avant/haut : laisse les avant-bras plier au maximum derrière la tête pour un étirement complet du chef long, puis étends à fond.",
            orderGroup = "push_isolations"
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
                ExerciseVariant(
                    id = "triceps_pushdown_bar",
                    name = "Extensions triceps poulie haute (Barre V / droite)",
                    grip = "Barre en V ou barre droite courte en pronation/semi-pronation",
                    bio = "Coudes verrouillés contre les côtes et épaules fixes : laisse remonter les avant-bras jusqu'à flexion complète puis verrouille fermement en bas.",
                    shortLabel = "Barre V"
                ),
                ExerciseVariant(
                    id = "triceps_pushdown_unilateral",
                    name = "Extension poulie haute unilatérale (sangle / boule)",
                    grip = "Sangle de poignet, poignée D ou boule du câble en prise neutre",
                    bio = "Aligne l'épaule, le coude et le câble en unilatéral : étends le bras le long de la hanche en contrôlant 2s le retour.",
                    shortLabel = "Unilatéral"
                ),
                ExerciseVariant(
                    id = "triceps_pushdown_rope",
                    name = "Extensions poulie haute corde",
                    grip = "Corde double (ou double corde longue) en prise neutre",
                    bio = "Coudes fixes le long du buste : ouvre légèrement la corde en bas pour obtenir une contraction maximale des chefs latéral et médial.",
                    shortLabel = "Corde"
                )
            ),
            bio = "Coudes verrouillés contre les côtes et épaules fixes : laisse remonter les avant-bras jusqu'à flexion complète puis verrouille fermement en bas.",
            orderGroup = "push_isolations"
        )
    )
)
