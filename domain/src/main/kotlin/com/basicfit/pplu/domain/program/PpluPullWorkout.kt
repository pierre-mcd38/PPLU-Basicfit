package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.WorkoutPlan

internal val ppluPullWorkout: WorkoutPlan = WorkoutPlan(
    id = "pull",
    shortTab = "PULL",
    subTab = "6 Exos • 18 S.",
    tab = "2. PULL (6 Exos)",
    title = "SÉANCE 2 : PULL",
    subtitle = "2 Grand Dorsal • 2 Haut du Dos/Post. • 2 Biceps & Avant-bras",
    compactCode = "P",
    exercises = listOf(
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
                ExerciseVariant(
                    id = "lat_pulldown_machine",
                    name = "Tirage vertical machine (convergente / guidée)",
                    grip = "Poignées ergonomiques pronation ou semi-pronation, cuisses bien calées sous le boudin",
                    bio = "Laisse les épaules monter en haut pour un étirement complet du grand dorsal, puis tire les coudes vers le bas et les hanches le long de la trajectoire convergente.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "pullups",
                    name = "Tractions lestées / poids de corps",
                    grip = "Barre fixe prise pronation large ou neutre (avec sangles si besoin)",
                    bio = "Descends jusqu'à l'extension complète bras tendus pour étirer pleinement le grand dorsal, puis tire la poitrine vers la barre sans à-coup.",
                    shortLabel = "Tractions",
                    rest = "3 min",
                    restSec = 180
                ),
                ExerciseVariant(
                    id = "lat_pulldown_unilateral",
                    name = "Tirage vertical poulie unilatéral",
                    grip = "Poignée D ou sangle en prise neutre (genou calé sous le boudin)",
                    bio = "Laisse le bras s'étirer complètement en haut, puis tire le coude devant toi vers la hanche en alignant le buste avec le grand dorsal.",
                    shortLabel = "Unilatéral"
                )
            ),
            bio = "Laisse les épaules monter en haut pour un étirement complet du grand dorsal, puis tire les coudes vers le bas et les hanches le long de la trajectoire convergente.",
            orderGroup = null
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
                ExerciseVariant(
                    id = "chest_supported_row_machine",
                    name = "Rowing machine appui thoracique",
                    grip = "Poignées verticales basses en prise neutre serrée",
                    bio = "Poitrine collée au boudin, laisse les épaules partir en protraction en avant pour étirer le grand dorsal, puis tire les coudes vers les hanches.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "seated_cable_row_vbar",
                    name = "Rowing poulie basse assis",
                    grip = "Triangle double (poignée V) en prise neutre serrée",
                    bio = "Buste stable sans balancer : laisse les omoplates s'ouvrir en avant sur le retour (2s) puis tire le triangle vers le bas du ventre en rasant les côtes.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "single_arm_db_row",
                    name = "Rowing haltère unilatéral sur banc",
                    grip = "Prise neutre stricte (sangle recommandée pour charger lourd)",
                    bio = "Laisse l'épaule descendre légèrement en bas pour étirer le grand dorsal, puis trace un arc vers la hanche coude proche du buste.",
                    shortLabel = "Haltère"
                )
            ),
            bio = "Poitrine collée au boudin, laisse les épaules partir en protraction en avant pour étirer le grand dorsal, puis tire les coudes vers les hanches.",
            orderGroup = "pull_rows"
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
                ExerciseVariant(
                    id = "tbar_row_supported",
                    name = "Rowing T-Bar appui poitrine",
                    grip = "Poignées larges en pronation ou semi-pronation (coudes à 45-60°)",
                    bio = "Poitrine calée sur l'appui : laisse les omoplates s'écarter complètement en bas (étirement maximal), puis tire coudes ouverts en resserrant fort le haut du dos.",
                    shortLabel = "T-Bar"
                ),
                ExerciseVariant(
                    id = "wide_cable_row",
                    name = "Rowing poulie basse barre large / MAG",
                    grip = "Barre droite large pronation ou barre MAG large",
                    bio = "Tire vers le sternum coudes ouverts à 45-60° en resserrant les omoplates, puis contrôle le retour en protraction complète.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "incline_db_row",
                    name = "Rowing haltères banc incliné 45°",
                    grip = "Prise pronation ou semi-pronation, coudes ouverts à 45-60°",
                    bio = "Poitrine collée au banc à 45°, descends bras tendus en laissant les omoplates s'étirer puis tire coudes ouverts sans cambrer les lombaires.",
                    shortLabel = "Haltères"
                )
            ),
            bio = "Poitrine calée sur l'appui : laisse les omoplates s'écarter complètement en bas (étirement maximal), puis tire coudes ouverts en resserrant fort le haut du dos.",
            orderGroup = "pull_rows"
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
                ExerciseVariant(
                    id = "reverse_pec_deck",
                    name = "Oiseau au Pec Deck inversé",
                    grip = "Poignées horizontales (pronation) ou verticales (neutre), bras quasi tendus",
                    bio = "Pousse les mains vers l'arrière et l'extérieur en gardant les omoplates stables (sans les écraser excessivement) pour isoler le deltoïde postérieur.",
                    shortLabel = "Pec Deck"
                ),
                ExerciseVariant(
                    id = "cross_cable_rear_delt",
                    name = "Oiseau poulie vis-à-vis croisée",
                    grip = "Prise directe sur les boules des câbles ou sangles (poulies hauteur d'épaules)",
                    bio = "Croise les câbles devant toi pour un étirement maximal, puis écarte les bras dans un angle de 30-45° sous l'horizontale avec tension continue.",
                    shortLabel = "Poulie"
                ),
                ExerciseVariant(
                    id = "seated_facepull",
                    name = "Facepull poulie haute assis",
                    grip = "Corde double en prise neutre, pouces tirés vers l'arrière",
                    bio = "Tire la corde vers le front/tempes en écartant les mains et en gardant les coudes hauts pour cibler l'arrière d'épaule et les rotateurs externes.",
                    shortLabel = "Facepull"
                )
            ),
            bio = "Pousse les mains vers l'arrière et l'extérieur en gardant les omoplates stables (sans les écraser excessivement) pour isoler le deltoïde postérieur.",
            orderGroup = "pull_accessories"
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
                ExerciseVariant(
                    id = "preacher_curl_ez",
                    name = "Curl au pupitre (barre EZ)",
                    grip = "Barre EZ sur le pli extérieur en semi-supination",
                    bio = "Bras plaqués sur le pupitre pour une stabilité maximale : descends lentement (2s) jusqu'à l'extension complète contrôlée (sans claquer le coude) pour maximiser l'étirement.",
                    shortLabel = "Barre EZ"
                ),
                ExerciseVariant(
                    id = "preacher_curl_machine",
                    name = "Machine pupitre guidée",
                    grip = "Poignées coudées en semi-supination, coudes alignés à l'axe",
                    bio = "Tension continue sur toute l'amplitude : contrôle 2s la phase excentrique jusqu'en bas avant de remonter de façon fluide.",
                    shortLabel = "Machine"
                ),
                ExerciseVariant(
                    id = "preacher_curl_db",
                    name = "Curl pupitre haltère unilatéral",
                    grip = "Prise supination ou semi-supination, bras calé sur le pupitre",
                    bio = "Travail unilatéral sans triche : étire complètement le biceps en bas sous contrôle (2s) puis contracte fort en haut.",
                    shortLabel = "Haltère"
                )
            ),
            bio = "Bras plaqués sur le pupitre pour une stabilité maximale : descends lentement (2s) jusqu'à l'extension complète contrôlée (sans claquer le coude) pour maximiser l'étirement.",
            orderGroup = "pull_accessories"
        ),
        ExerciseDefinition(
            muscle = "Brachial & Avant-bras (Brachio-radial)",
            sets = "3 x 10-12",
            numSets = 3,
            repMin = 10,
            repMax = 12,
            rir = "RIR 0-1",
            rest = "2 min",
            restSec = 120,
            variants = listOf(
                ExerciseVariant(
                    id = "hammer_curl_cable",
                    name = "Curl marteau corde poulie basse",
                    grip = "Corde double en prise neutre, pouces vers le plafond",
                    bio = "Coudes fixes le long des côtes en prise neutre : tension continue sur le brachio-radial et le brachial antérieur avec contrôle de 2s à la descente.",
                    shortLabel = "Corde"
                ),
                ExerciseVariant(
                    id = "hammer_curl_db",
                    name = "Curl marteau haltères",
                    grip = "Prise neutre stricte (pouce collé au disque supérieur)",
                    bio = "Coudes verrouillés le long du buste sans élan, monte en prise marteau puis retiens 2s à la descente.",
                    shortLabel = "Haltères"
                ),
                ExerciseVariant(
                    id = "reverse_curl_ez",
                    name = "Curl inversé barre EZ",
                    grip = "Barre EZ en pronation (paumes vers le sol)",
                    bio = "Coudes collés aux côtes et poignets gainés alignés aux avant-bras pour cibler directement le brachio-radial et les extenseurs de l'avant-bras.",
                    shortLabel = "Inversé"
                )
            ),
            bio = "Coudes fixes le long des côtes en prise neutre : tension continue sur le brachio-radial et le brachial antérieur avec contrôle de 2s à la descente.",
            orderGroup = null
        )
    )
)
