# 📱 PPLU Basic-Fit

Application Android **100 % native (Kotlin + Jetpack Compose Material 3)** et **100 % hors-ligne** pour suivre ses séances de musculation en salle sans compte, sans abonnement et sans friction.

---

## 🎯 Fonctionnalités

### Programmes & Continuité multi-programmes
- **Choix libre PPL + U / UL + UL** : basculez à tout moment depuis *Système → Réglages* entre **PPL + U** (*Push / Pull / Legs / Upper* — 78 séries) et **UL + UL** (*Upper A / Lower A / Upper B / Lower B* — 75 séries). La barre de navigation (adaptative N séances), la reprise intelligente, les widgets d'accueil et les raccourcis d'icône Android se synchronisent automatiquement sur le programme actif.
- **Stockage unifié par exercice** : chaque exercice possède un identifiant unique partagé entre programmes. Charges, historiques multi-dates, notes de réglages machine, ratio de poulie (`1:1 | 2:1`) et progression coach suivent instantanément dans les deux sens (`PPL + U` ↔ `UL + UL`), tandis que les brouillons de séance en cours restent strictement isolés par séance.
- **Continuité totale du suivi et des flammes** : changer de programme en milieu de semaine conserve intactes les flammes (*streak*), le calendrier interactif 28 jours, la tendance 8 semaines, la durée moyenne, le tonnage et le volume hebdomadaire 7 jours (comparé à la cible du programme actif), les **Records Personnels (PR) unifiés** sans doublons et le cycle **Deload**.

### Entraînement en salle (une main)
- **Mode Focus, repères & finition visuelle** : accueil guidé en 3 étapes à la 1ʳᵉ ouverture (choix du programme, réglages du chrono, résumé prêt à démarrer — masqué pour les utilisateurs existants), interface sombre équilibrée `60-30-10` (échelle typographique unifiée, ombres discrètes, accents coordonnés : violet pour le focus actif et les sélections, émeraude pour les validations et objectifs atteints, or/ambre pour les streaks, PR, échauffements, pause et Deload, bleu ciel pour le volume en cours et les repères analytiques), retours tactiles instantanés (micro-enfoncement au toucher et haptique homogène), repère discret sur la séance recommandée dans la barre du bas, mode Focus ouvrant uniquement l'exercice en cours (repli automatique et passage fluide à l'exercice suivant après validation), consigne technique et prise repliées derrière un bandeau `Technique • …`, pastilles numérotées (`1` à `7`) animées au passage en validé (`✓`), barre de progression dynamisée en fin de séance et infobulles d'aide sur la barre du haut.
- **Saisie rapide & hiérarchie visuelle** : champs `KG` / `REPS` avec boutons `−` / `+` élargis (`±1 kg` partout, `±1` rep), mise en avant ciblée de la série active et du conseil coach, pré-remplissage en gris des séries suivantes, validation tout-en-un `✓` (avec rebond discret, auto-complétion et lancement auto du repos), surlignage bref lors du pré-remplissage coach, badges temps réel (`Cible`, `PR`, alerte saisie invalide) et bouton fixe *Terminer & Archiver* sous le pouce dès que la séance atteint 100 %.
- **3 variantes par exercice nommées par équipement** : bascule instantanée (*Machine*, *Haltères*, *Poulie*, *Guidé*…) avec repère d'historique, charges, notes et temps de repos adaptés.
- **Ordre biomécanique sécurisé** : exercices d'ancrage verrouillés (`🔒`) et réorganisation à la volée (`↑` / `↓`) au sein d'un même groupe.
- **Outils intégrés** : conversion poulie `1:1 | 2:1`, calculateur de disques (réglage de barre repliable), icône claire *Écran allumé* et mode condensé 1 écran (**Screen**).

### Coaching & Suivi
- **Double progression en 1 tap** : objectif du jour calculé depuis la dernière performance de l'exercice quel que soit le programme (charges et répétitions au poids de corps `PDC`), détection de stagnation, semaine **Deload** avec rappel doux en fin de cycle (4 séances ou 7 jours) et suivi du ressenti d'effort (**RIR**).
- **Échauffement & mémoire machine** : calculateur `🔥 Chauffe` adapté à la position de l'exercice, aux poulies `2:1` et au mode Deload `-15 %`, notes de réglages et historique multi-dates avec suivi PR et courbe d'évolution duale (`Charge max` / `1RM estimé`).
- **Onglet Système en 2 vues (`Suivi` / `Réglages`)** : tableau de bord unifié (flammes, calendrier 28 jours, tendance 8 semaines, volume 7j vs cible active), journal détaillé avec vrais libellés et notes d'origine, **PR unifiés** cliquables et réglages du programme.

