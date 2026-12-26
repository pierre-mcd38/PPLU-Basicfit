package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.BiomechanicsRule
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.ProgramDefinition
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VolumeMetric
import com.basicfit.pplu.domain.model.WorkoutPlan

/**
 * Catalogue statique complet multi-programmes Basic-Fit (PPL + U et UL + UL).
 * Extensible à N séances par programme sans figer d'indices globaux.
 * 3 séries effectives par exercice (6–12 reps) — Hypertrophie optimale & amplitude complète.
 */
object PpluProgram {

    val workouts: List<WorkoutPlan> = listOf(
        WorkoutPlan(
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
        ),
        WorkoutPlan(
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
        ),
        WorkoutPlan(
            id = "legs",
            shortTab = "LEGS",
            subTab = "7 Exos • 21 S.",
            tab = "3. LEGS (7 Exos)",
            title = "SÉANCE 3 : LEGS (HAUTE INTENSITÉ)",
            subtitle = "6 Quads • 6 Ischios/Fessiers • 3 Adducteurs • 3 Mollets • 3 Abdos",
            compactCode = "L",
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
                        ExerciseVariant(
                            id = "hack_squat",
                            name = "Hack Squat",
                            grip = "Mains poignées d'épaules • Pieds bas largeur épaules",
                            bio = "Amplitude complète (mollets contre ischios) sous contrôle (2s) : maximise la flexion de genou et l'étirement des quadriceps et fessiers sans fatigue lombaire.",
                            shortLabel = "Hack Squat"
                        ),
                        ExerciseVariant(
                            id = "leg_press_45",
                            name = "Presse à cuisses 45°",
                            grip = "Mains poignées du siège • Pieds bas/milieu largeur épaules",
                            bio = "Bas du dos et bassin plaqués au dossier en permanence : descends jusqu'à flexion maximale des genoux sans décoller les lombaires.",
                            shortLabel = "Presse 45°"
                        ),
                        ExerciseVariant(
                            id = "smith_squat_heels_elevated",
                            name = "Squat cadre guidé (talons surélevés)",
                            grip = "Barre sur trapèzes, pieds légèrement avancés sur cales/disques",
                            bio = "Buste droit et genoux poussés loin vers l'avant en amplitude complète pour un recrutement massif des quadriceps en toute stabilité.",
                            shortLabel = "Guidé"
                        )
                    ),
                    bio = "Amplitude complète (mollets contre ischios) sous contrôle (2s) : maximise la flexion de genou et l'étirement des quadriceps et fessiers sans fatigue lombaire.",
                    orderGroup = null
                ),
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
                        ExerciseVariant(
                            id = "rdl_smith",
                            name = "Soulevé de terre Roumain (RDL cadre guidé)",
                            grip = "Barre guidée prise pronation largeur d'épaules (sangles recommandées)",
                            bio = "Genoux très légèrement déverrouillés et dos plat : pousse les hanches loin en arrière en descendant lentement (2-3s) jusqu'à l'étirement maximal des ischios (mi-tibia), puis contracte les fessiers pour remonter.",
                            shortLabel = "RDL Guidé"
                        ),
                        ExerciseVariant(
                            id = "hip_thrust_machine",
                            name = "Hip Thrust machine (ou cadre guidé)",
                            grip = "Ceinture/boudin calé sur le bassin • Tibias verticaux en haut",
                            bio = "Alternative 100 % guidée (sans RDL) : garde le menton rentré et les côtes basses, pousse par les talons jusqu'à extension complète des hanches avec 1s de contraction en haut.",
                            shortLabel = "Hip Thrust"
                        ),
                        ExerciseVariant(
                            id = "good_morning_lever",
                            name = "Good Morning au Squat à levier (ischios/fessiers)",
                            grip = "Coussins calés sur les épaules • Pieds milieu/bas du plateau, genoux à peine fléchis",
                            bio = "Alternative 100 % guidée (sans RDL ni Hip Thrust) : démarre léger, garde le dos plat et gainé avec les genoux quasi tendus et fixes, pousse les fesses loin en arrière jusqu'à l'étirement maximal des ischios (arrête dès que les hanches ne reculent plus), puis pousse les hanches vers l'avant pour remonter.",
                            shortLabel = "Good Morning"
                        )
                    ),
                    bio = "Genoux très légèrement déverrouillés et dos plat : pousse les hanches loin en arrière en descendant lentement (2-3s) jusqu'à l'étirement maximal des ischios (mi-tibia), puis contracte les fessiers pour remonter.",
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
                        ExerciseVariant(
                            id = "seated_leg_curl",
                            name = "Leg Curl assis",
                            grip = "Boudin bien serré sur les cuisses • Chevilles fléchies (dorsiflexion)",
                            bio = "Hanches fléchies (buste légèrement penché en avant) pour étirer les ischios au maximum : flexion explosive et retour contrôlé sur 2s.",
                            shortLabel = "Assis"
                        ),
                        ExerciseVariant(
                            id = "lying_leg_curl",
                            name = "Leg Curl allongé (ou debout unilatéral)",
                            grip = "Poignées verrouillées • Bassin plaqué contre le banc",
                            bio = "Maintiens fermement les hanches collées au banc sans cambrer les lombaires, fléchis complètement les genoux et retiens 2s le retour.",
                            shortLabel = "Allongé"
                        ),
                        ExerciseVariant(
                            id = "seated_leg_curl_unilateral",
                            name = "Leg Curl assis unilatéral",
                            grip = "Boudin verrouillé • Une jambe à la fois, cheville fléchie",
                            bio = "Corrige les déséquilibres droite/gauche avec un étirement maximal à la hanche et un contrôle strict sur chaque répétition.",
                            shortLabel = "Unilatéral"
                        )
                    ),
                    bio = "Hanches fléchies (buste légèrement penché en avant) pour étirer les ischios au maximum : flexion explosive et retour contrôlé sur 2s.",
                    orderGroup = "legs_isolations"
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
                        ExerciseVariant(
                            id = "leg_extension",
                            name = "Leg Extension assis",
                            grip = "Mains verrouillées poignées siège • Dossier reculé d'un cran",
                            bio = "Reculer le dossier ouvre l'angle de la hanche et cible spécifiquement le droit fémoral (seul chef du quadriceps peu recruté par le Hack Squat).",
                            shortLabel = "Assis"
                        ),
                        ExerciseVariant(
                            id = "leg_extension_unilateral",
                            name = "Leg Extension unilatéral",
                            grip = "Mains poignées du siège • Genou aligné à l'axe rouge",
                            bio = "Aligne parfaitement le genou sur l'axe de rotation, verrouille les hanches via les poignées et contrôle 2s chaque descente.",
                            shortLabel = "Unilatéral"
                        ),
                        ExerciseVariant(
                            id = "bulgarian_split_squat",
                            name = "Fentes bulgares cadre guidé (ou haltères)",
                            grip = "Pied arrière sur banc, buste droit ou légèrement incliné",
                            bio = "Descends le genou arrière vers le sol en amplitude complète pour un étirement puissant des quadriceps et fessiers.",
                            shortLabel = "Bulgares",
                            rest = "3 min",
                            restSec = 180
                        )
                    ),
                    bio = "Reculer le dossier ouvre l'angle de la hanche et cible spécifiquement le droit fémoral (seul chef du quadriceps peu recruté par le Hack Squat).",
                    orderGroup = "legs_isolations"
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
                        ExerciseVariant(
                            id = "hip_adduction_machine",
                            name = "Machine Adducteurs assise",
                            grip = "Mains poignées du siège • Ouverture réglée à amplitude maximale confortable",
                            bio = "Laisse les boudins s'ouvrir lentement (2s) jusqu'à un étirement profond de l'intérieur des cuisses, marque une micro-pause puis resserre avec contrôle.",
                            shortLabel = "Machine"
                        ),
                        ExerciseVariant(
                            id = "hip_adduction_cable",
                            name = "Adduction hanche poulie basse (sangle)",
                            grip = "Sangle de cheville sur poulie basse, main en appui sur la colonne",
                            bio = "Ramène la jambe tendue devant la jambe d'appui sans tourner le bassin, avec un retour lent en étirement complet.",
                            shortLabel = "Poulie"
                        ),
                        ExerciseVariant(
                            id = "leg_press_45_sumo",
                            name = "Presse à cuisses 45° pieds larges (sumo)",
                            grip = "Pieds placés très larges et pointes ouvertes à 45° sur le plateau",
                            bio = "Descends profondément en ouvrant les genoux dans l'axe des pointes de pieds pour recruter fortement le grand adducteur et les fessiers.",
                            shortLabel = "Presse",
                            rest = "2m30",
                            restSec = 150
                        )
                    ),
                    bio = "Laisse les boudins s'ouvrir lentement (2s) jusqu'à un étirement profond de l'intérieur des cuisses, marque une micro-pause puis resserre avec contrôle.",
                    orderGroup = "legs_isolations"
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
                        ExerciseVariant(
                            id = "calf_raise_leg_press",
                            name = "Mollets à la presse 45°",
                            grip = "Mains poignées de sécurité • Avant-pieds bord inférieur du plateau",
                            bio = "Genoux tendus (sans hyperextension) : marque 2 secondes complètes d'arrêt en bas en étirement profond pour dissiper le rebond du tendon d'Achille.",
                            shortLabel = "Presse 45°"
                        ),
                        ExerciseVariant(
                            id = "calf_raise_standing_machine",
                            name = "Mollets debout machine",
                            grip = "Mains poignées d'épaules • Avant-pieds sur cale",
                            bio = "Genoux tendus et gainés : descends talons au plus bas avec 2s de pause en étirement avant une poussée explosive sur le gros orteil.",
                            shortLabel = "Machine"
                        ),
                        ExerciseVariant(
                            id = "calf_raise_smith",
                            name = "Mollets debout cadre guidé (sur cale)",
                            grip = "Barre sur trapèzes • Avant-pieds sur step ou cale stable",
                            bio = "Genoux tendus, amplitude maximale en étirement complet avec pause de 2s en bas à chaque répétition.",
                            shortLabel = "Guidé"
                        )
                    ),
                    bio = "Genoux tendus (sans hyperextension) : marque 2 secondes complètes d'arrêt en bas en étirement profond pour dissiper le rebond du tendon d'Achille.",
                    orderGroup = "legs_finishers"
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
                        ExerciseVariant(
                            id = "cable_crunch",
                            name = "Crunch poulie haute à genoux",
                            grip = "Corde double maintenue contre les tempes/nuque",
                            bio = "Enroule la colonne lombaire (sternum vers pubis) hanches fixes sans tirer avec les bras, puis remonte en contrôlant l'étirement.",
                            shortLabel = "Poulie"
                        ),
                        ExerciseVariant(
                            id = "hanging_leg_raise",
                            name = "Relevé de jambes suspendu barre fixe",
                            grip = "Prise pronation barre fixe (ou sangles de coudes / chaise romaine)",
                            bio = "Enroule activement le bassin vers le sternum en haut du mouvement (flexion spinale pure, pas seulement lever les jambes) et retiens 2s la descente.",
                            shortLabel = "Barre fixe"
                        ),
                        ExerciseVariant(
                            id = "crunch_machine",
                            name = "Crunch machine assis",
                            grip = "Poignées hautes en prise neutre, coudes calés sur les boudins",
                            bio = "Expire fort en enroulant le buste vers le pubis sous charge progressive et contrôle le retour sur 2s.",
                            shortLabel = "Machine"
                        )
                    ),
                    bio = "Enroule la colonne lombaire (sternum vers pubis) hanches fixes sans tirer avec les bras, puis remonte en contrôlant l'étirement.",
                    orderGroup = "legs_finishers"
                )
            )
        ),
        WorkoutPlan(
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
    )

    private val CANONICAL_VARIANTS: Map<String, ExerciseVariant> by lazy {
        buildMap {
            workouts.forEach { workout ->
                workout.exercises.forEach { ex ->
                    ex.variants.forEach { variant ->
                        if (variant.id.isNotBlank() && !containsKey(variant.id)) {
                            put(variant.id, variant.copy(rest = null, restSec = null))
                        }
                    }
                }
            }
        }
    }

    private fun reuseVariant(
        id: String,
        overrideName: String? = null,
        overrideRest: String? = null,
        overrideRestSec: Int? = null
    ): ExerciseVariant {
        val base = requireNotNull(CANONICAL_VARIANTS[id]) { "Identifiant canonique inconnu : $id" }
        return base.copy(
            name = overrideName ?: base.name,
            rest = overrideRest,
            restSec = overrideRestSec
        )
    }

    private val ululWorkouts: List<WorkoutPlan> by lazy {
        listOf(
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
            ),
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
            ),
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
            ),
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
        )
    }

    val allWorkouts: List<WorkoutPlan> by lazy { workouts + ululWorkouts }

    val volumeData: List<VolumeMetric> = listOf(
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

    private val PROGRAM_DEFINITIONS: Map<TrainingProgram, ProgramDefinition> = mapOf(
        TrainingProgram.PPL_U to ProgramDefinition(
            program = TrainingProgram.PPL_U,
            workoutIndices = listOf(0, 1, 2, 3),
            volumeData = volumeData
        ),
        TrainingProgram.UL_UL to ProgramDefinition(
            program = TrainingProgram.UL_UL,
            workoutIndices = listOf(4, 5, 6, 7),
            volumeData = ululVolumeData
        )
    )

    fun definitionFor(program: TrainingProgram): ProgramDefinition =
        PROGRAM_DEFINITIONS.getValue(program)

    fun workoutIndicesFor(program: TrainingProgram): List<Int> =
        definitionFor(program).workoutIndices

    fun workoutsFor(program: TrainingProgram): List<WorkoutPlan> =
        workoutIndicesFor(program).map { allWorkouts[it] }

    fun workoutAt(workoutIdx: Int): WorkoutPlan? =
        allWorkouts.getOrNull(workoutIdx)

    fun programForWorkoutIdx(workoutIdx: Int): TrainingProgram =
        PROGRAM_DEFINITIONS.values.firstOrNull { workoutIdx in it.workoutIndices }?.program
            ?: TrainingProgram.PPL_U

    fun volumeDataFor(program: TrainingProgram): List<VolumeMetric> =
        definitionFor(program).volumeData

    fun nextWorkoutIdxInProgram(program: TrainingProgram, currentWorkoutIdx: Int): Int {
        val indices = workoutIndicesFor(program)
        val pos = indices.indexOf(currentWorkoutIdx)
        return if (pos >= 0) indices[(pos + 1) % indices.size] else indices.first()
    }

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

    fun defaultOrder(workoutIdx: Int): List<Int> {
        val count = allWorkouts.getOrNull(workoutIdx)?.exercises?.size ?: return emptyList()
        if (workoutIdx == 2 && count == 7) {
            return listOf(0, 1, 3, 2, 4, 5, 6)
        }
        return (0 until count).toList()
    }

    fun isOrderLocked(workoutIdx: Int, origIdx: Int): Boolean =
        exerciseAt(workoutIdx, origIdx)?.orderGroup == null

    fun canSwapPositions(workoutIdx: Int, order: List<Int>, posIdx: Int, delta: Int): Boolean {
        val exercises = allWorkouts.getOrNull(workoutIdx)?.exercises ?: return false
        val target = posIdx + delta
        if (posIdx !in order.indices || target !in order.indices) return false
        val exA = exercises.getOrNull(order[posIdx]) ?: return false
        val exB = exercises.getOrNull(order[target]) ?: return false
        return exA.orderGroup != null && exA.orderGroup == exB.orderGroup
    }

    fun isValidWorkoutOrder(workoutIdx: Int, order: List<Int>?): Boolean {
        val exercises = allWorkouts.getOrNull(workoutIdx)?.exercises ?: return false
        if (order == null || order.size != exercises.size) return false
        val seen = HashSet<Int>(exercises.size)
        for (value in order) {
            if (value !in exercises.indices || !seen.add(value)) {
                return false
            }
        }
        if (seen.size != exercises.size) return false
        for (pos in exercises.indices) {
            val defEx = exercises[pos]
            val curEx = exercises[order[pos]]
            if (defEx.orderGroup == null) {
                if (order[pos] != pos) return false
            } else if (curEx.orderGroup != defEx.orderGroup) {
                return false
            }
        }
        return true
    }

    fun exerciseAt(workoutIdx: Int, origIdx: Int): ExerciseDefinition? =
        allWorkouts.getOrNull(workoutIdx)?.exercises?.getOrNull(origIdx)

    fun variantAt(workoutIdx: Int, origIdx: Int, variantIdx: Int): ExerciseVariant? =
        exerciseAt(workoutIdx, origIdx)?.variants?.getOrNull(variantIdx)

    private val VOLUME_GROUP_MAP: Map<Pair<Int, Int>, Int> = mapOf(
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

    /**
     * Associe chaque exercice (tous programmes confondus) à son index de volume musculaire (0..6).
     */
    fun volumeGroupIndexFor(workoutIdx: Int, origIdx: Int): Int? =
        VOLUME_GROUP_MAP[workoutIdx to origIdx]

    private val SLOTS_BY_EXERCISE_ID: Map<String, List<RecordKey>> by lazy {
        val map = linkedMapOf<String, MutableList<RecordKey>>()
        allWorkouts.forEachIndexed { wIdx, workout ->
            workout.exercises.forEachIndexed { origIdx, ex ->
                ex.variants.forEachIndexed { vIdx, variant ->
                    if (variant.id.isNotBlank()) {
                        map.getOrPut(variant.id) { mutableListOf() }.add(RecordKey(wIdx, origIdx, vIdx))
                    }
                }
            }
        }
        map
    }

    private val NUM_SETS_BY_EXERCISE_ID: Map<String, Int> by lazy {
        SLOTS_BY_EXERCISE_ID.mapValues { (_, slots) ->
            val first = slots.firstOrNull()
            first?.let { exerciseAt(it.workoutIdx, it.exerciseOrigIdx)?.numSets } ?: 3
        }
    }

    fun canonicalExerciseId(workoutIdx: Int, origIdx: Int, variantIdx: Int): String? =
        variantAt(workoutIdx, origIdx, variantIdx)?.id?.takeIf { it.isNotBlank() }

    fun canonicalExerciseId(key: RecordKey): String? =
        canonicalExerciseId(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)

    fun canonicalExerciseIdOrFallback(key: RecordKey): String =
        canonicalExerciseId(key) ?: "legacy_${key.toStorageKey()}"

    fun slotsForExerciseId(exerciseId: String, program: TrainingProgram? = null): List<RecordKey> {
        val all = SLOTS_BY_EXERCISE_ID[exerciseId].orEmpty()
        if (program == null) return all
        val indices = workoutIndicesFor(program).toSet()
        return all.filter { it.workoutIdx in indices }
    }

    fun allCanonicalExerciseIds(): Set<String> =
        SLOTS_BY_EXERCISE_ID.keys

    fun defaultNumSetsForExerciseId(exerciseId: String): Int =
        NUM_SETS_BY_EXERCISE_ID[exerciseId] ?: 3
}
