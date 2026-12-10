package com.basicfit.pplu.domain.program

import com.basicfit.pplu.domain.model.BiomechanicsRule
import com.basicfit.pplu.domain.model.ExerciseDefinition
import com.basicfit.pplu.domain.model.ExerciseVariant
import com.basicfit.pplu.domain.model.VolumeMetric
import com.basicfit.pplu.domain.model.WorkoutPlan

/**
 * Catalogue statique complet du programme PPLU 4 jours Basic-Fit.
 * 3 séries effectives par exercice (6–12 reps) avec protection stricte du tendon du long biceps.
 */
object PpluProgram {

    val workouts: List<WorkoutPlan> = listOf(
        WorkoutPlan(
            id = "push",
            shortTab = "PUSH",
            subTab = "6 Exos • 18 S.",
            tab = "1. PUSH (6 Exos)",
            title = "SÉANCE 1 : PUSH",
            subtitle = "2 Pectoraux • 2 Épaules • 2 Triceps (3 séries effectives • Gouttière bicipitale protégée)",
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
                            name = "Chest Press assise",
                            grip = "Poignées verticales en prise neutre (ou pronation siège haut)",
                            bio = "Coudes fléchis à 45° dans le plan scapulaire. Contrôle la descente (2s) et règle le siège pour stopper bras parallèles au buste (zéro hyperextension)."
                        ),
                        ExerciseVariant(
                            name = "Développé couché haltères",
                            grip = "Prise semi-pronation à 30-45° (haltères en biais)",
                            bio = "Garde les coudes à 45° du buste dans le plan scapulaire. Contrôle la descente (2s) jusqu'à amener les bras parallèles au sol sans descendre sous le buste."
                        ),
                        ExerciseVariant(
                            name = "Cadre guidé plat",
                            grip = "Prise pronation 1,5x largeur d'épaules, pouces fermés",
                            bio = "Prise modérée et coudes rentrés à 45° dans le plan scapulaire. Règle impérativement les butées de sécurité pour stopper la barre 2-4 cm au-dessus du torse avant toute hyperextension."
                        )
                    ),
                    bio = "Coudes fléchis à 45° dans le plan scapulaire. Contrôle la descente (2s) et stoppe bras parallèles au buste (zéro hyperextension)."
                ),
                ExerciseDefinition(
                    muscle = "Deltoïdes Antérieurs & Moyens",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1-2",
                    rest = "2.5 min",
                    restSec = 150,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Shoulder Press machine",
                            grip = "Poignées parallèles intérieures en prise neutre",
                            bio = "Utilise les poignées intérieures en prise neutre (plan scapulaire à 30°). Règle le siège pour ne pas descendre sous le niveau du menton."
                        ),
                        ExerciseVariant(
                            name = "Développé épaules haltères (75-80°)",
                            grip = "Prise neutre ou semi-pronation à 45°",
                            bio = "Dossier à 75-80°, coudes rentrés de 30° vers l'avant dans le plan scapulaire. Stoppe la descente au niveau du menton/oreilles."
                        ),
                        ExerciseVariant(
                            name = "Développé épaules poulie basse (prise neutre)",
                            grip = "Poignées D en prise neutre (ou unilatéral), coudes à 30° devant soi",
                            bio = "Pousse dans le plan scapulaire avec une liberté totale du poignet et de l'épaule, sans verrouillage articulaire ni descente sous le menton."
                        )
                    ),
                    bio = "Pousse dans le plan scapulaire (coudes rentrés de 30° vers l'avant) sans descendre sous le niveau du menton."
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
                            name = "Écarté poulie basse (de bas en haut)",
                            grip = "Poignées D en prise neutre stricte (paumes face à face, coudes fléchis 20°)",
                            bio = "Placé après les 2 développés : garde les coudes légèrement fléchis devant le plan du buste en prise neutre stricte (jamais de supination ni d'étirement derrière les épaules)."
                        ),
                        ExerciseVariant(
                            name = "Développé incliné haltères (30°)",
                            grip = "Prise semi-pronation à 30° (ou prise neutre)",
                            bio = "Banc incliné à 30° max pour cibler le faisceau claviculaire. Garde les coudes à 45° sans descendre sous la ligne du buste (permutable via ↑ en début de séance)."
                        ),
                        ExerciseVariant(
                            name = "Cadre guidé incliné (30°)",
                            grip = "Prise pronation moyenne, poignets strictement alignés",
                            bio = "Prise modérée et coudes rentrés à 45° dans le plan scapulaire. Règle les butées du cadre guidé pour stopper 2-4 cm au-dessus du haut des pecs avant toute hyperextension."
                        )
                    ),
                    bio = "Placé en 3e position après les 2 développés polyarticulaires pour isoler le faisceau claviculaire sans hyperextension d'épaule (permutable via ↑ si variante haltères V1)."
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
                            name = "Élévations latérales poulie basse",
                            grip = "Poignée D ou sangle de poignet neutre (câble devant soi)",
                            bio = "Passe toujours le câble devant le bassin (jamais derrière le dos). Monte dans le plan scapulaire (30° avant) jusqu'à l'horizontale."
                        ),
                        ExerciseVariant(
                            name = "Machine élévations latérales",
                            grip = "Mains ouvertes relâchées, poussée par les coudes",
                            bio = "Pousse uniquement avec les coudes contre les boudins (mains relâchées) jusqu'à l'horizontale sans hausser les trapèzes."
                        ),
                        ExerciseVariant(
                            name = "Élévations latérales haltères assis",
                            grip = "Prise neutre, paumes tournées vers les cuisses",
                            bio = "Buste fixe sans élan, monte les haltères dans le plan scapulaire (30° devant soi) jusqu'à l'horizontale en gardant les épaules basses."
                        )
                    ),
                    bio = "Passe toujours le câble devant le bassin (jamais derrière le dos). Monte dans le plan scapulaire (30° avant) jusqu'à l'horizontale."
                ),
                ExerciseDefinition(
                    muscle = "Triceps (Chefs Latéral & Médial)",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Extensions triceps poulie haute (Barre V)",
                            grip = "Barre en V coudée en prise semi-pronation à 45°",
                            bio = "La prise semi-pronation (barre en V) évite l'enroulement d'épaule de la barre droite. Épaules basses verrouillées, zéro dips."
                        ),
                        ExerciseVariant(
                            name = "Extension poulie haute unilatérale",
                            grip = "Poignée D ou boule du câble en prise neutre",
                            bio = "Garde le coude fixé le long des côtes et verrouille l'épaule basse en prise neutre stricte sur toute l'extension."
                        ),
                        ExerciseVariant(
                            name = "Extensions poulie haute corde",
                            grip = "Corde double en prise neutre (paumes face à face)",
                            bio = "Épaules basses et coudes collés aux côtes : étends complètement les avant-bras sans avancer les épaules."
                        )
                    ),
                    bio = "La prise semi-pronation (barre en V) ou neutre évite l'enroulement d'épaule de la barre droite. Épaules basses verrouillées, zéro dips."
                ),
                ExerciseDefinition(
                    muscle = "Triceps (Chef Long)",
                    sets = "3 x 10-12",
                    numSets = 3,
                    repMin = 10,
                    repMax = 12,
                    rir = "RIR 0-1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Extensions poulie haute corde (buste 30°)",
                            grip = "Corde double en prise neutre • Reculé d'un pas, bras à 30°",
                            bio = "Buste légèrement incliné et bras fixes à 30° devant soi : recrute le chef long en prise neutre avec tension continue à la poulie."
                        ),
                        ExerciseVariant(
                            name = "Extensions triceps Overhead poulie (corde)",
                            grip = "Corde double en prise neutre • Dos à la poulie, coudes fixes",
                            bio = "Dos à la poulie (réglée hauteur bassin/milieu), coudes fixes pointés vers le haut : étirement maximal du chef long du triceps. À conserver tant que l'épaule reste 100 % indolore."
                        ),
                        ExerciseVariant(
                            name = "Extensions triceps Overhead poulie unilatéral",
                            grip = "Poignée D, sangle ou boule du câble en prise neutre • Coude fixe",
                            bio = "Un bras à la fois, coude fixe verrouillé dans le plan scapulaire et aligné au câble : étirement complet du chef long sans torsion du poignet."
                        )
                    ),
                    bio = "Étirement maximal du chef long en Overhead à la poulie (corde ou unilatéral coude fixe, indolore) ou bras à 30° devant soi en prise neutre."
                )
            )
        ),
        WorkoutPlan(
            id = "pull",
            shortTab = "PULL",
            subTab = "6 Exos • 18 S.",
            tab = "2. PULL (6 Exos)",
            title = "SÉANCE 2 : PULL",
            subtitle = "2 Grand Dorsal • 2 Haut du Dos/Post. • 2 Biceps & Brachio-radial",
            exercises = listOf(
                ExerciseDefinition(
                    muscle = "Grand Dorsal (Largeur)",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1-2",
                    rest = "2.5 min",
                    restSec = 150,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Tirage vertical prise neutre",
                            grip = "Barre MAG neutre largeur d'épaules (avec sangles)",
                            bio = "Prise neutre largeur d'épaules : conserve une légère flexion des coudes en haut (5-10°) pour protéger le labrum et le long biceps."
                        ),
                        ExerciseVariant(
                            name = "Tirage vertical poulie unilatéral",
                            grip = "Poignée D en prise neutre (paume face au buste)",
                            bio = "Tire le coude devant toi vers la hanche en prise neutre et garde 5-10° de flexion en haut du mouvement (zéro traction passive sur l'épaule)."
                        ),
                        ExerciseVariant(
                            name = "Pullover poulie haute corde (bras tendus)",
                            grip = "Corde double en prise neutre, coudes légèrement fléchis (15°)",
                            bio = "Isole le grand dorsal dans le plan sagittal en prise neutre : stoppe la remontée à hauteur du front pour zéro compression sous-acromiale."
                        )
                    ),
                    bio = "Conserve une légère flexion des coudes en haut (5-10°) pour éviter toute traction passive sur le labrum supérieur et le long biceps."
                ),
                ExerciseDefinition(
                    muscle = "Grand Dorsal (Épaisseur basse)",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1-2",
                    rest = "2.5 min",
                    restSec = 150,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Rowing machine appui thoracique",
                            grip = "Poignées verticales basses en prise neutre",
                            bio = "Poitrine calée sur le boudin, tire les coudes vers les hanches en prise neutre et retiens le retour (2s) sans protraction excessive."
                        ),
                        ExerciseVariant(
                            name = "Rowing poulie basse assis",
                            grip = "Triangle double (poignée V) en prise neutre serrée",
                            bio = "Buste droit sans balancer le bas du dos : tire le triangle vers le nombril en rasant les côtes et contrôle le retour (2s)."
                        ),
                        ExerciseVariant(
                            name = "Rowing haltère unilatéral sur banc",
                            grip = "Prise neutre stricte (haltère parallèle au banc)",
                            bio = "Trace un arc vers la hanche en prise neutre stricte (coude proche du buste) sans laisser l'épaule s'affaisser tout en bas."
                        )
                    ),
                    bio = "Tire les coudes vers les hanches en rasant le buste. Retiens le retour (2s) sans laisser l'épaule partir en protraction complète."
                ),
                ExerciseDefinition(
                    muscle = "Trapèzes Moyens & Rhomboïdes",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Rowing T-Bar appui poitrine",
                            grip = "Poignées inclinées en semi-pronation ou prise neutre large",
                            bio = "Appui poitrine stable, tire avec les coudes ouverts à 45-60° en prise semi-pronation/neutre (évite la barre droite pronation qui pince l'épaule)."
                        ),
                        ExerciseVariant(
                            name = "Rowing poulie basse barre MAG large",
                            grip = "Poignées ergonomiques MAG en semi-pronation",
                            bio = "Tire vers le bas du sternum avec les coudes ouverts à 45-60° en prise ergonomique MAG, sans hausser les épaules."
                        ),
                        ExerciseVariant(
                            name = "Rowing haltères banc incliné 45°",
                            grip = "Prise neutre ou semi-pronation à 45°, coudes ouverts à 45-60°",
                            bio = "Poitrine collée au banc à 45°, tire les haltères coudes ouverts à 45-60° en resserrant les omoplates sans cambrer les lombaires."
                        )
                    ),
                    bio = "Tire avec les coudes ouverts à 45-60° en gardant les poignets en semi-pronation/neutre (évite la barre droite pronation qui pince le sous-acromial)."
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
                            name = "Oiseau au Pec Deck inversé",
                            grip = "Poignées verticales en prise neutre (paumes face à face)",
                            bio = "La prise neutre verticale sur le Pec Deck place l'épaule en rotation externe légère et supprime tout pincement du tendon du long biceps."
                        ),
                        ExerciseVariant(
                            name = "Facepull poulie haute assis",
                            grip = "Corde double en prise neutre, pouces vers l'arrière",
                            bio = "Tire la corde vers le front/tempes en écartant les mains et en gardant les coudes à hauteur d'épaules (rotation externe contrôlée)."
                        ),
                        ExerciseVariant(
                            name = "Oiseau poulie vis-à-vis croisée",
                            grip = "Prise directe sur les boules des câbles en prise neutre",
                            bio = "Poulies hauteur d'épaules, écarte les bras à 30° sous l'horizontale sans casser les poignets ni tirer avec les trapèzes supérieurs."
                        )
                    ),
                    bio = "La prise neutre verticale sur le Pec Deck place l'épaule en rotation externe légère et supprime tout pincement du tendon du long biceps."
                ),
                ExerciseDefinition(
                    muscle = "Biceps (Chef Court & Brachial)",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Curl au pupitre (barre EZ)",
                            grip = "Barre EZ sur le pli extérieur en semi-supination",
                            bio = "L'épaule fléchie vers l'avant sur le pupitre détend le long biceps proximal. Stoppe la descente à 15° de l'extension complète."
                        ),
                        ExerciseVariant(
                            name = "Machine pupitre guidée",
                            grip = "Poignées coudées en semi-supination, paumes relâchées",
                            bio = "Aligne les coudes avec l'axe de rotation de la machine et stoppe la descente à 15° de l'extension complète pour protéger le tendon."
                        ),
                        ExerciseVariant(
                            name = "Curl pupitre haltère unilatéral",
                            grip = "Prise semi-supination à 45° ou prise marteau neutre",
                            bio = "Bras calé devant soi sur le pupitre, contrôle la phase excentrique (2s) et stoppe à 15° avant le verrouillage complet du coude."
                        )
                    ),
                    bio = "L'épaule fléchie vers l'avant sur le pupitre détend le tendon du long biceps proximal. Stoppe la descente à 15° de l'extension complète."
                ),
                ExerciseDefinition(
                    muscle = "Dessus Avant-bras (Brachio-radial)",
                    sets = "3 x 10-12",
                    numSets = 3,
                    repMin = 10,
                    repMax = 12,
                    rir = "RIR 0-1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Curl marteau corde poulie basse",
                            grip = "Corde double en prise neutre, pouces vers le plafond",
                            bio = "Coudes verrouillés le long des côtes en prise neutre. Tension continue sur le brachio-radial et le brachial avec zéro contrainte sur le long biceps."
                        ),
                        ExerciseVariant(
                            name = "Curl marteau haltères",
                            grip = "Prise neutre stricte (pouce collé au disque supérieur)",
                            bio = "Coudes fixes le long du buste sans balancement, monte en prise marteau stricte puis retiens 2s à la descente."
                        ),
                        ExerciseVariant(
                            name = "Curl inversé barre EZ",
                            grip = "Barre EZ pli extérieur en semi-pronation (paumes vers le sol)",
                            bio = "Coudes collés aux côtes et poignets gainés alignés aux avant-bras pour cibler directement le brachio-radial sans tension bicipitale."
                        )
                    ),
                    bio = "Coudes verrouillés le long des côtes. Cible le brachio-radial et le brachial antérieur avec zéro contrainte dans la gouttière bicipitale."
                )
            )
        ),
        WorkoutPlan(
            id = "legs",
            shortTab = "LEGS",
            subTab = "5 Exos • 15 S.",
            tab = "3. LEGS (5 Exos)",
            title = "SÉANCE 3 : LEGS (HAUTE INTENSITÉ)",
            subtitle = "6 Séries Quads • 3 Séries Ischios Assis • 3 Mollets • 3 Abdos (Zéro Junk Volume)",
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
                            name = "Hack Squat",
                            grip = "Mains poignées d'épaules neutres • Pieds bas largeur épaules",
                            bio = "3 séries lourdes en amplitude complète (mollets contre ischios) : étire fessiers et quadriceps sans fatigue lombaire parasite."
                        ),
                        ExerciseVariant(
                            name = "Presse à cuisses 45°",
                            grip = "Mains poignées du siège • Pieds bas/milieu largeur épaules",
                            bio = "Bas du dos et bassin plaqués au dossier en permanence : descends jusqu'à flexion maximale de genou sans décoller les lombaires."
                        ),
                        ExerciseVariant(
                            name = "Presse à cuisses horizontale (machine)",
                            grip = "Mains poignées du siège • Pieds bas/milieu largeur d'épaules",
                            bio = "Pieds placés bas sur le plateau pour maximiser la flexion de genou et le recrutement des quadriceps, sans aucune charge sur les épaules."
                        )
                    ),
                    bio = "3 séries lourdes à intensité maximale en amplitude complète : étire les fessiers en bas et sature les 3 vastes sans fatigue nerveuse parasite."
                ),
                ExerciseDefinition(
                    muscle = "Ischio-jambiers (Étirement)",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 0-1",
                    rest = "2.5 min",
                    restSec = 150,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Leg Curl assis",
                            grip = "Mains poignées du boudin • Chevilles fléchies (dorsiflexion)",
                            bio = "Penche le buste de 15° en avant sur le Leg Curl assis pour placer les ischios en étirement maximal à la hanche (supérieur au leg curl allongé)."
                        ),
                        ExerciseVariant(
                            name = "Leg Curl debout unilatéral",
                            grip = "Avant-bras sur coussins poignées neutres • Pied fléchi",
                            bio = "Garde la hanche plaquée contre l'appui sans cambrer les lombaires, fléchis le genou de façon explosive et contrôle le retour 2s."
                        ),
                        ExerciseVariant(
                            name = "Presse à cuisses 45° pieds hauts (ischios/fessiers)",
                            grip = "Mains poignées du siège • Pieds tout en haut du plateau, largeur épaules",
                            bio = "Pieds placés tout en haut du plateau et poussée par les talons : maximise l'extension de hanche pour recruter fessiers et haut des ischios sans banc à lombaires."
                        )
                    ),
                    bio = "Penche le buste de 15° en avant sur le Leg Curl assis pour placer les ischios en étirement maximal à la hanche (supérieur au leg curl allongé)."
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
                            name = "Leg Extension assis",
                            grip = "Mains verrouillées poignées siège • Dossier reculé d'un cran",
                            bio = "Reculer le dossier ouvre l'angle de la hanche et cible spécifiquement le droit fémoral (seul chef du quadriceps non recruté par le Hack Squat)."
                        ),
                        ExerciseVariant(
                            name = "Leg Extension unilatéral",
                            grip = "Mains poignées du siège • Genou aligné à l'axe rouge",
                            bio = "Aligne parfaitement le genou sur l'axe de rotation, verrouille les hanches via les poignées et contrôle 2s chaque descente."
                        ),
                        ExerciseVariant(
                            name = "Leg Extension pause 2s en haut",
                            grip = "Mains poignées du siège • Pause isométrique 2s jambes tendues",
                            bio = "Marque une pause isométrique nette de 2s en extension complète pour maximiser la contraction du droit fémoral sans élan."
                        )
                    ),
                    bio = "Reculer le dossier ouvre l'angle de la hanche et cible spécifiquement le droit fémoral (seul chef du quadriceps non recruté par le Hack Squat)."
                ),
                ExerciseDefinition(
                    muscle = "Mollets (Gastrocnémiens & Soléaire)",
                    sets = "3 x 8-12",
                    numSets = 3,
                    repMin = 8,
                    repMax = 12,
                    rir = "RIR 0-1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Mollets à la presse 45°",
                            grip = "Mains poignées de sécurité • Avant-pieds bord inférieur",
                            bio = "Genoux tendus (sans hyperextension) : marque 2 secondes complètes d'arrêt en bas en étirement pour dissiper le réflexe élastique du tendon d'Achille."
                        ),
                        ExerciseVariant(
                            name = "Mollets debout machine",
                            grip = "Mains poignées d'épaules • Avant-pieds sur cale",
                            bio = "Genoux tendus et gainés : descends à amplitude maximale avec 2s de pause en bas avant une poussée explosive sur le gros orteil."
                        ),
                        ExerciseVariant(
                            name = "Mollets assis machine",
                            grip = "Mains poignées du boudin • Avant-pieds sur cale",
                            bio = "Genoux fléchis à 90° (cible le soléaire) : marque 2 secondes d'étirement complet talon bas à chaque rep pour éliminer le rebond."
                        )
                    ),
                    bio = "Genoux tendus (sans hyperextension) : marque 2 secondes complètes d'arrêt en bas en étirement pour dissiper le réflexe élastique du tendon d'Achille."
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
                            name = "Crunch poulie haute à genoux",
                            grip = "Corde double en prise neutre maintenue contre les tempes",
                            bio = "Enroule la colonne lombaire (sternum vers pubis) hanches fixes sans tirer avec les bras. Ne jamais se suspendre bras tendus à une barre fixe."
                        ),
                        ExerciseVariant(
                            name = "Crunch machine assis",
                            grip = "Poignées hautes en prise neutre, coudes sur boudins",
                            bio = "Expire fort en enroulant le buste vers le pubis (flexion spinale pure, pas de flexion de hanche) et retiens le retour 2s."
                        ),
                        ExerciseVariant(
                            name = "Relevé de genoux chaise romaine",
                            grip = "Avant-bras posés sur coussins + poignées neutres",
                            bio = "Avant-bras calés sur les coussins (zéro suspension bras tendus) : enroule le bassin vers le nombril en haut du mouvement."
                        )
                    ),
                    bio = "Enroule la colonne lombaire (sternum vers pubis) sous charge progressive. Ne jamais se suspendre bras tendus à une barre fixe."
                )
            )
        ),
        WorkoutPlan(
            id = "upper",
            shortTab = "UPPER",
            subTab = "7 Exos • 21 S.",
            tab = "4. UPPER (7 Exos)",
            title = "SÉANCE 4 : UPPER",
            subtitle = "Alternance Pecs / Dos • Épaules • Biceps • Triceps (3 séries par exercice)",
            exercises = listOf(
                ExerciseDefinition(
                    muscle = "Pectoraux (Claviculaire)",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1-2",
                    rest = "2.5 min",
                    restSec = 150,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Développé incliné haltères (30°)",
                            grip = "Prise semi-pronation à 30-45° ou prise neutre",
                            bio = "Les haltères en semi-pronation (30-45°) respectent le plan scapulaire sans verrouiller l'épaule. Contrôle la descente (2s) bras parallèles au buste."
                        ),
                        ExerciseVariant(
                            name = "Chest Press prise neutre (siège bas)",
                            grip = "Poignées verticales en prise neutre, trajectoire haute",
                            bio = "Siège abaissé pour orienter la poussée vers le haut des pectoraux en prise neutre stricte, épaules basses et plaquées au dossier."
                        ),
                        ExerciseVariant(
                            name = "Développé incliné guidé (30°)",
                            grip = "Prise pronation modérée, coudes rentrés à 45°, butées à 4 cm du torse",
                            bio = "Coudes rentrés à 45° dans le plan scapulaire et butées de sécurité réglées pour stopper 3-4 cm au-dessus du torse avant toute hyperextension."
                        )
                    ),
                    bio = "Les haltères en semi-pronation (30-45°) ou la Chest Press neutre respectent le plan scapulaire sans verrouiller l'épaule en rotation interne."
                ),
                ExerciseDefinition(
                    muscle = "Grand Dorsal (Fibres basses)",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1-2",
                    rest = "2.5 min",
                    restSec = 150,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Tirage vertical prise serrée",
                            grip = "Triangle double (poignée V) en prise neutre serrée",
                            bio = "Tire les coudes devant toi dans le plan sagittal vers les hanches. La prise neutre serrée protège le long biceps et recrute le grand dorsal bas."
                        ),
                        ExerciseVariant(
                            name = "Tractions assistées machine",
                            grip = "Poignées parallèles en prise neutre (jamais supination)",
                            bio = "Prise neutre parallèle stricte : conserve une légère flexion des coudes en bas de descente (5-10°) sans relâcher passivement les épaules."
                        ),
                        ExerciseVariant(
                            name = "Tirage poulie haute unilatéral",
                            grip = "Poignée D en prise neutre (paume vers le buste)",
                            bio = "Tire le coude dans l'axe de la hanche en prise neutre et arrête la remontée juste avant la tension passive complète sur l'épaule."
                        )
                    ),
                    bio = "Tire les coudes devant toi dans le plan sagittal vers les hanches. La prise neutre protège le long biceps et recrute le brachio-radial."
                ),
                ExerciseDefinition(
                    muscle = "Pectoraux (Isolation)",
                    sets = "3 x 10-12",
                    numSets = 3,
                    repMin = 10,
                    repMax = 12,
                    rir = "RIR 1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Pec Deck assis (Butterfly)",
                            grip = "Poignées verticales en prise neutre (paumes face à face)",
                            bio = "Garde les paumes face à face (prise neutre) et règle les bras de la machine pour stopper impérativement le retour dans l'alignement du buste."
                        ),
                        ExerciseVariant(
                            name = "Écarté poulie vis-à-vis debout",
                            grip = "Poignées D en prise neutre (poulies hauteur d'épaules)",
                            bio = "Coudes légèrement fléchis, ramène les poignées devant toi en prise neutre sans jamais laisser les mains passer derrière le plan du buste."
                        ),
                        ExerciseVariant(
                            name = "Écarté poulie banc assis 80°",
                            grip = "Sangles de poignets ou poignées D en prise neutre",
                            bio = "Dos calé au banc à 80° pour une stabilité maximale : prise neutre stricte et arrêt net dès que les coudes alignent le buste."
                        )
                    ),
                    bio = "Garde les paumes face à face (prise neutre) et stoppe impérativement le retour quand les bras arrivent dans l'alignement du buste."
                ),
                ExerciseDefinition(
                    muscle = "Haut du Dos & Arrière d'Épaule",
                    sets = "3 x 8-10",
                    numSets = 3,
                    repMin = 8,
                    repMax = 10,
                    rir = "RIR 1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Rowing poulie basse barre MAG large",
                            grip = "Poignées ergonomiques MAG larges en semi-pronation",
                            bio = "Tire avec les coudes ouverts à 45-60° en prise semi-pronation pour cibler trapèzes moyens, rhomboïdes et deltoïde postérieur sans conflit d'épaule."
                        ),
                        ExerciseVariant(
                            name = "Rowing T-Bar appuyé",
                            grip = "Poignées inclinées en semi-pronation ou neutres larges",
                            bio = "Poitrine calée sur l'appui, tire coudes ouverts à 45-60° en resserrant les omoplates et retiens 2s la descente."
                        ),
                        ExerciseVariant(
                            name = "Machine Rowing haut du dos",
                            grip = "Poignées hautes en semi-pronation, coudes à 45-60°",
                            bio = "Siège réglé pour tirer à hauteur du sternum avec coudes à 45-60°, sans hausser les trapèzes supérieurs."
                        )
                    ),
                    bio = "Tire avec les coudes ouverts à 45-60° en prise semi-pronation/neutre pour cibler trapèzes moyens, rhomboïdes et deltoïde postérieur sans conflit d'épaule."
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
                            name = "Élévations latérales machine",
                            grip = "Mains ouvertes relâchées, poussée uniquement par les coudes",
                            bio = "Pousse uniquement avec les coudes contre les boudins sans serrer les poignées pour isoler le deltoïde moyen."
                        ),
                        ExerciseVariant(
                            name = "Élévations latérales poulie basse",
                            grip = "Poignée D ou sangle en prise neutre, câble devant le bassin",
                            bio = "Passe le câble devant le bassin (jamais derrière le dos) et élève le bras dans le plan scapulaire (30° devant soi) jusqu'à l'horizontale."
                        ),
                        ExerciseVariant(
                            name = "Élévations latérales haltères",
                            grip = "Prise neutre, paumes tournées vers les cuisses (plan à 30°)",
                            bio = "Monte dans le plan scapulaire (30° vers l'avant) jusqu'à l'horizontale sans élan du buste ni haussement d'épaules."
                        )
                    ),
                    bio = "Pousse uniquement avec les coudes contre les boudins sans serrer les poignées pour isoler le deltoïde moyen."
                ),
                ExerciseDefinition(
                    muscle = "Biceps & Dessus Avant-bras",
                    sets = "3 x 10-12",
                    numSets = 3,
                    repMin = 10,
                    repMax = 12,
                    rir = "RIR 0-1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Curl poulie basse face poulie",
                            grip = "Barre EZ courte sur le pli extérieur en semi-supination",
                            bio = "Reste toujours face à la poulie avec les coudes légèrement devant le buste (jamais dos à la poulie type Bayesian curl)."
                        ),
                        ExerciseVariant(
                            name = "Spider Curl banc incliné 45°",
                            grip = "Barre EZ pli extérieur en semi-supination (bras devant le buste)",
                            bio = "Ventre calé sur banc à 45°, bras verticaux devant le buste : détend le tendon du long biceps proximal tout en maximisant la tension en haut."
                        ),
                        ExerciseVariant(
                            name = "Curl marteau corde poulie basse",
                            grip = "Corde double en prise neutre (focus brachio-radial)",
                            bio = "Coudes verrouillés légèrement devant les côtes en prise neutre stricte, contrôle 2s la descente sans tension dans la gouttière bicipitale."
                        )
                    ),
                    bio = "Reste toujours face à la poulie avec les coudes légèrement devant le buste (jamais dos à la poulie type Bayesian curl)."
                ),
                ExerciseDefinition(
                    muscle = "Triceps",
                    sets = "3 x 10-12",
                    numSets = 3,
                    repMin = 10,
                    repMax = 12,
                    rir = "RIR 0-1",
                    rest = "2 min",
                    restSec = 120,
                    variants = listOf(
                        ExerciseVariant(
                            name = "Extensions triceps unilatérales",
                            grip = "Prise directe sur la boule du câble en prise neutre",
                            bio = "Saisir directement la boule en caoutchouc aligne librement le poignet, le coude et l'épaule sans aucune torsion articulaire."
                        ),
                        ExerciseVariant(
                            name = "Extensions poulie haute corde",
                            grip = "Corde double en prise neutre (paumes face à face)",
                            bio = "Épaules basses verrouillées et coudes contre les côtes : tends complètement les bras en ouvrant légèrement la corde en bas."
                        ),
                        ExerciseVariant(
                            name = "Extensions poulie haute barre en V",
                            grip = "Barre en V en prise semi-pronation à 45°",
                            bio = "Poignets neutres sur la barre en V et coudes fixes contre les côtes pour pousser lourd sans enroulement d'épaule."
                        )
                    ),
                    bio = "Saisir directement la boule en caoutchouc aligne librement le poignet, le coude et l'épaule sans aucune torsion articulaire."
                )
            )
        )
    )

    val volumeData: List<VolumeMetric> = listOf(
        VolumeMetric("Pectoraux (Moyen & Claviculaire)", 12, "10-14 séries (6 Push + 6 Upper)"),
        VolumeMetric("Dos (Grand Dorsal, Trapèzes, Rhomboïdes)", 12, "10-14 séries (6 Pull + 6 Upper)"),
        VolumeMetric("Épaules (Antérieur, Latéral, Postérieur)", 12, "10-14 séries (6 Push + 3 Pull + 3 Upper)"),
        VolumeMetric("Biceps & Brachio-radial (Avant-bras)", 9, "8-12 séries (6 Pull + 3 Upper)"),
        VolumeMetric("Triceps (Latéral, Médial, Chef Long)", 9, "8-12 séries (6 Push + 3 Upper)"),
        VolumeMetric("Quadriceps & Fessiers (Hack Squat + Leg Ext.)", 6, "6 séries RIR 0-1 (Zéro Junk Volume)"),
        VolumeMetric("Ischios, Mollets & Sangle Abdominale", 9, "3 Ischios + 3 Mollets + 3 Abdos")
    )

    val biomechanicsRules: List<BiomechanicsRule> = listOf(
        BiomechanicsRule(
            title = "3 séries effectives (Zéro Junk Volume)",
            desc = "100 % des exercices sont calibrés en 3 séries (6-12 reps, repos 2 à 3 min) pour maximiser le recrutement moteur sans usure tendineuse parasite."
        ),
        BiomechanicsRule(
            title = "Zéro hyperextension d'épaule",
            desc = "Aucun Dips, aucun Bayesian Curl dos à la poulie. Extensions triceps Overhead à la poulie autorisées en prise neutre si 100 % indolores."
        ),
        BiomechanicsRule(
            title = "Plan scapulaire & Prises neutres",
            desc = "Poussées et tirages coudes à 30-45° en prise neutre ou semi-pronation (jamais de barre droite pronation coudes hauts)."
        ),
        BiomechanicsRule(
            title = "Exclusions strictes",
            desc = "Aucun soulevé de terre, aucun leg curl allongé, aucune machine convergente, ni tirage vertical prise large."
        )
    )

    fun defaultOrder(workoutIdx: Int): List<Int> {
        val count = workouts.getOrNull(workoutIdx)?.exercises?.size ?: return emptyList()
        return (0 until count).toList()
    }

    fun exerciseAt(workoutIdx: Int, origIdx: Int): ExerciseDefinition? =
        workouts.getOrNull(workoutIdx)?.exercises?.getOrNull(origIdx)

    fun variantAt(workoutIdx: Int, origIdx: Int, variantIdx: Int): ExerciseVariant? =
        exerciseAt(workoutIdx, origIdx)?.variants?.getOrNull(variantIdx)
}
