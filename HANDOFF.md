# HANDOFF — PPLU Basic-Fit

Dernière mise à jour : 2026-12-10

## 1. Architecture actuelle

L'application est **100 % native Kotlin + Jetpack Compose (Material 3)**, organisée directement à la racine du dépôt en deux modules Gradle :

- **Module `:domain` (`domain/`, Kotlin JVM pur)** :
  - `domain/program/PpluProgram.kt` : programme PPLU Hypertrophie `v7` sur 4 séances (`PUSH`, `PULL`, `LEGS`, `UPPER`), 3 variantes/exercice (`Principal`, `V1`, `V2`), `volumeData`, `biomechanicsRules`, verrouillage d'ancres et swaps restreints aux groupes biomécaniques (`orderGroup`).
  - `domain/model/` : `ProgramModels.kt`, `TrackingModels.kt`, `WorkoutCalculations.kt`.
  - `domain/logic/` :
    - `ProgressionEngine.kt` : coach Double Progression.
    - `WarmupCalculator.kt` : calcul des séries d'échauffement.
    - `PulleyCalculator.kt` : conversion ratio poulie `1:1 | 2:1` avec arrondi `0.5 kg`.
    - `SetValidationEngine.kt` : normalisation des séries, auto-complétion, application directe de l'objectif coach (`applyProgressionTarget`), validation et journalisation des séances archivées (`WorkoutSessionLog`).
    - `WorkoutAnalyticsEngine.kt` : suggestion de la séance au lancement, streak hebdomadaire, calendrier 28 jours, tonnage et volume réel sur 7 jours.
    - `BackupMigrator.kt` : extraction JSON (y compris depuis anciens exports HTML), migrations `v5 → v6 → v7` et conservation/déduplication des `sessionLogs`.
- **Module `:app` (`app/`, Android `com.basicfit.pplu.kt`, `compileSdk`/`targetSdk` 36, `minSdk` 26, AGP `8.9.1`, Kotlin `2.1.10`, Gradle `8.11.1`)** :
  - `PpluApplication.kt` + `MainActivity.kt` : conteneur de dépendances (`AppContainer`), thème sombre Obsidian, Edge-to-Edge, ouverture intelligente sur la séance active/suivante et navigation principale.
  - `data/` : persistance Room v2 (`PpluDatabase` avec `exportSchema = true` et `MIGRATION_1_2`, `PpluDao` avec requêtes ciblées, `PpluEntities` incluant `workout_session_log`), `BackupRoomMapper`, `UserPreferencesStore` (DataStore Preferences + réglages auto-sauvegarde SAF), `WorkoutRepository`.
  - `platform/timer/` : `RestTimerService` (`ForegroundService` `specialUse` + `AlarmManager`, Live Updates / Samsung Now Bar, actions `Pause`/`Reprendre`/`Arrêter`), `RestTimerController`, `NotificationPermissions`.
  - `platform/share/` : `StoryCardRenderer` (PNG 9:16 `1080×1920`), `AndroidFileTransfer` (`FileProvider` + partage/export/import) et `AutoBackupManager` (sauvegarde automatique silencieuse SAF après archivage).
  - `ui/` :
    - `workout/` : `WorkoutScreen`, `WorkoutViewModel` (avec debounce 250 ms et flush avant actions critiques), `CondensedScreenMode`.
    - `components/` : `ExerciseCard` (bandeau coach cliquable pour appliquer l'objectif), `ExerciseCardInputs` (champs séries/notes protégés par focus/tags), `FloatingTimerBar`, `HistoryBottomSheet`, `WarmupBottomSheet`.
    - `story/` : `StoryPreviewBottomSheet`.
    - `system/` : `SystemScreen`, `SystemViewModel` (tableau de bord Activité & Régularité 28j, volume réel 7j vs cible, journal des séances, auto-sauvegarde SAF, export/import JSON).
    - `theme/` : `Color`, `Theme`, `Type`.
- **Signature & CI/CD (`.github/workflows/build-android.yml`)** :
  - Keystore conservé dans `app/pplu-debug.keystore` (avec override optionnel via secrets `PPLU_KEYSTORE_BASE64` / `PPLU_STORE_*`).
  - `versionCode = maxOf(300, 300 + ciRunNumber)`, `versionName = "3.0.$ciRunNumber"`.
  - Sur `push` (`main`/`master`) ou `workflow_dispatch` : JDK 17 → `./gradlew :domain:test :app:testDebugUnitTest` → `./gradlew :app:assembleRelease` → Artifact `PPLU-Native-APK` + GitHub Release `v3.0.${{ github.run_number }}` (`pplu-native-v3.0.${{ github.run_number }}.apk`, `make_latest: true`, compatible Obtainium).
- **Qualité (`.sonarcloud.properties` & `sonar-project.properties`)** :
  - Projet SonarCloud `pierre-mcd38_PPLU-Basicfit` avec exclusion CPD sur `domain/src/main/kotlin/com/basicfit/pplu/domain/program/PpluProgram.kt`.

---

## 2. Décisions techniques clés

- **Consolidation sur un seul socle Kotlin** : l'ancienne application Web/Capacitor (`www/`, `android/`, `capacitor.config.json`, `package.json`, `build-apk.yml`) a été définitivement supprimée et le projet Kotlin remonté à la racine.
- **Compatibilité continue des MAJ Android** : `applicationId` (`com.basicfit.pplu.kt`), `app/pplu-debug.keystore` et le schéma de release `v3.0.<run>` sont inchangés pour préserver les mises à jour Obtainium sans perte de données.
- **Compilation locale Windows** : le `java` global du `PATH` étant Java 8, définir `JAVA_HOME` vers le JBR d'Android Studio (`C:\Program Files\Android\Android Studio\jbr`, JDK 21) et `ANDROID_HOME` vers `%LOCALAPPDATA%\Android\Sdk` pour exécuter `./gradlew.bat`.

---

## 3. Points d'attention

- **Now Bar sur APK sideloadé (One UI 8+)** : Samsung peut exiger d'activer *« Notifications en direct pour toutes les applis »* dans les Options de développement pour la promotion sur écran verrouillé/Now Bar.
- **Données sauvegardées** : les sauvegardes JSON exportées depuis les anciennes versions `v5` et `v6` restent importables et migrées automatiquement vers `v7` via `BackupMigrator`.
