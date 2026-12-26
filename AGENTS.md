# AGENTS.md — Règles & Contexte du Projet PPLU Basic-Fit

Ce fichier est lu automatiquement par Antigravity au début de chaque conversation dans ce dépôt.

---

## 1. Préférences de communication et de travail

- **Langue & style** : répondre en français, de manière concise et orientée résultat (peu de jargon technique, sauf demande explicite).
- **Format des plans pour l'utilisateur** : décrire uniquement les changements concrets et fonctionnels (ex. « ajouter un graphique », « rendre l'objectif cliquable »), **sans citer de noms de fichiers, classes, modules ni jargon technique**, sauf demande explicite.
- **Validation avant action & Git** : toujours proposer un plan concret et attendre le feu vert de l'utilisateur avant d'agir ; dès que l'utilisateur valide le plan ou la modification, exécuter, vérifier (tests et compilation) et pousser directement sur Git dans la foulée sans redemander confirmation (sauf instruction contraire).
- **Tests & vérification systématiques** : toujours lancer les tests et vérifier que le projet compile proprement avant de conclure ou de pousser sur Git.
- **Maintien à jour du `README.md`** : à chaque changement fonctionnel ou d'architecture notable, mettre à jour `README.md` proprement — actualiser ce qui change et ajouter ce qui manque, tout en restant concis et sans surcharger le document.
- **Versionnement SemVer (`ppluVersionName` dans `gradle.properties`)** : avant tout push modifiant l'application (`app/`, `domain/`, build ou comportement utilisateur) destiné à être publié, incrémenter `ppluVersionName` au format `MAJEUR.MINEUR.CORRECTIF` (et annoncer la nouvelle version dans le plan) :
  - **`+0.0.1` (`PATCH`)** : correctif de bug, ajustement visuel mineur ou optimisation.
  - **`+0.1.0` (`MINOR`)** : nouvelle fonctionnalité ou évolution visible pour l'utilisateur.
  - **`+1.0.0` (`MAJOR`)** : uniquement sur demande explicite de l'utilisateur.
  - Ne **pas** incrémenter pour de la documentation seule (`README.md`, `AGENTS.md`), des fixes CI/tests sans impact utilisateur ou des lots intermédiaires non terminés (la CI ne publie une Release GitHub que si le tag `v<ppluVersionName>` n'existe pas encore).
- **Sobriété & optimisation tokens IA** : ne jamais alourdir l'application (pas de dépendances inutiles ni de sur-abstraction) et garder des fichiers courts (cible `150–350` lignes, une responsabilité claire) pour minimiser les tokens consommés par Antigravity.
- **Alimentation continue des règles** : lorsque l'utilisateur formule une nouvelle préférence, contrainte produit ou règle durable pour ce projet, l'ajouter directement dans ce fichier `AGENTS.md` pour qu'elle s'applique aux prochaines conversations.

---

## 2. Règles produit (PPLU Basic-Fit)

- **Philosophie « Zéro friction » & Design minimaliste** : application Android 100 % native (Kotlin + Jetpack Compose Material 3), 100 % hors-ligne, sans compte ni abonnement. Privilégier des interfaces épurées sans boutons, réglages ni textes superflus (notamment sur les notifications et écrans rapides).
- **Design & UX (règle 60-30-10, test des yeux plissés & ergonomie mobile)** : suivre la règle `60-30-10` (60 % fond sombre neutre Obsidian, 30 % surfaces/textes neutres, 10 % violet phare en accent principal) et le *test des yeux plissés* : **un seul point focal violet par écran** réservé exclusivement à l'action principale à toucher (ex. coche `✓` de la série active, *Terminer & Archiver*, *Play/Pause*, *Enregistrer*, *Partager*, *Appliquer*). Garder navigation, onglets, barres de progression, sélecteurs et séries validées en nuances neutres `60-30`. Utiliser les couleurs sémantiques (succès, alerte, danger, info) de façon strictement ponctuelle (badge `PR`, bandeau `Deload` actif, erreur de saisie, confirmation de suppression) — jamais de gros blocs colorés permanents. Appliquer les normes UX mobiles actuelles (usage à une main, zones tactiles `>= 48 dp`, contrastes lisibles, sobriété).
- **Boutons `-` / `+` de saisie des séries** : incrément fixe de `±1 kg` sur le poids partout (poulies comprises) et `±1` sur les répétitions, pour une saisie simple et universelle malgré les paliers irréguliers des machines Basic-Fit (le conseil du coach et le calculateur de disques conservent leurs paliers standards).
- **Notification chrono / Écran verrouillé / Samsung Now Bar** : garder un affichage minimaliste et épuré (uniquement `Pause/Reprendre` et `Arrêter`). Ne **pas** ajouter de bouton `+15s` ni de texte indiquant l'exercice suivant sur la notification (les réglages rapides restent dans l'app).
- **Données & Mises à jour Obtainium** :
  - Conserver 100 % de rétrocompatibilité avec les sauvegardes JSON `v5`, `v6`, `v7`, `v8` et `v9` (les anciennes sauvegardes sans champ programme s'ouvrent par défaut en `PPL + U`).
  - Utiliser des migrations Room explicites avec `exportSchema = true` (jamais de `fallbackToDestructiveMigration`), et préserver `applicationId`, schéma de version et keystore.
- **Architecture multi-programmes extensible (N séances)** : ne jamais figer le nombre de séances ou menus à 4 (onglets de navigation, ratios `/4` des widgets, packs Story, rotation de séance) ; tout doit s'adapter dynamiquement au nombre de séances du programme actif (3, 4, 5 ou plus).

---

## 3. Contexte technique & Build

- **Modules** : `:domain` (Kotlin JVM pur) et `:app` (Android `com.basicfit.pplu.kt`, `compileSdk`/`targetSdk` 36, `minSdk` 26, AGP `8.13.2`, Kotlin `2.2.21`, Gradle `8.13`).

### Carte rapide d'architecture

| Domaine | Emplacement & fichiers clés |
|---|---|
| Programmes & catalogue | `domain/.../program/` : `PpluProgram` (façade), `PpluPush/Pull/Legs/UpperWorkout`, `UlulWorkoutsA/B`, `PpluProgramRules`, `PpluCatalogQueries` |
| Modèles & règles métier | `domain/.../model/` (`ProgramModels`, `TrackingModels` v9, `WorkoutCalculations`) · `domain/.../logic/` (`ProgressionEngine`, `WarmupCalculator`, `PulleyCalculator`, `PlateCalculator`, `SetValidationEngine`, `SessionArchiveEngine`, `PersonalRecordsEngine`, `WorkoutAnalyticsEngine`, `ExercisePerformanceMerger`, `MetricFormatters`) |
| Sauvegarde JSON & SAF | `domain/.../logic/` (`BackupMigrator`, `BackupSchemaMigrations` v5→v9, `BackupSnapshotMerger`) · `app/.../platform/share/` (`AndroidFileTransfer`, `AutoBackupManager`) |
| Persistance locale | `app/.../data/` : `local/PpluDatabase` (Room v5 + `PpluDatabaseMigration4To5`), `WorkoutConfigDao`/`SessionLogDao`/`ExerciseDataDao`, `PpluLocalStore`, `entities/PpluEntities`, `mapper/BackupRoomMapper`, `prefs/UserPreferencesStore`, `repository/WorkoutRepository` (schémas dans `app/schemas/`) |
| Chrono natif & Now Bar | `app/.../platform/timer/` : `RestTimerStateMachine`, `RestTimerCoordinator`, `RestTimerService`, `RestTimerController`, `RestTimerNotifications`, `TimerAlertPlayer`, `NotificationPermissions` |
| Widgets, Raccourcis, Health, Story | `app/.../platform/` : `widget/` (`PpluExpressWidget`, `PpluStreakWidget`, `WidgetState`, `WidgetPresentation`, `WidgetUpdater`, `WidgetCompact/ExpandedLayouts`, `WidgetVisualTokens`), `shortcut/AppShortcutUpdater`, `health/HealthConnectManager`, `share/` (`StoryCardRenderer`, `WorkoutStoryRenderer`, `PostSessionRecapRenderer`) |
| Navigation & coquille | `app/.../MainActivity.kt` · `app/.../ui/navigation/` (`PpluAppRoot`, `AppChromeBars`, `AppNavigationState`) |
| Écran Séance & composants | `app/.../ui/workout/` (`WorkoutViewModel`, `WorkoutExerciseEditor`, `WorkoutPresentation`, `WorkoutScreen`, `WorkoutHeroSection`, `CondensedScreenMode`, `WorkoutDialogsAndSheets`) · `app/.../ui/components/` (`ExerciseCard*`, `FloatingTimerBar`, `History*`, `Plate*`, `WarmupBottomSheet`, `ToolsPresentation`) |
| Écran Système & Story UI | `app/.../ui/system/` (`SystemViewModel`, `SystemPresentation`, `SystemScreen`, `SystemActivitySection/Calendar`, `SystemWeeklyTrendSection`, `SystemVolumeAndBioSections`, `SystemProgramSection`, `SystemTimerSettingsSection`, `SystemBackupSection`, `SystemHealthAndResetSections`, `SystemModalHost`, `PersonalRecordsBottomSheet`, `SessionDetailBottomSheet`) · `app/.../ui/story/` (`RecapStoryBottomSheet`, `StoryPreviewBottomSheet`, `StoryPresentation`) |
| Thème 60-30-10 & stabilité | `app/.../ui/theme/` (`Color.kt` `ObsidianColors`/`PlateColors`, `Theme.kt`, `Type.kt`) · `app/compose-stability.conf` |

- **CI/CD & Signature (`.github/workflows/build-android.yml`)** :
  - Signature Release exclusivement via secrets GitHub (`PPLU_KEYSTORE_BASE64`, `PPLU_STORE_PASSWORD`, `PPLU_KEY_ALIAS`, `PPLU_KEY_PASSWORD`) avec `PPLU_REQUIRE_RELEASE_SIGNING=true` en CI, ou fichier local `keystore.properties` ignoré par Git (aucun mot de passe ni keystore versionné).
  - `versionCode = maxOf(300, 300 + ciRunNumber)`, `versionName` lu depuis `ppluVersionName` dans `gradle.properties` (format SemVer strict `MAJEUR.MINEUR.CORRECTIF`), GitHub Release `v<ppluVersionName>` / `pplu-native-v<ppluVersionName>.apk` compatible Obtainium (`generate_release_notes: true`), publiée uniquement si le tag `v<ppluVersionName>` n'existe pas encore.
  - Timeouts tests configurés (3 min `:domain`, 5 min `:app` ; `Timeout.seconds(30)` sur les tests ViewModel).
- **Compilation & tests sous Windows** :
  - Le `java` global du `PATH` étant Java 8, définir `$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"` avant Gradle :
  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
  .\gradlew.bat :domain:test :app:testDebugUnitTest :domain:jacocoTestReport :app:jacocoDebugUnitTestReport :app:lintDebug :domain:detekt :app:detekt :app:assembleRelease --no-daemon
  ```
- **Points d'attention** :
  - **Versions plafonnées (AGP 8.x / SDK 36 / Detekt 1.x)** : la montée vers AGP 9.x / `compileSdk 37` (ainsi que `core-ktx 1.19+`, `lifecycle 2.11+` et `compose-bom 2026.08+`, qui exigent `minCompileSdk = 37` et `minAndroidGradlePluginVersion = 9.1.0`) est volontairement différée tant que Detekt 2.x n'est pas stable et que la CI reste en JDK 17 / SDK 36.
  - **Qualité** : Detekt strict **sans baseline** (`config/detekt/detekt.yml`) + Android Lint (`UnusedResources`, `UnusedIds`, `UnusedNamespace`, `DuplicateIds` en erreur) + JaCoCo envoyés à SonarCloud (`pierre-mcd38_PPLU-Basicfit` si `SONAR_TOKEN` est défini), `sonar.cpd.exclusions` sur `domain/.../program/**`.
  - **Now Bar sur APK sideloadé (One UI 8+)** : Samsung peut exiger d'activer *« Notifications en direct pour toutes les applis »* dans les Options de développement.
