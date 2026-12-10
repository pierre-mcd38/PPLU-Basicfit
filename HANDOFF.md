# HANDOFF — PPLU Basic-Fit

Dernière mise à jour : 2026-12-09 (`HEAD` : `12550d7`)

## 1. Architecture actuelle

- **Web (`www/`, Vanilla JS ES6 Modules + HTML5 + CSS3, 100 % hors-ligne)** :
  - `www/index.html`, `www/manifest.json`, `www/css/{variables,layout,components}.css`
  - `www/js/app.js` : initialisation, resynchronisation `IndexedDB` + auto-backup `Documents`, vérif MAJ silencieuse (`2s` après boot).
  - `www/js/data/program.js` : programme PPLU 4 jours (`PUSH`, `PULL`, `LEGS`, `UPPER`), 3 variantes/exo (`Principal`, `V1`, `V2`), `VOLUME_DATA`, `BIOMECHANICS_RULES`.
  - `www/js/store/storage.js` : persistance hybride `localStorage` (`pplu_tracker_v4_db`) + `IndexedDB` (`pplu_native_idb`) + auto-backup `Documents/PPLU-BasicFit/pplu-autobackup.json`, migration `v5 → v6 → v7`, import/export `.json` & `.html`.
  - `www/js/features/workout.js` : suivi 3 séries, validation `✓` + auto-chrono, coach Double Progression, propagation `S1`, calculateur `🔥 Chauffe`, stats séance/durée, sélecteur poulie `1:1 | 2:1` avec conversion `×2`/`÷2` (arrondi `0.5 kg`).
  - `www/js/features/timer.js` : pilule flottante, Wake Lock API, fallback Web Audio, synchro bidirectionnelle avec le plugin natif `RestTimer`.
  - `www/js/features/shareCard.js` : génération Canvas PNG 9:16 (`1080×1920`) + partage natif Capacitor.
  - `www/js/features/updater.js` : détection dernière Release GitHub (`v2.0.X`) et déclenchement installation APK.
  - `www/js/ui/render.js` : rendu DOM, délégation d'événements globale, bandeau MAJ, onglet `⚙️ SYSTÈME`.
- **Android natif (`android/`, Capacitor 6, `com.basicfit.pplu`, `compileSdk`/`targetSdk` 36, `minSdk` 23, `androidx.core:1.17.0`, AGP `8.9.1`, Gradle `8.11.1`)** :
  - `RestTimerService.java` + `RestTimerPlugin.java` : `ForegroundService` (`specialUse`) + `AlarmManager`, Live Updates / Samsung Now Bar (`ProgressStyle`, `setRequestPromotedOngoing(true)`, `setShortCriticalText`), 2 actions (`Pause`/`Reprendre`, `Arrêter`).
  - `AppUpdaterPlugin.java` : téléchargement APK vers `cacheDir/pplu-update.apk` + ouverture installeur via `FileProvider`.
  - `MainActivity.java` : enregistrement plugins + gestion Edge-to-Edge (`WindowCompat` / `WindowInsetsCompat`).
  - `android/app/pplu-debug.keystore` : signature debug fixe (`versionCode = max(2, GITHUB_RUN_NUMBER + 1)`).
- **CI/CD (`.github/workflows/build-apk.yml`)** :
  - Sur `push` (`main`/`master`) ou `workflow_dispatch` : Node 20 + JDK 17 → `npx cap sync android` → `./gradlew assembleDebug` → upload Artifact `PPLU-BasicFit-APK` + GitHub Release `v2.0.${{ github.run_number }}` (`make_latest: true`).

---

## 2. Ce qui fonctionne déjà

