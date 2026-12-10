/* =========================================================================
   BASE DE DONNÉES STATIQUE DU PROGRAMME PPLU 4 JOURS — BASIC-FIT
   Approches Schoenfeld / Beardsley / Israetel • 3 Séries Effectives (Zéro Junk Volume)
   Hypertrophie Optimale & Amplitude Complète
   ========================================================================= */

export const WORKOUTS = [
    {
        id: "push",
        icon: "🔥",
        shortTab: "PUSH",
        subTab: "6 Exos • 18 S.",
        tab: "1. PUSH (6 Exos)",
        title: "SÉANCE 1 : PUSH",
        subtitle: "2 Pectoraux • 2 Épaules • 2 Triceps (3 séries effectives • Amplitude complète)",
        exercises: [
            {
                muscle: "Pectoraux (Faisceau moyen)",
                orderGroup: null,
                sets: "3 x 6-8",
                numSets: 3,
                repMin: 6,
                repMax: 8,
                rir: "RIR 1-2",
                rest: "3 min",
                restSec: 180,
                variants: [
                    {
                        name: "Chest Press convergente / assise",
                        grip: "Poignées horizontales ou semi-pronation, épaules basses et omoplates serrées",
                        bio: "Descends lentement (2s) jusqu'à l'étirement complet des pectoraux en bas, puis pousse de manière explosive sans décoller les épaules du dossier."
                    },
                    {
                        name: "Développé couché haltères",
                        grip: "Prise semi-pronation à 30-45° (haltères légèrement en biais)",
                        bio: "Coudes à 45° du buste, descends les haltères sous la ligne du torse pour un étirement profond des pectoraux (2s), puis remonte en convergeant légèrement."
                    },
                    {
                        name: "Cadre guidé plat",
                        grip: "Prise pronation 1,5x largeur d'épaules, poignets alignés",
                        bio: "Coudes à 45°, contrôle la descente (2s) jusqu'à effleurer le milieu des pectoraux pour maximiser l'étirement sous tension."
                    }
                ],
                bio: "Descends lentement (2s) jusqu'à l'étirement complet des pectoraux en bas, puis pousse de manière explosive sans décoller les épaules du dossier."
            },
            {
                muscle: "Deltoïdes Antérieurs & Moyens",
                orderGroup: "push_secondary",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1-2",
                rest: "2.5 min",
                restSec: 150,
                variants: [
                    {
                        name: "Shoulder Press machine (convergente)",
                        grip: "Poignées ergonomiques pronation ou neutres, coudes légèrement devant le buste",
                        bio: "Pousse dans le plan scapulaire (coudes à 30° devant soi) avec une descente contrôlée (2s) en amplitude complète jusqu'à hauteur des épaules/oreilles."
                    },
                    {
                        name: "Développé épaules haltères (75-80°)",
                        grip: "Prise pronation ou semi-pronation, coudes à 30° devant le buste",
                        bio: "Dossier à 75-80°, descends les haltères en amplitude complète jusqu'aux épaules/oreilles pour étirer les deltoïdes, puis pousse sans cambrer les lombaires."
                    },
                    {
                        name: "Développé militaire cadre guidé assis",
                        grip: "Prise pronation légèrement plus large que les épaules",
                        bio: "Banc à 80° devant la barre, descends sous contrôle jusqu'au niveau du menton/clavicules pour une surcharge maximale très stable."
                    }
                ],
                bio: "Pousse dans le plan scapulaire (coudes à 30° devant soi) avec une descente contrôlée (2s) en amplitude complète jusqu'à hauteur des épaules/oreilles."
            },
            {
                muscle: "Haut des Pectoraux (Claviculaire)",
                orderGroup: "push_secondary",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Écarté poulie basse (de bas en haut)",
                        grip: "Poignées D en prise neutre/semi-supination, coudes légèrement fléchis (15-20°)",
                        bio: "Trajectoire diagonale de bas en haut alignée sur les fibres claviculaires : laisse les bras s'étirer pleinement en bas/arrière (2s) puis rassemble les mains devant le haut du sternum."
                    },
                    {
                        name: "Développé incliné haltères (30°)",
                        grip: "Prise semi-pronation à 30-45°",
                        bio: "Banc incliné à 30° : descends profondément de chaque côté du haut des pectoraux (2s) pour maximiser l'étirement du faisceau claviculaire."
                    },
                    {
                        name: "Cadre guidé incliné (30°)",
                        grip: "Prise pronation 1,5x largeur d'épaules, poignets alignés",
                        bio: "Banc à 30°, descends la barre sous contrôle jusqu'à effleurer le haut des pectoraux (sous les clavicules) avant de pousser."
                    }
                ],
                bio: "Trajectoire diagonale de bas en haut alignée sur les fibres claviculaires : laisse les bras s'étirer pleinement en bas/arrière (2s) puis rassemble les mains devant le haut du sternum."
            },
            {
                muscle: "Deltoïdes Latéraux",
                orderGroup: "push_isolations",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Élévations latérales poulie (hauteur hanche)",
                        grip: "Poignée D ou sangle de poignet (poulie réglée hauteur de hanche/poignet)",
                        bio: "Poulie réglée à hauteur de hanche pour placer la tension maximale en position étirée : croise légèrement devant la cuisse puis élève dans le plan scapulaire (30° avant) jusqu'à l'horizontale."
                    },
                    {
                        name: "Machine élévations latérales",
                        grip: "Mains relâchées, poussée directe par les coudes",
                        bio: "Pousse uniquement avec les coudes contre les boudins jusqu'à l'horizontale avec une phase négative contrôlée (2s) sans hausser les trapèzes."
                    },
                    {
                        name: "Élévations latérales haltères assis",
                        grip: "Prise neutre, paumes vers les cuisses",
                        bio: "Buste gainé sans élan, monte dans le plan scapulaire (30° devant soi) jusqu'à l'horizontale et retiens 2s à la descente."
                    }
                ],
                bio: "Poulie réglée à hauteur de hanche pour placer la tension maximale en position étirée : croise légèrement devant la cuisse puis élève dans le plan scapulaire (30° avant) jusqu'à l'horizontale."
            },
            {
                muscle: "Triceps (Chef Long — Étirement)",
                orderGroup: "push_isolations",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Extensions triceps Overhead poulie (corde)",
                        grip: "Corde double en prise neutre • Dos à la poulie (hauteur bassin/milieu)",
                        bio: "Dos à la poulie, buste légèrement penché et coudes fixes pointés vers l'avant/haut : laisse les avant-bras plier au maximum derrière la tête pour un étirement complet du chef long, puis étends à fond."
                    },
                    {
                        name: "Extensions triceps Overhead poulie unilatéral",
                        grip: "Sangle, poignée D ou boule du câble • Un bras, coude fixe aligné au câble",
                        bio: "Bras au-dessus de la tête aligné dans l'axe du câble : flexion complète du coude en bas pour étirer le chef long au maximum, puis extension complète."
                    },
                    {
                        name: "Extensions triceps Overhead poulie (barre EZ)",
                        grip: "Barre EZ courte à la poulie • Dos à la poulie, coudes serrés",
                        bio: "Excellente stabilité pour charger lourd en position étirée : garde les coudes fixes et descends les mains loin derrière la tête avant d'étendre complètement."
                    }
                ],
                bio: "Dos à la poulie, buste légèrement penché et coudes fixes pointés vers l'avant/haut : laisse les avant-bras plier au maximum derrière la tête pour un étirement complet du chef long, puis étends à fond."
            },
            {
                muscle: "Triceps (Chefs Latéral & Médial)",
                orderGroup: "push_isolations",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Extensions triceps poulie haute (Barre V / droite)",
                        grip: "Barre en V ou barre droite courte en pronation/semi-pronation",
                        bio: "Coudes verrouillés contre les côtes et épaules fixes : laisse remonter les avant-bras jusqu'à flexion complète puis verrouille fermement en bas."
                    },
                    {
                        name: "Extension poulie haute unilatérale (sangle / boule)",
                        grip: "Sangle de poignet, poignée D ou boule du câble en prise neutre",
                        bio: "Aligne l'épaule, le coude et le câble en unilatéral : étends le bras le long de la hanche en contrôlant 2s le retour."
                    },
                    {
                        name: "Extensions poulie haute corde",
                        grip: "Corde double (ou double corde longue) en prise neutre",
                        bio: "Coudes fixes le long du buste : ouvre légèrement la corde en bas pour obtenir une contraction maximale des chefs latéral et médial."
                    }
                ],
                bio: "Coudes verrouillés contre les côtes et épaules fixes : laisse remonter les avant-bras jusqu'à flexion complète puis verrouille fermement en bas."
            }
        ]
    },
    {
        id: "pull",
        icon: "🧲",
        shortTab: "PULL",
        subTab: "6 Exos • 18 S.",
        tab: "2. PULL (6 Exos)",
        title: "SÉANCE 2 : PULL",
        subtitle: "2 Grand Dorsal • 2 Haut du Dos/Post. • 2 Biceps & Avant-bras",
        exercises: [
            {
                muscle: "Grand Dorsal (Largeur)",
                orderGroup: null,
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1-2",
                rest: "2.5 min",
                restSec: 150,
                variants: [
                    {
                        name: "Tirage vertical prise large pronation (ou MAG)",
                        grip: "Barre large pronation (1,3-1,5x épaules) ou barre MAG large (avec sangles)",
                        bio: "Laisse les épaules monter en haut pour un étirement complet du grand dorsal, puis tire les coudes vers le bas et les hanches jusqu'au haut du torse."
                    },
                    {
                        name: "Tractions lestées / poids de corps",
                        grip: "Barre fixe prise pronation large ou neutre (avec sangles si besoin)",
                        bio: "Descends jusqu'à l'extension complète bras tendus pour étirer pleinement le grand dorsal, puis tire la poitrine vers la barre sans à-coup."
                    },
                    {
                        name: "Tirage vertical poulie unilatéral",
                        grip: "Poignée D ou sangle en prise neutre (genou calé sous le boudin)",
                        bio: "Laisse le bras s'étirer complètement en haut, puis tire le coude devant toi vers la hanche en alignant le buste avec le grand dorsal."
                    }
                ],
                bio: "Laisse les épaules monter en haut pour un étirement complet du grand dorsal, puis tire les coudes vers le bas et les hanches jusqu'au haut du torse."
            },
            {
                muscle: "Grand Dorsal (Épaisseur basse)",
                orderGroup: "pull_rows",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1-2",
                rest: "2.5 min",
                restSec: 150,
                variants: [
                    {
                        name: "Rowing machine appui thoracique",
                        grip: "Poignées verticales basses en prise neutre serrée",
                        bio: "Poitrine collée au boudin, laisse les épaules partir en protraction en avant pour étirer le grand dorsal, puis tire les coudes vers les hanches."
                    },
                    {
                        name: "Rowing poulie basse assis",
                        grip: "Triangle double (poignée V) en prise neutre serrée",
                        bio: "Buste stable sans balancer : laisse les omoplates s'ouvrir en avant sur le retour (2s) puis tire le triangle vers le bas du ventre en rasant les côtes."
                    },
                    {
                        name: "Rowing haltère unilatéral sur banc",
                        grip: "Prise neutre stricte (sangle recommandée pour charger lourd)",
                        bio: "Laisse l'épaule descendre légèrement en bas pour étirer le grand dorsal, puis trace un arc vers la hanche coude proche du buste."
                    }
                ],
                bio: "Poitrine collée au boudin, laisse les épaules partir en protraction en avant pour étirer le grand dorsal, puis tire les coudes vers les hanches."
            },
            {
                muscle: "Trapèzes Moyens & Rhomboïdes",
                orderGroup: "pull_rows",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Rowing T-Bar appui poitrine",
                        grip: "Poignées larges en pronation ou semi-pronation (coudes à 45-60°)",
                        bio: "Poitrine calée sur l'appui : laisse les omoplates s'écarter complètement en bas (étirement maximal), puis tire coudes ouverts en resserrant fort le haut du dos."
                    },
                    {
                        name: "Rowing poulie basse barre large / MAG",
                        grip: "Barre droite large pronation ou barre MAG large",
                        bio: "Tire vers le sternum coudes ouverts à 45-60° en resserrant les omoplates, puis contrôle le retour en protraction complète."
                    },
                    {
                        name: "Rowing haltères banc incliné 45°",
                        grip: "Prise pronation ou semi-pronation, coudes ouverts à 45-60°",
                        bio: "Poitrine collée au banc à 45°, descends bras tendus en laissant les omoplates s'étirer puis tire coudes ouverts sans cambrer les lombaires."
                    }
                ],
                bio: "Poitrine calée sur l'appui : laisse les omoplates s'écarter complètement en bas (étirement maximal), puis tire coudes ouverts en resserrant fort le haut du dos."
            },
            {
                muscle: "Deltoïdes Postérieurs",
                orderGroup: "pull_accessories",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Oiseau au Pec Deck inversé",
                        grip: "Poignées horizontales (pronation) ou verticales (neutre), bras quasi tendus",
                        bio: "Pousse les mains vers l'arrière et l'extérieur en gardant les omoplates stables (sans les écraser excessivement) pour isoler le deltoïde postérieur."
                    },
                    {
                        name: "Oiseau poulie vis-à-vis croisée",
                        grip: "Prise directe sur les boules des câbles ou sangles (poulies hauteur d'épaules)",
                        bio: "Croise les câbles devant toi pour un étirement maximal, puis écarte les bras dans un angle de 30-45° sous l'horizontale avec tension continue."
                    },
                    {
                        name: "Facepull poulie haute assis",
                        grip: "Corde double en prise neutre, pouces tirés vers l'arrière",
                        bio: "Tire la corde vers le front/tempes en écartant les mains et en gardant les coudes hauts pour cibler l'arrière d'épaule et les rotateurs externes."
                    }
                ],
                bio: "Pousse les mains vers l'arrière et l'extérieur en gardant les omoplates stables (sans les écraser excessivement) pour isoler le deltoïde postérieur."
            },
            {
                muscle: "Biceps (Flexion complète)",
                orderGroup: "pull_accessories",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Curl au pupitre (barre EZ)",
                        grip: "Barre EZ sur le pli extérieur en semi-supination",
                        bio: "Bras plaqués sur le pupitre pour une stabilité maximale : descends lentement (2s) jusqu'à l'extension complète contrôlée (sans claquer le coude) pour maximiser l'étirement."
                    },
                    {
                        name: "Machine pupitre guidée",
                        grip: "Poignées coudées en semi-supination, coudes alignés à l'axe",
                        bio: "Tension continue sur toute l'amplitude : contrôle 2s la phase excentrique jusqu'en bas avant de remonter de façon fluide."
                    },
                    {
                        name: "Curl pupitre haltère unilatéral",
                        grip: "Prise supination ou semi-supination, bras calé sur le pupitre",
                        bio: "Travail unilatéral sans triche : étire complètement le biceps en bas sous contrôle (2s) puis contracte fort en haut."
                    }
                ],
                bio: "Bras plaqués sur le pupitre pour une stabilité maximale : descends lentement (2s) jusqu'à l'extension complète contrôlée (sans claquer le coude) pour maximiser l'étirement."
            },
            {
                muscle: "Brachial & Avant-bras (Brachio-radial)",
                orderGroup: null,
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Curl marteau corde poulie basse",
                        grip: "Corde double en prise neutre, pouces vers le plafond",
                        bio: "Coudes fixes le long des côtes en prise neutre : tension continue sur le brachio-radial et le brachial antérieur avec contrôle de 2s à la descente."
                    },
                    {
                        name: "Curl marteau haltères",
                        grip: "Prise neutre stricte (pouce collé au disque supérieur)",
                        bio: "Coudes verrouillés le long du buste sans élan, monte en prise marteau puis retiens 2s à la descente."
                    },
                    {
                        name: "Curl inversé barre EZ",
                        grip: "Barre EZ en pronation (paumes vers le sol)",
                        bio: "Coudes collés aux côtes et poignets gainés alignés aux avant-bras pour cibler directement le brachio-radial et les extenseurs de l'avant-bras."
                    }
                ],
                bio: "Coudes fixes le long des côtes en prise neutre : tension continue sur le brachio-radial et le brachial antérieur avec contrôle de 2s à la descente."
            }
        ]
    },
    {
        id: "legs",
        icon: "🦵",
        shortTab: "LEGS",
        subTab: "7 Exos • 21 S.",
        tab: "3. LEGS (7 Exos)",
        title: "SÉANCE 3 : LEGS (HAUTE INTENSITÉ)",
        subtitle: "6 Quads • 6 Ischios/Fessiers • 3 Adducteurs • 3 Mollets • 3 Abdos",
        exercises: [
            {
                muscle: "Quadriceps (3 Vastes) & Fessiers",
                orderGroup: null,
                sets: "3 x 6-8",
                numSets: 3,
                repMin: 6,
                repMax: 8,
                rir: "RIR 1-2",
                rest: "3 min",
                restSec: 180,
                variants: [
                    {
                        name: "Hack Squat",
                        grip: "Mains poignées d'épaules • Pieds bas largeur épaules",
                        bio: "Amplitude complète (mollets contre ischios) sous contrôle (2s) : maximise la flexion de genou et l'étirement des quadriceps et fessiers sans fatigue lombaire."
                    },
                    {
                        name: "Presse à cuisses 45°",
                        grip: "Mains poignées du siège • Pieds bas/milieu largeur épaules",
                        bio: "Bas du dos et bassin plaqués au dossier en permanence : descends jusqu'à flexion maximale des genoux sans décoller les lombaires."
                    },
                    {
                        name: "Squat cadre guidé (talons surélevés)",
                        grip: "Barre sur trapèzes, pieds légèrement avancés sur cales/disques",
                        bio: "Buste droit et genoux poussés loin vers l'avant en amplitude complète pour un recrutement massif des quadriceps en toute stabilité."
                    }
                ],
                bio: "Amplitude complète (mollets contre ischios) sous contrôle (2s) : maximise la flexion de genou et l'étirement des quadriceps et fessiers sans fatigue lombaire."
            },
            {
                muscle: "Chaîne Postérieure (Ischios & Fessiers)",
                orderGroup: null,
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1-2",
                rest: "2.5 min",
                restSec: 150,
                variants: [
                    {
                        name: "Soulevé de terre Roumain (RDL cadre guidé)",
                        grip: "Barre guidée prise pronation largeur d'épaules (sangles recommandées)",
                        bio: "Genoux très légèrement déverrouillés et dos plat : pousse les hanches loin en arrière en descendant lentement (2-3s) jusqu'à l'étirement maximal des ischios (mi-tibia), puis contracte les fessiers pour remonter."
                    },
                    {
                        name: "Hip Thrust machine (ou cadre guidé)",
                        grip: "Ceinture/boudin calé sur le bassin • Tibias verticaux en haut",
                        bio: "Alternative 100 % guidée (sans RDL) : garde le menton rentré et les côtes basses, pousse par les talons jusqu'à extension complète des hanches avec 1s de contraction en haut."
                    },
                    {
                        name: "Presse à cuisses 45° pieds hauts (ischios/fessiers)",
                        grip: "Mains poignées du siège • Pieds tout en haut du plateau, largeur épaules",
                        bio: "Alternative 100 % guidée (sans RDL) : pieds placés en haut du plateau et poussée par les talons pour maximiser l'extension de hanche (fessiers et haut des ischios)."
                    }
                ],
                bio: "Genoux très légèrement déverrouillés et dos plat : pousse les hanches loin en arrière en descendant lentement (2-3s) jusqu'à l'étirement maximal des ischios (mi-tibia), puis contracte les fessiers pour remonter."
            },
            {
                muscle: "Ischio-jambiers (Flexion genou)",
                orderGroup: "legs_isolations",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 0-1",
                rest: "2.5 min",
                restSec: 150,
                variants: [
                    {
                        name: "Leg Curl assis",
                        grip: "Boudin bien serré sur les cuisses • Chevilles fléchies (dorsiflexion)",
                        bio: "Hanches fléchies (buste légèrement penché en avant) pour étirer les ischios au maximum : flexion explosive et retour contrôlé sur 2s."
                    },
                    {
                        name: "Leg Curl allongé (ou debout unilatéral)",
                        grip: "Poignées verrouillées • Bassin plaqué contre le banc",
                        bio: "Maintiens fermement les hanches collées au banc sans cambrer les lombaires, fléchis complètement les genoux et retiens 2s le retour."
                    },
                    {
                        name: "Leg Curl assis unilatéral",
                        grip: "Boudin verrouillé • Une jambe à la fois, cheville fléchie",
                        bio: "Corrige les déséquilibres droite/gauche avec un étirement maximal à la hanche et un contrôle strict sur chaque répétition."
                    }
                ],
                bio: "Hanches fléchies (buste légèrement penché en avant) pour étirer les ischios au maximum : flexion explosive et retour contrôlé sur 2s."
            },
            {
                muscle: "Quadriceps (Droit Fémoral)",
                orderGroup: "legs_isolations",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Leg Extension assis",
                        grip: "Mains verrouillées poignées siège • Dossier reculé d'un cran",
                        bio: "Reculer le dossier ouvre l'angle de la hanche et cible spécifiquement le droit fémoral (seul chef du quadriceps peu recruté par le Hack Squat)."
                    },
                    {
                        name: "Leg Extension unilatéral",
                        grip: "Mains poignées du siège • Genou aligné à l'axe rouge",
                        bio: "Aligne parfaitement le genou sur l'axe de rotation, verrouille les hanches via les poignées et contrôle 2s chaque descente."
                    },
                    {
                        name: "Fentes bulgares cadre guidé (ou haltères)",
                        grip: "Pied arrière sur banc, buste droit ou légèrement incliné",
                        bio: "Descends le genou arrière vers le sol en amplitude complète pour un étirement puissant des quadriceps et fessiers."
                    }
                ],
                bio: "Reculer le dossier ouvre l'angle de la hanche et cible spécifiquement le droit fémoral (seul chef du quadriceps peu recruté par le Hack Squat)."
            },
            {
                muscle: "Adducteurs (Intérieur cuisse)",
                orderGroup: "legs_isolations",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Machine Adducteurs assise",
                        grip: "Mains poignées du siège • Ouverture réglée à amplitude maximale confortable",
                        bio: "Laisse les boudins s'ouvrir lentement (2s) jusqu'à un étirement profond de l'intérieur des cuisses, marque une micro-pause puis resserre avec contrôle."
                    },
                    {
                        name: "Adduction hanche poulie basse (sangle)",
                        grip: "Sangle de cheville sur poulie basse, main en appui sur la colonne",
                        bio: "Ramène la jambe tendue devant la jambe d'appui sans tourner le bassin, avec un retour lent en étirement complet."
                    },
                    {
                        name: "Presse à cuisses 45° pieds larges (sumo)",
                        grip: "Pieds placés très larges et pointes ouvertes à 45° sur le plateau",
                        bio: "Descends profondément en ouvrant les genoux dans l'axe des pointes de pieds pour recruter fortement le grand adducteur et les fessiers."
                    }
                ],
                bio: "Laisse les boudins s'ouvrir lentement (2s) jusqu'à un étirement profond de l'intérieur des cuisses, marque une micro-pause puis resserre avec contrôle."
            },
            {
                muscle: "Mollets (Jambes tendues)",
                orderGroup: "legs_finishers",
                sets: "3 x 8-12",
                numSets: 3,
                repMin: 8,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Mollets à la presse 45°",
                        grip: "Mains poignées de sécurité • Avant-pieds bord inférieur du plateau",
                        bio: "Genoux tendus (sans hyperextension) : marque 2 secondes complètes d'arrêt en bas en étirement profond pour dissiper le rebond du tendon d'Achille."
                    },
                    {
                        name: "Mollets debout machine",
                        grip: "Mains poignées d'épaules • Avant-pieds sur cale",
                        bio: "Genoux tendus et gainés : descends talons au plus bas avec 2s de pause en étirement avant une poussée explosive sur le gros orteil."
                    },
                    {
                        name: "Mollets debout cadre guidé (sur cale)",
                        grip: "Barre sur trapèzes • Avant-pieds sur step ou cale stable",
                        bio: "Genoux tendus, amplitude maximale en étirement complet avec pause de 2s en bas à chaque répétition."
                    }
                ],
                bio: "Genoux tendus (sans hyperextension) : marque 2 secondes complètes d'arrêt en bas en étirement profond pour dissiper le rebond du tendon d'Achille."
            },
            {
                muscle: "Sangle Abdominale",
                orderGroup: "legs_finishers",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Crunch poulie haute à genoux",
                        grip: "Corde double maintenue contre les tempes/nuque",
                        bio: "Enroule la colonne lombaire (sternum vers pubis) hanches fixes sans tirer avec les bras, puis remonte en contrôlant l'étirement."
                    },
                    {
                        name: "Relevé de jambes suspendu barre fixe",
                        grip: "Prise pronation barre fixe (ou sangles de coudes / chaise romaine)",
                        bio: "Enroule activement le bassin vers le sternum en haut du mouvement (flexion spinale pure, pas seulement lever les jambes) et retiens 2s la descente."
                    },
                    {
                        name: "Crunch machine assis",
                        grip: "Poignées hautes en prise neutre, coudes calés sur les boudins",
                        bio: "Expire fort en enroulant le buste vers le pubis sous charge progressive et contrôle le retour sur 2s."
                    }
                ],
                bio: "Enroule la colonne lombaire (sternum vers pubis) hanches fixes sans tirer avec les bras, puis remonte en contrôlant l'étirement."
            }
        ]
    },
    {
        id: "upper",
        icon: "⚡",
        shortTab: "UPPER",
        subTab: "7 Exos • 21 S.",
        tab: "4. UPPER (7 Exos)",
        title: "SÉANCE 4 : UPPER",
        subtitle: "Alternance Pecs / Dos • Épaules • Biceps Étiré • Triceps Overhead",
        exercises: [
            {
                muscle: "Pectoraux (Claviculaire)",
                orderGroup: "upper_primary",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1-2",
                rest: "2.5 min",
                restSec: 150,
                variants: [
                    {
                        name: "Développé incliné haltères (30°)",
                        grip: "Prise semi-pronation à 30-45°",
                        bio: "Banc incliné à 30° : descends profondément (2s) de chaque côté du haut des pectoraux pour un étirement maximal du faisceau claviculaire."
                    },
                    {
                        name: "Machine Développé incliné convergente",
                        grip: "Poignées ergonomiques pronation ou semi-pronation, épaules basses",
                        bio: "Stabilité maximale et trajectoire convergente : règle le siège pour obtenir un étirement complet du haut des pecs en bas avant de pousser."
                    },
                    {
                        name: "Développé incliné cadre guidé (30°)",
                        grip: "Prise pronation 1,5x largeur d'épaules, poignets alignés",
                        bio: "Banc à 30°, descends la barre sous contrôle (2s) jusqu'à effleurer le haut du torse avant de pousser de manière explosive."
                    }
                ],
                bio: "Banc incliné à 30° : descends profondément (2s) de chaque côté du haut des pectoraux pour un étirement maximal du faisceau claviculaire."
            },
            {
                muscle: "Grand Dorsal (Fibres basses)",
                orderGroup: "upper_primary",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1-2",
                rest: "2.5 min",
                restSec: 150,
                variants: [
                    {
                        name: "Tirage vertical prise serrée",
                        grip: "Triangle double (poignée V) en prise neutre serrée",
                        bio: "Laisse les bras s'étirer complètement en haut, puis tire les coudes devant toi dans le plan sagittal vers les hanches pour recruter le grand dorsal bas."
                    },
                    {
                        name: "Tractions lestées / assistées",
                        grip: "Poignées parallèles prise neutre ou pronation",
                        bio: "Amplitude complète bras tendus en bas pour un étirement maximal du grand dorsal, puis monte le torse vers la barre sous contrôle."
                    },
                    {
                        name: "Tirage poulie haute unilatéral",
                        grip: "Poignée D ou sangle en prise neutre",
                        bio: "Étirement complet en haut puis tirage du coude vers la hanche dans le plan sagittal, buste fixe."
                    }
                ],
                bio: "Laisse les bras s'étirer complètement en haut, puis tire les coudes devant toi dans le plan sagittal vers les hanches pour recruter le grand dorsal bas."
            },
            {
                muscle: "Pectoraux (Isolation & Étirement)",
                orderGroup: "upper_secondary",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Pec Deck assis (Butterfly)",
                        grip: "Poignées verticales ou horizontales, coudes légèrement fléchis",
                        bio: "Règle les bras en arrière pour aller chercher un étirement profond et contrôlé des pectoraux (2s), puis rassemble les coudes devant la poitrine."
                    },
                    {
                        name: "Écarté poulie vis-à-vis (banc assis ou debout)",
                        grip: "Poignées D ou sangles (poulies hauteur d'épaules/pectoraux)",
                        bio: "Dos calé sur un banc à 80° (ou debout stable) : ouvre grand les bras en arrière pour étirer les pecs au maximum, puis ferme devant le sternum."
                    },
                    {
                        name: "Dips lestés (buste penché)",
                        grip: "Barres parallèles largeur moyenne, buste incliné à 30° en avant",
                        bio: "Descends profondément en ouvrant légèrement les coudes pour un étirement massif des pectoraux, puis repousse sans verrouiller brusquement."
                    }
                ],
                bio: "Règle les bras en arrière pour aller chercher un étirement profond et contrôlé des pectoraux (2s), puis rassemble les coudes devant la poitrine."
            },
            {
                muscle: "Haut du Dos & Arrière d'Épaule",
                orderGroup: "upper_secondary",
                sets: "3 x 8-10",
                numSets: 3,
                repMin: 8,
                repMax: 10,
                rir: "RIR 1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Rowing poulie basse barre large / MAG",
                        grip: "Barre large pronation ou barre MAG large",
                        bio: "Laisse les omoplates partir en protraction complète en avant, puis tire vers le bas du sternum coudes ouverts à 45-60°."
                    },
                    {
                        name: "Rowing T-Bar appuyé",
                        grip: "Poignées larges en pronation ou semi-pronation",
                        bio: "Poitrine collée à l'appui : étirement complet en bas (protraction) puis tirage coudes ouverts à 45-60° en serrant les omoplates."
                    },
                    {
                        name: "Machine Rowing haut du dos (convergente)",
                        grip: "Poignées hautes pronation/semi-pronation, coudes à 45-60°",
                        bio: "Siège réglé pour tirer à hauteur du sternum avec étirement profond en avant et contraction nette du haut du dos."
                    }
                ],
                bio: "Laisse les omoplates partir en protraction complète en avant, puis tire vers le bas du sternum coudes ouverts à 45-60°."
            },
            {
                muscle: "Deltoïdes Latéraux",
                orderGroup: "upper_isolations",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Élévations latérales machine",
                        grip: "Mains ouvertes relâchées, poussée uniquement par les coudes",
                        bio: "Pousse uniquement avec les coudes contre les boudins jusqu'à l'horizontale avec un contrôle de 2s à la descente pour isoler le deltoïde moyen."
                    },
                    {
                        name: "Élévations latérales poulie (hauteur hanche)",
                        grip: "Poignée D ou sangle, poulie réglée à hauteur de hanche",
                        bio: "Tension maximale en position étirée : croise devant la cuisse puis élève dans le plan scapulaire (30° avant) jusqu'à l'horizontale."
                    },
                    {
                        name: "Élévations latérales haltères",
                        grip: "Prise neutre, paumes tournées vers les cuisses",
                        bio: "Monte dans le plan scapulaire (30° vers l'avant) jusqu'à l'horizontale sans élan du buste ni haussement d'épaules."
                    }
                ],
                bio: "Pousse uniquement avec les coudes contre les boudins jusqu'à l'horizontale avec un contrôle de 2s à la descente pour isoler le deltoïde moyen."
            },
            {
                muscle: "Biceps (Chef Long — Étirement)",
                orderGroup: "upper_isolations",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Bayesian Curl (dos à la poulie basse)",
                        grip: "Poignée D ou sangle en supination • Dos à la poulie basse (unilatéral ou bilatéral)",
                        bio: "Fais un pas en avant dos à la poulie pour placer le coude derrière le buste : étirement maximal du chef long du biceps sous tension continue tout au long du mouvement."
                    },
                    {
                        name: "Curl incliné haltères (banc 45°)",
                        grip: "Prise supination, bras pendants verticalement derrière le buste",
                        bio: "Dos calé sur un banc à 45°, garde les coudes fixes légèrement en arrière du torse pour un étirement maximal du chef long à chaque rep."
                    },
                    {
                        name: "Curl poulie basse barre EZ (face poulie)",
                        grip: "Barre EZ courte sur le pli extérieur en semi-supination",
                        bio: "Face à la poulie basse, coudes fixes le long des côtes : flexion complète et retour contrôlé sur 2s avec tension constante."
                    }
                ],
                bio: "Fais un pas en avant dos à la poulie pour placer le coude derrière le buste : étirement maximal du chef long du biceps sous tension continue tout au long du mouvement."
            },
            {
                muscle: "Triceps (Chef Long — Overhead Poulie)",
                orderGroup: "upper_isolations",
                sets: "3 x 10-12",
                numSets: 3,
                repMin: 10,
                repMax: 12,
                rir: "RIR 0-1",
                rest: "2 min",
                restSec: 120,
                variants: [
                    {
                        name: "Extensions triceps Overhead poulie unilatéral",
                        grip: "Sangle, poignée D ou boule du câble • Coude fixe aligné au câble",
                        bio: "Un bras à la fois, bras au-dessus de la tête aligné au câble : flexion complète du coude en bas pour étirer au maximum le chef long, puis extension complète."
                    },
                    {
                        name: "Extensions triceps Overhead poulie (corde)",
                        grip: "Corde double en prise neutre • Dos à la poulie (hauteur bassin/milieu)",
                        bio: "Dos à la poulie, coudes fixes pointés vers le haut : laisse la corde descendre loin derrière la nuque (étirement complet) puis tends fermement les bras."
                    },
                    {
                        name: "Extensions poulie haute (barre V ou corde)",
                        grip: "Barre en V ou corde double en prise neutre/semi-pronation",
                        bio: "Coudes verrouillés le long des côtes : extension complète vers le bas avec phase négative contrôlée de 2s."
                    }
                ],
                bio: "Un bras à la fois, bras au-dessus de la tête aligné au câble : flexion complète du coude en bas pour étirer au maximum le chef long, puis extension complète."
            }
        ]
    }
];

