# 📱 PPLU Basic-Fit • Application Android Native (Kotlin & Jetpack Compose)

**PPLU Basic-Fit** est une application mobile Android **100 % native (Kotlin + Jetpack Compose Material 3)** et **100 % hors-ligne**, conçue pour suivre ses séances de musculation en salle de manière fluide, rapide et sans aucune distraction.

Contrairement aux applications commerciales lourdes qui imposent création de compte, abonnement, connexion Internet permanente et clics superflus pour saisir une série, cette application a été pensée autour d'un seul principe : **zéro friction pendant l'entraînement**.

---

## 🎯 Fonctionnalités principales

### 1. Interface pensée pour la salle (Utilisation à une main)
- **Navigation au pouce & ouverture intelligente** : Barre d'onglets fixe en bas de l'écran permettant de basculer instantanément entre les 4 séances (`PUSH`, `PULL`, `LEGS`, `UPPER`) et l'onglet `⚙️ SYSTÈME`, avec reprise automatique sur la séance en cours ou la suivante dans la rotation.
- **Saisie directe fluide** : Champs `KG` et `REPS` optimisés pour le pavé numérique mobile sans perte de focus, avec écriture SQLite ciblée et *debounce*.
- **Variantes intégrées (`Principal`, `V1`, `V2`)** : Bascule instantanée entre machines/exercices équivalents si un poste est occupé, avec mémoire indépendante de charges, notes et historique par variante.
- **Ordre biomécanique sécurisé (`↑` / `↓` / `🔒`)** : Les exercices d'ancrage restent verrouillés en position optimale tandis que les exercices d'un même groupe biomécanique peuvent être réorganisés à la volée.
- **Suivi de séance en direct** : Progression des séries validées, jauge d'avancement et durée écoulée depuis le début de la séance.
- **Mode « Screen » (Vue condensée 1 écran)** : Condense toute la séance, les variantes et les performances du jour sur un seul écran sans défilement.

### 2. Surcharge progressive, échauffement & poulies Basic-Fit
- **Calculateur d'échauffement intelligent (`🔥 Chauffe`)** : Adapte le protocole de chauffe selon la position de l'exercice et lance directement les temps de repos courts.
- **Coach de Double Progression automatique (1 tap)** : Analyse les performances archivées par rapport à la fourchette cible, indique l'objectif du jour (`Monter la charge` ou `Garder la charge & viser +1 rep`) et permet de l'appliquer en 1 tap aux séries non validées.
- **Validation tout-en-un `✓`** : Marque la série validée, auto-complète les champs vides si besoin (depuis la série précédente ou l'historique) et démarre automatiquement le chronomètre de repos calibré.
- **Conversion poulie `1:1 | 2:1`** : Supporte les poulies démultipliées (tours Basic-Fit / Matrix) avec conversion automatique `×2` / `÷2` et arrondi à `0.5 kg`.
- **Notes de réglages & Historique multi-dates** : Mémorisation par machine (cran de siège, hauteur poulie) et archivage daté consultable/copiable/supprimable.

### 3. Chronomètre de repos natif & Samsung Now Bar
- **Pilule chronomètre flottante** : Toujours accessible au-dessus de la barre de navigation.
- **Service natif Android (`RestTimerService`)** : `ForegroundService` (`specialUse`) + `AlarmManager` avec **Live Updates / Samsung Now Bar (One UI 8+, Android 16)** et contrôles directs (`Pause / Reprendre`, `Arrêter`) synchronisés avec l'interface.
- **Maintien de l'écran actif** : Option `FLAG_KEEP_SCREEN_ON` activable depuis la barre supérieure pour éviter la mise en veille entre les séries.

### 4. Partage Story 9:16 & Portabilité JSON
- **Générateur de fiche PNG HD (`1080×1920`)** : Rendu natif Canvas Android (`StoryCardRenderer`) avec aperçu et partage vers les autres applications.
- **Persistance locale Room v2 + DataStore & Auto-backup SAF** : Sauvegarde 100 % locale sans réseau ni compte, export/import `.json` rétrocompatible `v5`/`v6`/`v7` (`BackupMigrator`), auto-sauvegarde silencieuse configurable vers un dossier SAF après chaque séance, plus tableau de bord d'activité (calendrier 28j, streak, tonnage, durée moyenne et volume hebdomadaire réel sur 7 jours).

---

## 🗂️ Architecture du Projet

Architecture Gradle multi-modules **Clean Architecture** :

```text
/
├── domain/                         # Module Kotlin JVM pur (zéro dépendance Android)
│   └── src/main/kotlin/com/basicfit/pplu/domain/
│       ├── program/PpluProgram.kt  # Programme PPLU v7 (4 séances, variantes, volume, règles)
│       ├── model/                  # Modèles programme, suivi et calculs
│       └── logic/                  # ProgressionEngine, WarmupCalculator, PulleyCalculator,
│                                   # SetValidationEngine, BackupMigrator (v5 -> v6 -> v7)
├── app/                            # Application Android Jetpack Compose Material 3
│   ├── pplu-debug.keystore         # Clé de signature constante pour MAJ sans perte de données
│   └── src/main/kotlin/com/basicfit/pplu/
│       ├── MainActivity.kt         # Point d'entrée Edge-to-Edge & navigation
│       ├── PpluApplication.kt      # Conteneur DI manuel (Room, DataStore, Timer)
│       ├── data/                   # Room DB/DAO/Entities, Mapper, Preferences, Repository
│       ├── platform/               # RestTimerService, RestTimerController, StoryCardRenderer, FileTransfer
│       └── ui/                     # Écrans Compose (workout/, system/, story/, components/, theme/)
├── gradle/libs.versions.toml       # Catalogue centralisé des versions (AGP, Kotlin, Compose, Room)
└── .github/workflows/
    └── build-android.yml           # CI/CD : tests unitaires + build APK Release + GitHub Release
```

---

## 🛠️ Compilation locale & Tests

Prérequis : **JDK 17+** (ex. JBR d'Android Studio) et **Android SDK** (`compileSdk 36`, `minSdk 26`, `targetSdk 36`).

```powershell
# Exécuter tous les tests unitaires (:domain + Room/Robolectric :app)
.\gradlew.bat :domain:test :app:testDebugUnitTest --no-daemon

# Compiler l'APK Debug ou Release
.\gradlew.bat :app:assembleDebug --no-daemon
.\gradlew.bat :app:assembleRelease --no-daemon
```

---

## 📲 Téléchargement et Installation

1. Rendez-vous dans la section [**Releases**](https://github.com/pierre-mcd38/PPLU-Basicfit/releases/latest) du dépôt GitHub (ou utilisez **Obtainium** pointé sur ce dépôt pour les mises à jour automatiques).
2. Téléchargez le fichier **`pplu-native-v3.0.X.apk`** sur votre smartphone Android.
3. Installez l'APK (`com.basicfit.pplu.kt`) : l'application fonctionne immédiatement et 100 % hors-ligne.