- Programme complet PPLU 4 jours (`v7` : PUSH 6, PULL 6, LEGS 7 avec RDL guidé + Adducteurs, UPPER 7 avec Bayesian Curl + Overhead Triceps poulie), 3 séries effectives/exo, 6–12 reps, repos 2–3 min, amplitude complète & hypertrophie optimale.
- Saisie directe mobile (clavier numérique conservé), `✓` validation + auto-complétion + auto-chrono, `⚡ Pré-remplir`, `🔥 Chauffe`, Double Progression, réorganisation `↑`/`↓`, Mode Screen 1 écran, fiches PNG 9:16.
- Conversion poulie `1:1 | 2:1` sur toutes les variantes à poulie/câble (placeholders, pré-remplissage, chauffe, Double Progression, historique, Screen Mode, fiche 9:16).
- Double persistance + auto-backup `Documents/PPLU-BasicFit/pplu-autobackup.json` + import/export JSON & ancien HTML.
- Timer natif Android (`RestTimerService`) + Now Bar One UI 8/9 + alerte fin `00:00` compatible Spotify (`USAGE_NOTIFICATION`).
- Auto-Updater In-App (`AppUpdaterPlugin` + `updater.js`) et signature APK permanente permettant la mise à jour par-dessus l'app sans perte de données.

---

## 3. Décisions techniques prises

- **Vanilla JS ES6 + CSS3 modulaire sans framework/bundler** : démarrage instantané en WebView Android, zéro étape de build JS, maintenance simple.
- **Capacitor 6 + plugins Java locaux** (`RestTimerPlugin`, `AppUpdaterPlugin`) plutôt que réécriture 100 % Kotlin : garde le socle web léger tout en accédant aux APIs système Android 16+.
- **3 séries effectives max (`numSets: 3`) et ≤ 12 reps** : suppression du *junk volume* et récupération optimisée ; grille uniforme 3 colonnes.
- **Now Bar / Live Updates (`NotificationCompat.ProgressStyle`)** : pas de `RemoteViews` ni `setColorized(true)` (interdits par Android 16/17 pour la promotion). Refresh toutes les `1s` via `sTickRunnable` pour garder la jauge à jour, avec `setShortCriticalText(MM:SS)`, `setContentTitle("Temps de repos")` et `setContentText(MM:SS)`.
- **Poulies `1:1` / `2:1` avec arrondi à `0.5 kg`** : tolère l'écart métrique/livres des tours Matrix Basic-Fit (`24.8 kg ≈ 50 kg`).
- **Keystore commité (`pplu-debug.keystore`) + Releases `v2.0.<run_number>`** : permet les MAJ in-app en 1 clic sans désinstallation ni perte de `localStorage`/`IndexedDB`.

---

## 4. Bugs en cours / Points d'attention

- **Validation visuelle Now Bar (`12550d7`) en attente de test téléphone** : le correctif supprimant le doublon de timer sur la Now Bar fermée (`setContentTitle` passé à `"Temps de repos"` au lieu de `MM:SS`) vient d'être poussé ; à vérifier sur le Galaxy S25 après mise à jour.
- **Now Bar sur APK sideloadé (One UI 8/9)** : Samsung exige toujours d'activer *« Notifications en direct pour toutes les applis »* dans les Options de développement (whitelist constructeur non contournable hors Play Store/partenariat Samsung).
- **Scoped Storage après désinstallation** : un nouvel APK réinstallé après désinstallation ne peut pas lire silencieusement un `pplu-autobackup.json` créé par une installation précédente (import manuel en 1 clic via `📥 Importer .JSON`).
- **Compilation locale** : seul Java 8 (`java.exe`) est présent sur le poste Windows ; les builds APK s'exécutent uniquement sur GitHub Actions (JDK 17).
- **Auto-Updater In-App** : vérification au boot + au retour au premier plan / reconnexion réseau (cooldown 6 h), reprise auto après autorisation *« Sources inconnues »*, gestion du téléchargement en arrière-plan sous Android 14–16 via notification cliquable, nettoyage auto du cache APK.

---

## 5. Prochaines étapes exactes

1. **Vérifier le build GitHub Actions** du commit `12550d7` dans l'onglet Actions (`v2.0.<run_number>`).
2. **Tester l'Auto-Updater In-App sur le Galaxy S25** : ouvrir l'app avec réseau → accepter la MAJ depuis le bandeau → autoriser une fois *« Installer des applis inconnues »* → confirmer *« Mettre à jour »*.
3. **Valider sur la Now Bar fermée** qu'un seul timer `MM:SS` apparaît en gros avec `Temps de repos` dessous, et vérifier `Pause` / `Arrêter` + conservation des données.
4. *(Optionnel, backlog)* : détection temps réel des records (`🏆 PR`), mini-courbe d'évolution SVG dans `📜 Historique`, mode Deload.