export const VOLUME_DATA = [
    { muscle: "Pectoraux (Moyen & Claviculaire)", sets: 12, target: "10-14 séries (6 Push + 6 Upper)" },
    { muscle: "Dos (Grand Dorsal, Trapèzes, Rhomboïdes)", sets: 12, target: "10-14 séries (6 Pull + 6 Upper)" },
    { muscle: "Épaules (Antérieur, Latéral, Postérieur)", sets: 12, target: "10-14 séries (6 Push + 3 Pull + 3 Upper)" },
    { muscle: "Biceps & Brachio-radial (Avant-bras)", sets: 9, target: "8-12 séries (6 Pull + 3 Upper)" },
    { muscle: "Triceps (Chef Long, Latéral & Médial)", sets: 9, target: "8-12 séries (6 Push + 3 Upper)" },
    { muscle: "Quadriceps, Fessiers & Adducteurs", sets: 9, target: "6 Quads + 3 Adducteurs (Haute intensité)" },
    { muscle: "Ischios, Mollets & Sangle Abdominale", sets: 12, target: "6 Ischios/Fessiers + 3 Mollets + 3 Abdos" }
];

export const BIOMECHANICS_RULES = [
    {
        title: "3 séries effectives (Zéro Junk Volume)",
        desc: "100 % des exercices sont calibrés en 3 séries (6-12 reps, RIR 0-2, repos 2 à 3 min) pour maximiser le recrutement moteur sans fatigue parasite."
    },
    {
        title: "Amplitude complète & Étirement sous tension",
        desc: "Descends sous contrôle (2s) jusqu'à l'étirement maximal du muscle cible sur chaque exercice (pectoraux, dos, ischios, biceps, triceps Overhead)."
    },
    {
        title: "Stabilité & Surcharge Progressive",
        desc: "Priorité aux machines guidées/convergentes, poulies et appuis thoraciques pour pousser proche de l'échec en sécurité et progresser séance après séance."
    },
    {
        title: "Profils de résistance complémentaires",
        desc: "Chaque muscle est stimulé en position étirée (Overhead, Bayesian, RDL, Incliné) et en position raccourcie/milieu (Pupitre, Pushdown, Pec Deck)."
    }
];
