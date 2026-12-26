package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.WorkoutPlan

internal val ppluLegsWorkout: WorkoutPlan = WorkoutPlan(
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
)