### Chrono natif, Widgets & Santé Connect
- **Chronomètre natif & Samsung Now Bar** : pilule flottante avec barre fluide et indicateur `+15s` / `−15s`, service Android compatible **Live Updates / Now Bar** (One UI 8+, Android 16) avec contrôles épurés (`Pause / Reprendre`, `Arrêter`), maintien de l'écran actif, réglages essentiels au premier plan (**Son**, **Vibration**) et options avancées repliables (**Notification de fin**, **Chrono en direct / Now Bar**, **pré-alerte -10 s**, permissions).
- **Widgets d'écran d'accueil adaptatifs** : Express (`4×1`), Flamme (`2×2`), Standard (`4×2`) et QG (`4×3`), rafraîchis immédiatement au changement de programme. Pastilles de rotation et bouton principal adaptés au programme actif (`PUSH / PULL / LEGS / UPPER` ou `UP A / LOW A / UP B / LOW B`), avec flammes et tonnage 7j calculés globalement.
- **Health Connect** : synchronisation optionnelle des séances terminées vers Santé Connect avec le vrai nom du programme et de la séance (ex. `PPLU — PUSH`, `ULUL — UPPER A`).

### Bilan, Partage & Sauvegarde locale
- **Écran Victoire & Story 9:16** : archivage direct sans boîte de confirmation quand la séance est complète à 100 %, bilan de victoire animé (chiffres clés tonnage/durée/flamme, liste des **records battus du jour**), indicateurs de chargement réactifs et fiche **PNG HD (`1080×1920`)** prête à partager (fiche seule ou pack du programme actif), fidèle au programme d'origine de chaque séance.
- **100 % local & portable** : base Room v5 + DataStore (incluant le programme actif), export/import `.json` v9 multi-programmes (100 % rétrocompatible `v5`/`v6`/`v7`/`v8` et anciennes `v9`, ouvertes par défaut en `PPL + U`), validation en direct lors du collage, messages d'erreur clairs et sans jargon technique, presse-papiers & auto-sauvegarde rangés en bloc repliable et réinitialisation protégée (bloc repliable, export préalable et double confirmation).

---

## 📲 Installation

1. Téléchargez **`pplu-native-vX.Y.Z.apk`** depuis les [**Releases GitHub**](https://github.com/pierre-mcd38/PPLU-Basicfit/releases/latest) (ou configurez **Obtainium** sur ce dépôt).
2. Installez l'APK (`com.basicfit.pplu.kt`) : l'application fonctionne immédiatement hors-ligne.

---

## 🗂️ Architecture

```text
├── domain/                          # Kotlin JVM pur (zéro dépendance Android)
│   └── src/main/kotlin/com/basicfit/pplu/domain/
│       ├── program/                 # Catalogue modulaire (PpluProgram, séances PPL+U/UL+UL, règles/volumes, requêtes)
│       ├── model/                   # Modèles programme, suivi et calculs
│       └── logic/                   # Progression, échauffement, poulies, disques, validation/archivage/PR,
│                                    # analytique et migration/fusion JSON (v5 -> v6 -> v7 -> v8 -> v9)
├── app/                             # Application Android Jetpack Compose Material 3
│   └── src/main/kotlin/com/basicfit/pplu/
│       ├── data/                    # Room v5 (WorkoutConfigDao, SessionLogDao, ExerciseDataDao + PpluLocalStore), DataStore, Repository
│       ├── platform/                # timer/ (StateMachine, Coordinator, Service + Now Bar), health/ (Health Connect),
│       │                            # widget/ (Glance 4 formats, WidgetPresentation), share/ (Story, Recap, JSON, auto-backup SAF)
│       └── ui/                      # Écrans Compose 60-30-10 & *Presentation.kt (navigation/, workout/, system/, story/, components/, theme/)
├── config/detekt/                   # Règles qualité Detekt strictes (sans baseline)
└── .github/workflows/
    └── build-android.yml            # CI/CD parallèle (push & PR) : qualité (tests/JaCoCo/Lint/Detekt/Sonar) + APK -> Release auto sur main
```

---

## 🛠️ Compilation & Tests

Prérequis : **JDK 17+** et **Android SDK** (`compileSdk 36`, `minSdk 26`, `targetSdk 36`).

```powershell
# Tests unitaires (:domain + Room/ViewModel/Service :app)
.\gradlew.bat :domain:test :app:testDebugUnitTest --no-daemon

# Qualité & couverture (JaCoCo + Android Lint + Detekt)
.\gradlew.bat :domain:jacocoTestReport :app:jacocoDebugUnitTestReport :app:lintDebug :domain:detekt :app:detekt --no-daemon

# Build APK Release (signé via variables d'environnement ou keystore.properties local ignoré par Git)
.\gradlew.bat :app:assembleRelease --no-daemon
```
