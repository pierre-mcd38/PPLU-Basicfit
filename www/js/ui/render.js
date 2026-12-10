/* =========================================================================
   RENDU DOM & GESTION DES ÉVÉNEMENTS — INTERFACE MOBILE-FIRST PPLU
   ========================================================================= */

import { WORKOUTS, VOLUME_DATA, BIOMECHANICS_RULES } from "../data/program.js";
import {
    getDB,
    saveDatabase,
    shareOrDownloadJSON,
    importDatabaseFromJSONString,
    handleJSONFileInput,
    copyBackupToClipboard,
    isCapacitorNative,
    getAutoBackupPath
} from "../store/storage.js";
import {
    hapticTap,
    toggleWakeLock,
    startRestTimer,
    adjustRestTimer,
    toggleTimerPlayPause,
    resetRestTimer,
    getNativeNotificationStatus,
    requestNativeNotificationPermission,
    openNativePromotedSettings
} from "../features/timer.js";
import {
    getVarIdx,
    setVariant,
    getWorkoutOrder,
    isCustomOrder,
    isExerciseOrderLocked,
    canMoveExerciseOrder,
    moveExerciseOrder,
    resetWorkoutOrder,
    getRecord,
    formatSetsSummary,
    formatConvertedSetsSummary,
    hasAnySetData,
    isPulleyVariant,
    getPulleyRatio,
    getLastPulleyRatio,
    setPulleyRatio,
    convertPulleyWeight,
    getProgressionAdvice,
    getScreenModePerfString,
    handleSetInput,
    toggleSetDone,
    handleNoteInput,
    prefillFromLastSession,
    clearCurrentExerciseSets,
    isHistoryDrawerOpen,
    toggleHistoryDrawer,
    isWarmupDrawerOpen,
    toggleWarmupDrawer,
    getWarmupPlan,
    getWorkoutSessionStats,
    getArchivePreview,
    resetSessionTimer,
    restoreHistoryEntry,
    deleteHistoryEntry,
    archiveWorkoutSession,
    toggleScreenMode
} from "../features/workout.js";
import {
    getCurrentStoryIdx,
    openStoryModal,
    closeStoryModal,
    selectStoryTab,
    shareCurrentStoryPNG,
    downloadSinglePNG,
    downloadAllPNGs
} from "../features/shareCard.js";
import {
    getUpdateState,
    dismissUpdateBanner,
    checkForAppUpdate,
    startInAppUpdate
} from "../features/updater.js";

let activeTab = 0;
let toastTimeout = null;
let pendingConfirmCallback = null;

export function getActiveTab() {
    return activeTab;
}

export function renderUpdateBanner() {
    const slot = document.getElementById("update-banner-slot");
    if (!slot) return;
    const st = getUpdateState();
    if (!st.available || st.dismissed) {
        slot.innerHTML = "";
        return;
    }

    const btnLabel = st.downloading
        ? `⏳ ${st.progress}%`
        : st.pendingBackgroundInstall
            ? `📦 Installer maintenant`
            : `⬇️ Mettre à jour`;

    slot.innerHTML = `
        <div class="update-banner">
            <div class="update-banner-info">
                🚀 Nouvelle version <strong>v${escapeHTML(st.latestVersion)}</strong> prête
                <span style="color:var(--text-muted); font-weight:700;">(actuelle : v${escapeHTML(st.currentVersion)})</span>
            </div>
            <div class="update-banner-actions">
                <button type="button" data-action="install-app-update" class="btn-update-install" ${st.downloading ? "disabled" : ""}>${btnLabel}</button>
                <button type="button" data-action="dismiss-update-banner" class="btn-update-close" aria-label="Masquer">✕</button>
            </div>
        </div>
    `;
}

export function showToast(msg) {
    const t = document.getElementById("toast");
    const msgEl = document.getElementById("toast-message");
    if (!t || !msgEl) return;
    msgEl.textContent = msg;
    t.classList.add("visible");
    clearTimeout(toastTimeout);
    toastTimeout = setTimeout(() => {
        t.classList.remove("visible");
    }, 2400);
}

export function switchTab(idx) {
    if (activeTab !== idx) {
        hapticTap(10);
        activeTab = idx;
        window.scrollTo({ top: 0, behavior: "smooth" });
        render();
    }
}

function iLabel(vIdx) {
    return vIdx === 0 ? "Principal" : `V${vIdx}`;
}

function escapeHTML(str) {
    if (str === null || str === undefined) return "";
    return String(str)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;")
        .replace(/'/g, "&#39;");
}

function openConfirmModal({ title, message, confirmLabel = "Confirmer", danger = false, onConfirm }) {
    hapticTap(8);
    pendingConfirmCallback = typeof onConfirm === "function" ? onConfirm : null;
    const modal = document.getElementById("confirmModal");
    const titleEl = document.getElementById("confirmModalTitle");
    const msgEl = document.getElementById("confirmModalMessage");
    const okBtn = document.getElementById("confirmModalOkBtn");
    if (titleEl) titleEl.textContent = title || "Confirmation";
    if (msgEl) msgEl.textContent = message || "";
    if (okBtn) {
        okBtn.textContent = confirmLabel;
        if (danger) {
            okBtn.className = "btn-top-action";
            okBtn.style.cssText = "padding:0 14px; background-color:var(--danger); border-color:var(--danger); color:#ffffff; font-weight:900;";
        } else {
            okBtn.className = "btn-top-action archive";
            okBtn.style.cssText = "padding:0 14px;";
        }
    }
    if (modal) modal.classList.remove("hidden");
}

function closeConfirmModal() {
    pendingConfirmCallback = null;
    const modal = document.getElementById("confirmModal");
    if (modal) modal.classList.add("hidden");
}

async function refreshSystemNotifStatusUI() {
    const statusBox = document.getElementById("native-notif-status");
    const permBtn = document.getElementById("btn-request-notif-perm");
    const settingsBtn = document.getElementById("btn-open-promoted-settings");
    if (!statusBox) return;

    const status = await getNativeNotificationStatus();
    if (!status.available) {
        statusBox.innerHTML = `<span style="padding:3px 8px; border-radius:999px; background:var(--surface2); color:var(--text-muted); border:1px solid var(--border);">🌐 Mode navigateur Web (Android natif requis pour la Now Bar)</span>`;
        if (permBtn) permBtn.classList.add("hidden");
        if (settingsBtn) settingsBtn.classList.add("hidden");
        return;
    }

    const notifBadge = status.notificationsEnabled
        ? `<span style="padding:3px 9px; border-radius:999px; background:rgba(16,185,129,0.15); color:#34d399; border:1px solid rgba(16,185,129,0.4);">✅ Notifications autorisées</span>`
        : `<span style="padding:3px 9px; border-radius:999px; background:rgba(239,68,68,0.15); color:#fca5a5; border:1px solid rgba(239,68,68,0.4);">⚠️ Notifications désactivées</span>`;

    let promotedBadge = "";
    if (status.sdkInt >= 36) {
        promotedBadge = status.canPostPromoted
            ? `<span style="padding:3px 9px; border-radius:999px; background:rgba(16,185,129,0.15); color:#34d399; border:1px solid rgba(16,185,129,0.4);">✅ Now Bar / Live Updates actif</span>`
            : `<span style="padding:3px 9px; border-radius:999px; background:rgba(251,191,36,0.15); color:#fcd34d; border:1px solid rgba(251,191,36,0.4);">⚙️ Now Bar à activer dans Samsung</span>`;
    } else {
        promotedBadge = `<span style="padding:3px 9px; border-radius:999px; background:rgba(56,189,248,0.14); color:#7dd3fc; border:1px solid rgba(56,189,248,0.36);">🔔 Notification écran verrouillé active</span>`;
    }

    statusBox.innerHTML = `${notifBadge}${promotedBadge}`;

    if (permBtn) {
        permBtn.classList.toggle("hidden", status.notificationsEnabled);
    }
    if (settingsBtn) {
        settingsBtn.classList.remove("hidden");
    }
}

/* =========================================================================
   MODALE DE RESTAURATION PRESSE-PAPIERS (COLLER CODE JSON)
   ========================================================================= */
export function openPasteModal() {
    hapticTap(8);
    const modal = document.getElementById("pasteModal");
    const ta = document.getElementById("pasteTextarea");
    if (ta) ta.value = "";
    if (modal) modal.classList.remove("hidden");
    if (ta) setTimeout(() => ta.focus(), 80);
}

export function closePasteModal() {
    const modal = document.getElementById("pasteModal");
    if (modal) modal.classList.add("hidden");
}

export function confirmPasteRestore() {
    const ta = document.getElementById("pasteTextarea");
    const raw = ta ? ta.value : "";
    const ok = importDatabaseFromJSONString(raw, () => render(), showToast);
    if (ok) {
        closePasteModal();
    }
}

export function triggerJSONImport() {
    hapticTap(8);
    const inp = document.getElementById("json-file-input");
    if (inp) inp.click();
}

/* =========================================================================
   EXPORT DE FICHIERS DE CONFIGURATION (.ZIP / CONFIGS)
   ========================================================================= */
function getConfigFileContent(type) {
    if (type === "package.json") {
        return JSON.stringify(
            {
                name: "pplu-basicfit-app",
                version: "2.0.0",
                description: "Application Android PPLU Basic-Fit Hypertrophie & Tracker (Architecture Modulaire)",
                scripts: {
                    "cap:init": "npx cap add android",
                    "cap:sync": "npx cap sync android",
                    "cap:open": "npx cap open android"
                },
                dependencies: {
                    "@capacitor/android": "^6.0.0",
                    "@capacitor/cli": "^6.0.0",
                    "@capacitor/core": "^6.0.0",
                    "@capacitor/filesystem": "^6.0.0",
                    "@capacitor/share": "^6.0.0"
                }
            },
            null,
            2
        );
    } else if (type === "capacitor.config.json") {
        return JSON.stringify(
            {
                appId: "com.basicfit.pplu",
                appName: "PPLU Basic-Fit",
                webDir: "www",
                backgroundColor: "#0b0d11",
                android: {
                    allowMixedContent: true
                }
            },
            null,
            2
        );
    } else if (type === "build-apk.yml") {
        return [
            "name: Build Android APK",
            "",
            "on:",
            "  push:",
            "    branches: [ main, master ]",
            "  workflow_dispatch:",
            "",
            "permissions:",
            "  contents: write",
            "",
            "jobs:",
            "  build:",
            "    runs-on: ubuntu-latest",
            "",
            "    steps:",
            "      - name: Checkout repository",
            "        uses: actions/checkout@v4",
            "",
            "      - name: Setup Node.js v20",
            "        uses: actions/setup-node@v4",
            "        with:",
            "          node-version: 20",
            "",
            "      - name: Setup Java JDK 17",
            "        uses: actions/setup-java@v4",
            "        with:",
            "          distribution: 'temurin'",
            "          java-version: 17",
            "",
            "      - name: Install dependencies & Sync Capacitor Android",
            "        run: |",
            "          npm install",
            "          if [ ! -d \"android\" ]; then",
            "            npx cap add android",
            "          fi",
            "          npx cap sync android",
            "",
            "      - name: Ensure AndroidManifest permissions (WAKE_LOCK & VIBRATE)",
            "        run: |",
            "          MANIFEST=\"android/app/src/main/AndroidManifest.xml\"",
            "          if [ -f \"$MANIFEST\" ]; then",
            "            grep -q \"android.permission.WAKE_LOCK\" \"$MANIFEST\" || sed -i 's|<application|    <uses-permission android:name=\"android.permission.WAKE_LOCK\" />\\n    <application|' \"$MANIFEST\"",
            "            grep -q \"android.permission.VIBRATE\" \"$MANIFEST\" || sed -i 's|<application|    <uses-permission android:name=\"android.permission.VIBRATE\" />\\n    <application|' \"$MANIFEST\"",
            "          fi",
            "",
            "      - name: Configure signing keystore from secrets (if provided)",
            "        env:",
            "          PPLU_KEYSTORE_BASE64: ${{ secrets.PPLU_KEYSTORE_BASE64 }}",
            "          PPLU_STORE_PASSWORD: ${{ secrets.PPLU_STORE_PASSWORD }}",
            "          PPLU_KEY_ALIAS: ${{ secrets.PPLU_KEY_ALIAS }}",
            "          PPLU_KEY_PASSWORD: ${{ secrets.PPLU_KEY_PASSWORD }}",
            "        run: |",
            "          if [ -n \"$PPLU_KEYSTORE_BASE64\" ]; then",
            "            if [ -z \"$PPLU_STORE_PASSWORD\" ] || [ -z \"$PPLU_KEY_ALIAS\" ] || [ -z \"$PPLU_KEY_PASSWORD\" ]; then",
            "              echo \"❌ Secrets de signature incomplets\"",
            "              exit 1",
            "            fi",
            "            printf '%s' \"$PPLU_KEYSTORE_BASE64\" | base64 --decode > /tmp/pplu-release.keystore",
            "            echo \"PPLU_KEYSTORE_PATH=/tmp/pplu-release.keystore\" >> \"$GITHUB_ENV\"",
            "            echo \"PPLU_STORE_PASSWORD=$PPLU_STORE_PASSWORD\" >> \"$GITHUB_ENV\"",
            "            echo \"PPLU_KEY_ALIAS=$PPLU_KEY_ALIAS\" >> \"$GITHUB_ENV\"",
            "            echo \"PPLU_KEY_PASSWORD=$PPLU_KEY_PASSWORD\" >> \"$GITHUB_ENV\"",
            "          fi",
            "",
            "      - name: Compile Debug APK with Gradle",
            "        run: |",
            "          cd android",
            "          chmod +x gradlew",
            "          ./gradlew assembleDebug",
            "",
            "      - name: Upload APK to GitHub Actions Artifacts",
            "        uses: actions/upload-artifact@v4",
            "        with:",
            "          name: PPLU-BasicFit-APK",
            "          path: android/app/build/outputs/apk/debug/app-debug.apk",
            "          if-no-files-found: error",
            "",
            "      - name: Publish Ready-to-Install APK to GitHub Releases",
            "        if: github.event_name == 'push' || github.event_name == 'workflow_dispatch'",
            "        uses: softprops/action-gh-release@v2",
            "        with:",
            "          tag_name: v2.0.${{ github.run_number }}",
            "          name: \"📱 PPLU Basic-Fit v2.0.${{ github.run_number }}\"",
            "          make_latest: true",
            "          files: android/app/build/outputs/apk/debug/app-debug.apk",
            "          prerelease: false"
        ].join("\n");
    }
    return "";
}

export async function downloadConfigFile(type) {
    const content = getConfigFileContent(type);
    if (!content) return;

    const capPlugins = window.Capacitor?.Plugins;
    if (isCapacitorNative() && capPlugins?.Filesystem && capPlugins?.Share) {
        try {
            const writeRes = await capPlugins.Filesystem.writeFile({
                path: type,
                data: content,
                directory: "CACHE",
                encoding: "utf8"
            });
            await capPlugins.Share.share({
                title: `Fichier ${type}`,
                url: writeRes.uri,
                files: [writeRes.uri],
                dialogTitle: `Partager ${type}`
            });
            showToast(`📤 ${type} prêt à partager !`);
            return;
        } catch (err) {
            if (err && /cancel/i.test(String(err.message || err))) return;
        }
    }

    const blob = new Blob([content], { type: "text/plain;charset=utf-8" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = type;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 1500);
    showToast(`📥 ${type} téléchargé !`);
}

function createZipBlob(files) {
    const crcTable = new Uint32Array(256);
    for (let n = 0; n < 256; n++) {
        let c = n;
        for (let k = 0; k < 8; k++) {
            c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
        }
        crcTable[n] = c >>> 0;
    }
    function crc32(bytes) {
        let crc = 0xffffffff;
        for (let i = 0; i < bytes.length; i++) {
            crc = (crc >>> 8) ^ crcTable[(crc ^ bytes[i]) & 0xff];
        }
        return (crc ^ 0xffffffff) >>> 0;
    }

    const encoder = new TextEncoder();
    const localParts = [];
    const centralParts = [];
    let offset = 0;

    files.forEach(f => {
        const nameBytes = encoder.encode(f.name);
        const dataBytes = encoder.encode(f.content);
        const crc = crc32(dataBytes);
        const size = dataBytes.length;

        const localHeader = new Uint8Array(30 + nameBytes.length);
        const lv = new DataView(localHeader.buffer);
        lv.setUint32(0, 0x04034b50, true);
        lv.setUint16(4, 20, true);
        lv.setUint16(6, 0x0800, true);
        lv.setUint16(8, 0, true);
        lv.setUint16(10, 0, true);
        lv.setUint16(12, 0, true);
        lv.setUint32(14, crc, true);
        lv.setUint32(18, size, true);
        lv.setUint32(22, size, true);
        lv.setUint16(26, nameBytes.length, true);
        lv.setUint16(28, 0, true);
        localHeader.set(nameBytes, 30);

        const centralHeader = new Uint8Array(46 + nameBytes.length);
        const cv = new DataView(centralHeader.buffer);
        cv.setUint32(0, 0x02014b50, true);
        cv.setUint16(4, 20, true);
        cv.setUint16(6, 20, true);
        cv.setUint16(8, 0x0800, true);
        cv.setUint16(10, 0, true);
        cv.setUint16(12, 0, true);
        cv.setUint16(14, 0, true);
        cv.setUint32(16, crc, true);
        cv.setUint32(20, size, true);
        cv.setUint32(24, size, true);
        cv.setUint16(28, nameBytes.length, true);
        cv.setUint16(30, 0, true);
        cv.setUint16(32, 0, true);
        cv.setUint16(34, 0, true);
        cv.setUint16(36, 0, true);
        cv.setUint32(38, 0, true);
        cv.setUint32(42, offset, true);
        centralHeader.set(nameBytes, 46);

        localParts.push(localHeader, dataBytes);
        centralParts.push(centralHeader);
        offset += localHeader.length + size;
    });

    let centralSize = 0;
    centralParts.forEach(p => {
        centralSize += p.length;
    });

    const eocd = new Uint8Array(22);
    const ev = new DataView(eocd.buffer);
    ev.setUint32(0, 0x06054b50, true);
    ev.setUint16(4, 0, true);
    ev.setUint16(6, 0, true);
    ev.setUint16(8, files.length, true);
    ev.setUint16(10, files.length, true);
    ev.setUint32(12, centralSize, true);
    ev.setUint32(16, offset, true);
    ev.setUint16(20, 0, true);

    return new Blob([...localParts, ...centralParts, eocd], { type: "application/zip" });
}

function uint8ToBase64(bytes) {
    let binary = "";
    const len = bytes.byteLength;
    for (let i = 0; i < len; i++) {
        binary += String.fromCharCode(bytes[i]);
    }
    return btoa(binary);
}

export async function downloadProjectZip() {
    saveDatabase(true);
    const db = getDB();
    const dateTag = new Date().toISOString().slice(0, 10);
    const zipFileName = `pplu-basicfit-backup-${dateTag}.zip`;

    const files = [
        { name: `pplu-performances-${dateTag}.json`, content: JSON.stringify(db, null, 2) },
        { name: "package.json", content: getConfigFileContent("package.json") },
        { name: "capacitor.config.json", content: getConfigFileContent("capacitor.config.json") },
        { name: ".github/workflows/build-apk.yml", content: getConfigFileContent("build-apk.yml") }
    ];
    const zipBlob = createZipBlob(files);

    const capPlugins = window.Capacitor?.Plugins;
    if (isCapacitorNative() && capPlugins?.Filesystem && capPlugins?.Share) {
        try {
            const arrayBuf = await zipBlob.arrayBuffer();
            const base64Zip = uint8ToBase64(new Uint8Array(arrayBuf));
            const writeRes = await capPlugins.Filesystem.writeFile({
                path: zipFileName,
                data: base64Zip,
                directory: "CACHE"
            });
            await capPlugins.Share.share({
                title: "Archive ZIP PPLU Basic-Fit",
                text: `Archive complète PPLU (${dateTag})`,
                url: writeRes.uri,
                files: [writeRes.uri],
                dialogTitle: "Partager l'archive .ZIP"
            });
            showToast("📦 Archive .ZIP prête à partager !");
            return;
        } catch (err) {
            if (err && /cancel/i.test(String(err.message || err))) return;
        }
    }

    const url = URL.createObjectURL(zipBlob);
    const a = document.createElement("a");
    a.href = url;
    a.download = zipFileName;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 1500);
    showToast("📦 Archive .ZIP téléchargée !");
}

/* =========================================================================
   FONCTION PRINCIPALE DE RENDU DOM
   ========================================================================= */
export function render() {
    // 1. Mise à jour du Header Compact
    const headerTitle = document.getElementById("header-screen-title");
    if (headerTitle) {
        if (activeTab < 4) {
            const w = WORKOUTS[activeTab];
            headerTitle.textContent = `${activeTab + 1}. ${w.shortTab}`;
        } else {
            headerTitle.textContent = "⚙️ SYSTÈME";
        }
    }

    // 2. Mise à jour de la Barre de Navigation Basse
    const bottomNav = document.getElementById("bottomNav");
    if (bottomNav) {
        bottomNav.innerHTML = `
            <div class="bottom-nav-grid">
                ${WORKOUTS.map(
                    (w, i) => `
                    <button data-action="switch-tab" data-tab="${i}" class="nav-item ${activeTab === i ? "active" : ""}">
                        <span class="nav-icon">${w.icon}</span>
                        <span class="nav-lbl">${i + 1}. ${w.shortTab}</span>
                        <span class="nav-sub">${w.subTab}</span>
                    </button>
                `
                ).join("")}
                <button data-action="switch-tab" data-tab="4" class="nav-item ${activeTab === 4 ? "active" : ""}">
                    <span class="nav-icon">⚙️</span>
                    <span class="nav-lbl">SYSTÈME</span>
                    <span class="nav-sub">JSON & Sauv.</span>
                </button>
            </div>
        `;
    }

    const mainEl = document.getElementById("mainContent");
    if (!mainEl) return;

    // 3. ÉCRAN 5 : SYSTÈME, SAUVEGARDE JSON, VOLUME & RÈGLES BIOMÉCANIQUES
    if (activeTab === 4) {
        mainEl.innerHTML = `
            <div class="sys-grid">
                <!-- CARTE 1 : SAUVEGARDE HYBRIDE & PARTAGE NATIF ANDROID -->
                <div class="sys-card">
                    <div style="display:flex; align-items:center; justify-content:space-between; flex-wrap:wrap; gap:6px;">
                        <h3 style="font-size:14px; font-weight:900; color:var(--accent);">💾 Sauvegarde & Transfert Android</h3>
                        <span style="font-size:10px; font-weight:800; padding:2px 8px; border-radius:99px; background:rgba(16,185,129,0.15); color:#34d399;">LocalStorage + IDB + Documents</span>
                    </div>
                    <p style="font-size:11.5px; color:var(--text-muted);">
                        Vos performances sont doublement sauvegardées hors-ligne en temps réel dans l'app, avec une copie automatique dans <code style="color:#7dd3fc;">${escapeHTML(getAutoBackupPath())}</code> (survit même à une désinstallation).
                    </p>

                    <div class="sys-block">
                        <div style="font-size:12px; font-weight:800; color:#7dd3fc; margin-bottom:4px;">1. Base de Données (.JSON) & Partage Natif Android</div>
                        <p style="font-size:11px; color:var(--text-muted); margin-bottom:8px;">Partagez votre sauvegarde vers Google Drive / Fichiers (via Capacitor Share) ou importez-la en 1 clic.</p>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:6px;">
                            <button data-action="export-json" class="btn-block sky">📤 Exporter / Partager</button>
                            <button data-action="import-json" class="btn-block emerald">📥 Importer .JSON</button>
                        </div>
                    </div>

                    <div class="sys-block">
                        <div style="font-size:12px; font-weight:800; color:#fcd34d; margin-bottom:4px;">2. Presse-papiers Rapide (Copier / Coller)</div>
                        <div style="display:grid; grid-template-columns:1fr 1fr; gap:6px; margin-top:6px;">
                            <button data-action="copy-backup" class="btn-block">📋 Copier Code</button>
                            <button data-action="open-paste-modal" class="btn-block">📥 Coller Code</button>
                        </div>
                    </div>

                    <div class="sys-block">
                        <div style="font-size:12px; font-weight:800; color:#fde68a; margin-bottom:4px;">3. Archive Complète (.ZIP)</div>
                        <p style="font-size:11px; color:var(--text-muted); margin-bottom:8px;">Génère une archive .ZIP contenant votre base JSON et les fichiers de configuration Capacitor/GitHub.</p>
                        <button data-action="download-zip" class="btn-block amber">📦 Exporter l'Archive .ZIP</button>
                    </div>

                    <div class="sys-block">
                        <div style="display:flex; align-items:center; justify-content:space-between; gap:6px; margin-bottom:6px;">
                            <div style="font-size:12px; font-weight:800; color:#34d399;">🔔 Chrono Notification &amp; Samsung Now Bar</div>
                        </div>
                        <p style="font-size:11px; color:var(--text-muted); margin-bottom:8px;">
                            Affiche le compte à rebours temps réel sur l'écran verrouillé et dans la Now Bar (One UI 8 / Android 16) avec Pause et Arrêter.
                        </p>
                        <div id="native-notif-status" style="display:flex; flex-wrap:wrap; gap:6px; margin-bottom:8px; font-size:11px; font-weight:800;">
                            <span style="padding:3px 8px; border-radius:999px; background:var(--surface2); color:var(--text-muted); border:1px solid var(--border);">⏳ Vérification Android...</span>
                        </div>
                        <div id="native-notif-actions" style="display:grid; grid-template-columns:1fr; gap:6px;">
                            <button data-action="request-notif-perm" id="btn-request-notif-perm" class="btn-block emerald hidden">🔔 Autoriser les Notifications</button>
                            <button data-action="open-promoted-settings" id="btn-open-promoted-settings" class="btn-block sky">⚙️ Réglages Now Bar / Live Updates</button>
                        </div>
                    </div>

                    <div class="sys-block">
                        ${(() => {
                            const up = getUpdateState();
                            const verTxt = up.currentVersion ? `v${up.currentVersion}` : (isCapacitorNative() ? "APK Android" : "Navigateur Web");
                            const statusMsg = up.downloading
                                ? `⏳ Téléchargement en cours : ${up.progress}%`
                                : up.available
                                    ? `🚀 Nouvelle version v${escapeHTML(up.latestVersion)} disponible !`
                                    : up.error
                                        ? `⚠️ Vérification échouée (${escapeHTML(up.error)})`
                                        : up.checked && !up.webOnly
                                            ? "✅ Vous avez la dernière version"
                                            : "Vérifie les nouvelles versions publiées sur GitHub Releases.";
                            const statusColor = up.available ? "#34d399" : (up.error ? "#fca5a5" : "var(--text-muted)");
                            const statusWeight = up.available || up.error ? "800" : "400";
                            const installBtnLabel = up.downloading
                                ? `⏳ ${up.progress}%`
                                : up.pendingBackgroundInstall
                                    ? "📦 APK prêt à installer"
                                    : `⬇️ Installer v${escapeHTML(up.latestVersion)}`;
                            return `
                                <div style="display:flex; align-items:center; justify-content:space-between; gap:6px; margin-bottom:4px;">
                                    <div style="font-size:12px; font-weight:800; color:#fdba74;">🚀 Mises à jour de l'application</div>
                                    <span style="font-size:10px; font-weight:800; padding:2px 7px; border-radius:99px; background:var(--surface2); color:#e5e7eb; border:1px solid var(--border);">${escapeHTML(verTxt)}</span>
                                </div>
                                <p style="font-size:11px; color:${statusColor}; margin-bottom:8px; font-weight:${statusWeight};">${statusMsg}</p>
                                <div style="display:grid; grid-template-columns:${up.available ? "1fr 1fr" : "1fr"}; gap:6px;">
                                    <button data-action="check-app-update" class="btn-block" ${up.checking || up.downloading ? "disabled" : ""}>
                                        ${up.checking ? "⏳ Vérification..." : "🔍 Vérifier MAJ"}
                                    </button>
                                    ${up.available ? `
                                        <button data-action="install-app-update" class="btn-block emerald" ${up.downloading ? "disabled" : ""}>
                                            ${installBtnLabel}
                                        </button>
                                    ` : ""}
                                </div>
                            `;
                        })()}
                    </div>
                </div>

                <!-- CARTE 2 : VOLUME HEBDOMADAIRE & RÈGLES BIOMÉCANIQUES -->
                <div class="sys-card">
                    <h3 style="font-size:14px; font-weight:900; color:var(--accent);">📈 Volume Hebdomadaire Scientifique</h3>
                    <div style="display:flex; flex-direction:column; gap:9px;">
                        ${VOLUME_DATA.map(
                            v => `
                            <div>
                                <div style="display:flex; justify-content:space-between; font-size:11.5px;">
                                    <strong style="color:#e5e7eb;">${v.muscle}</strong>
                                    <span style="color:var(--accent); font-family:var(--font-mono); font-weight:800;">${v.sets} séries (${v.target})</span>
                                </div>
                                <div class="vol-bar-bg">
                                    <div class="vol-bar-fill" style="width:${Math.min(100, (v.sets / 16) * 100)}%"></div>
                                </div>
                            </div>
                        `
                        ).join("")}
                    </div>

                    <div class="sys-block" style="margin-top:4px;">
                        <div style="font-size:11px; font-weight:900; color:#34d399; text-transform:uppercase; margin-bottom:6px;">🎯 Principes d'Hypertrophie &amp; Exécution</div>
                        <ul style="list-style:none; display:flex; flex-direction:column; gap:5px; font-size:11.5px; color:#cbd5e1;">
                            ${BIOMECHANICS_RULES.map(
                                r => `
                                <li style="padding-left:8px; border-left:2px solid var(--safe);">
                                    <strong>${r.title} :</strong> ${r.desc}
                                </li>
                            `
                            ).join("")}
                        </ul>
                    </div>
                </div>

                <!-- CARTE 3 : FICHIERS INDIVIDUELS CAPACITOR + GITHUB ACTIONS -->
                <div class="sys-card" style="grid-column: 1 / -1;">
                    <div>
                        <h3 style="font-size:14px; font-weight:900; color:#7dd3fc;">🛠️ Fichiers de configuration individuels (Capacitor & CI/CD)</h3>
                        <p style="font-size:11.5px; color:var(--text-muted);">
                            Exportez ou partagez chaque fichier de configuration séparément si besoin :
                        </p>
                    </div>
                    <div style="display:grid; grid-template-columns:repeat(auto-fit, minmax(200px, 1fr)); gap:8px;">
                        <button data-action="download-config" data-file="package.json" class="btn-block">📄 1. package.json</button>
                        <button data-action="download-config" data-file="capacitor.config.json" class="btn-block">⚙️ 2. capacitor.config.json</button>
                        <button data-action="download-config" data-file="build-apk.yml" class="btn-block sky">🚀 3. .github/workflows/build-apk.yml</button>
                    </div>
                </div>
            </div>
        `;
        refreshSystemNotifStatusUI().catch(() => {});
        return;
    }

    // 4. ÉCRANS SÉANCES (PUSH, PULL, LEGS, UPPER)
    const w = WORKOUTS[activeTab];
    const order = getWorkoutOrder(activeTab);
    const hasCustomOrd = isCustomOrder(activeTab);
    const sessionStats = getWorkoutSessionStats(activeTab);

    mainEl.innerHTML = `
        <!-- SOUS-EN-TÊTE SÉANCE AVEC BOUTON VALIDER & ARCHIVER + PROGRESSION EN DIRECT -->
        <div class="workout-subheader">
            <div>
                <h1 class="workout-subheader-title">${w.title}</h1>
                <p class="workout-subheader-sub">${w.subtitle}</p>
            </div>
            <div style="display:flex; align-items:center; gap:6px; flex-wrap:wrap;" class="hide-on-screen">
                ${
                    hasCustomOrd
                        ? `
                    <button data-action="reset-order" data-widx="${activeTab}" class="btn-reset-order">
                        ↺ Ordre initial
                    </button>
                `
                        : ""
                }
                <button data-action="archive-session" data-widx="${activeTab}" class="btn-top-action archive" style="padding:0 12px; height:32px;">
                    ✅ Valider & Archiver
                </button>
            </div>

            <!-- BARRE DE PROGRESSION DE LA SÉANCE & DURÉE ÉCOULÉE -->
            <div class="session-progress-bar-wrap">
                <div class="session-stats-row">
                    <span id="session-progress-lbl" class="session-progress-lbl">
                        📊 ${sessionStats.doneSets} / ${sessionStats.totalSets} séries (${sessionStats.pct} %)
                    </span>
                    <span id="session-duration-pill" class="session-duration-pill" style="display:${sessionStats.elapsedMin !== null ? "inline-flex" : "none"};">
                        <span class="dur-txt">⏱️ ${sessionStats.elapsedMin || 1} min</span>
                        <button type="button" data-action="reset-session-timer" data-widx="${activeTab}" style="color:#94a3b8; font-size:10px; font-weight:900; padding-left:3px;" title="Réinitialiser la durée">↺</button>
                    </span>
                </div>
                <div class="session-progress-track">
                    <div id="session-progress-fill" class="session-progress-fill" style="width:${sessionStats.pct}%;"></div>
                </div>
            </div>
        </div>

        <!-- PILE DES CARTES EXERCICES -->
        <div class="exercises-stack">
            ${order
                .map((origIdx, posIdx) => {
                    const ex = w.exercises[origIdx];
                    const vIdx = getVarIdx(activeTab, origIdx);
                    const curVar = ex.variants[vIdx];
                    const rec = getRecord(activeTab, origIdx, vIdx);
                    const isPulley = isPulleyVariant(activeTab, origIdx, vIdx);
                    const curRatio = isPulley ? getPulleyRatio(activeTab, origIdx, vIdx) : 1;
                    const lastRatio = isPulley ? getLastPulleyRatio(activeTab, origIdx, vIdx) : 1;
                    const isConverted = isPulley && curRatio !== lastRatio;
                    const lastSummary = formatSetsSummary(rec.lastSets);
                    const convertedSummary = isConverted
                        ? formatConvertedSetsSummary(rec.lastSets, lastRatio, curRatio)
                        : lastSummary;
                    const progAdvice = getProgressionAdvice(activeTab, origIdx, vIdx);
                    const hasCurData = hasAnySetData(rec.currentSets);
                    const screenPerfStr = getScreenModePerfString(activeTab, origIdx, vIdx);
                    const isHistoryOpen = isHistoryDrawerOpen(activeTab, origIdx, vIdx);
                    const isWarmupOpen = isWarmupDrawerOpen(activeTab, origIdx, vIdx);
                    const warmupPlan = isWarmupOpen ? getWarmupPlan(activeTab, origIdx, vIdx, posIdx) : null;
                    const isLocked = isExerciseOrderLocked(activeTab, origIdx);
                    const canMoveUp = !isLocked && canMoveExerciseOrder(activeTab, posIdx, -1);
                    const canMoveDown = !isLocked && canMoveExerciseOrder(activeTab, posIdx, 1);

                    return `
                    <article class="card-ex">
                        <!-- EN-TÊTE EXERCICE -->
                        <div class="card-top">
                            <div class="ex-identity">
                                <span class="ex-badge-num">${posIdx + 1}</span>
                                <h2 class="ex-title">${escapeHTML(curVar.name)}</h2>
                                <span class="ex-muscle-pill">${escapeHTML(ex.muscle)}</span>
                            </div>

                            <div class="card-actions-right">
                                ${
                                    isLocked
                                        ? `<span class="order-lock-badge hide-on-screen" title="Ordre verrouillé (priorité biomécanique)" aria-label="Ordre verrouillé">🔒</span>`
                                        : `
                                <div class="swap-group hide-on-screen">
                                    <button data-action="move-order" data-widx="${activeTab}" data-pos="${posIdx}" data-dir="-1" class="btn-swap" ${canMoveUp ? "" : "disabled"} title="Monter">↑</button>
                                    <button data-action="move-order" data-widx="${activeTab}" data-pos="${posIdx}" data-dir="1" class="btn-swap" ${canMoveDown ? "" : "disabled"} title="Descendre">↓</button>
                                </div>
                                `
                                }
                                <div class="seg-variants">
                                    ${ex.variants
                                        .map(
                                            (_, i) => `
                                        <button data-action="set-variant" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${i}" class="btn-seg ${i === vIdx ? "active" : ""}">
                                            ${i === 0 ? "Principal" : "V" + i}
                                        </button>
                                    `
                                        )
                                        .join("")}
                                </div>
                            </div>
                        </div>

                        <!-- SPECS : SÉRIES / RIR / REPOS CLIQUABLE / CHAUFFE -->
                        <div class="specs-bar">
                            <span class="spec-sets">${ex.sets}</span>
                            <span class="spec-rir">${ex.rir}</span>
                            <button data-action="start-timer" data-secs="${ex.restSec}" class="spec-rest-btn">
                                ⏱️ Repos ${ex.rest}
                            </button>
                            <button data-action="toggle-warmup" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" class="spec-warmup-btn hide-on-screen ${isWarmupOpen ? "active" : ""}">
                                🔥 Chauffe
                            </button>
                            ${
                                isPulley
                                    ? `
                                <div class="pulley-toggle hide-on-screen" title="Type de poulie utilisé aujourd'hui : Simple (1:1) ou Double (2:1)">
                                    <span class="pulley-lbl">Poulie</span>
                                    <button type="button" data-action="set-pulley" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" data-ratio="1" class="btn-pulley ${curRatio === 1 ? "active" : ""}">1:1</button>
                                    <button type="button" data-action="set-pulley" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" data-ratio="2" class="btn-pulley ${curRatio === 2 ? "active" : ""}">2:1</button>
                                </div>
                            `
                                    : ""
                            }
                        </div>

                        <!-- ENCADRÉ BLEU : PRISE EXACTE -->
                        <div class="grip-callout">
                            ✋ Prise : <strong>${escapeHTML(curVar.grip)}</strong>
                        </div>

                        ${
                            isWarmupOpen && warmupPlan
                                ? `
                        <!-- PANNEAU CHAUFFE INTELLIGENT -->
                        <div class="hide-on-screen warmup-panel">
                            <div style="display:flex; align-items:center; justify-content:space-between; gap:6px;">
                                <strong style="font-size:11.5px; color:#fcd34d;">${warmupPlan.title}</strong>
                            </div>
                            <div style="font-size:11px; color:var(--text-muted);">${warmupPlan.subtitle}</div>
                            ${warmupPlan.steps
                                .map(
                                    st => `
                                <div class="warmup-row">
                                    <div>
                                        <span style="font-size:11px; font-weight:900; color:var(--amber);">${st.badge} :</span>
                                        <strong style="font-size:12px; color:#ffffff; font-family:var(--font-mono); margin-left:4px;">${st.load}</strong>
                                        <div style="font-size:10.5px; color:var(--text-muted);">${st.desc}</div>
                                    </div>
                                    <button data-action="start-timer" data-secs="${st.restSec}" class="spec-rest-btn">
                                        ${st.restLabel}
                                    </button>
                                </div>
                            `
                                )
                                .join("")}
                        </div>
                        `
                                : ""
                        }

                        <!-- BLOC DE SUIVI DES CHARGES (MASQUÉ EN MODE SCREEN) -->
                        <div class="hide-on-screen perf-panel">
                            <div class="perf-header">
                                <div class="perf-ref">
                                    ${
                                        lastSummary
                                            ? `🎯 <span style="color:var(--text-muted);">Dernière (${escapeHTML(rec.lastDate || "Arch.")}${isPulley ? ` • <span class="pulley-tag">${lastRatio}:1</span>` : ""}) :</span> <span class="perf-ref-mono">${escapeHTML(lastSummary)}</span>${
                                                isConverted
                                                    ? ` <span style="color:#34d399; font-weight:800;">🔄 Équiv. ${curRatio}:1 : ${escapeHTML(convertedSummary)}</span>`
                                                    : ""
                                            }`
                                            : `🎯 <span style="color:var(--text-dim);">Aucune séance archivée (${iLabel(vIdx)})</span>`
                                    }
                                </div>
                                <div class="perf-QuickBtns">
                                    ${
                                        lastSummary
                                            ? `<button data-action="prefill-sets" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" class="chip-btn amber">⚡ Pré-remplir</button>`
                                            : ""
                                    }
                                    ${
                                        rec.history && rec.history.length > 0
                                            ? `<button data-action="toggle-history" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" class="chip-btn sky">📜 Historique (${rec.history.length})</button>`
                                            : ""
                                    }
                                    ${
                                        hasCurData
                                            ? `<button data-action="clear-sets" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" class="chip-btn danger">🗑️ Vider</button>`
                                            : ""
                                    }
                                </div>
                            </div>

                            ${
                                progAdvice
                                    ? `<div class="prog-banner ${progAdvice.type}">${progAdvice.text}</div>`
                                    : ""
                            }

                            <!-- GRILLE DES 3 SÉRIES EFFECTIVES -->
                            <div class="sets-grid">
                                ${Array.from({ length: ex.numSets })
                                    .map((_, sIdx) => {
                                        const curSet = rec.currentSets[sIdx] || { kg: "", reps: "", done: false };
                                        const lastSet = rec.lastSets[sIdx] || { kg: "", reps: "" };
                                        const dispLastKg = isPulley
                                            ? convertPulleyWeight(lastSet.kg, lastRatio, curRatio)
                                            : lastSet.kg;
                                        const setConverted = isConverted && Boolean(lastSet.kg);
                                        const s1Kg = sIdx > 0 ? String(rec.currentSets[0]?.kg || "").trim() : "";
                                        const kgPh = s1Kg ? s1Kg : dispLastKg ? `${dispLastKg}` : "kg";
                                        const repsPh = lastSet.reps ? `${lastSet.reps}` : "reps";
                                        const isDone = Boolean(curSet.done);
                                        return `
                                        <div class="set-box ${isDone ? "done" : ""}">
                                            <div class="set-box-top">
                                                <span>S${sIdx + 1}</span>
                                                ${dispLastKg || lastSet.reps ? `<span class="set-last-hint">${setConverted ? "≈" : ""}${escapeHTML(dispLastKg || 0)}×${escapeHTML(lastSet.reps || 0)}</span>` : ""}
                                                <button
                                                    type="button"
                                                    data-action="toggle-set-done"
                                                    data-widx="${activeTab}"
                                                    data-orig="${origIdx}"
                                                    data-vidx="${vIdx}"
                                                    data-sidx="${sIdx}"
                                                    class="btn-set-check ${isDone ? "done" : ""}"
                                                    title="Valider la série S${sIdx + 1} et lancer le repos (${escapeHTML(ex.rest)})"
                                                >✓</button>
                                            </div>
                                            <div class="set-pair">
                                                <div>
                                                    <input
                                                        id="inp-kg-${activeTab}-${origIdx}-${sIdx}"
                                                        type="text"
                                                        inputmode="decimal"
                                                        value="${escapeHTML(curSet.kg)}"
                                                        placeholder="${escapeHTML(kgPh)}"
                                                        data-input="set-metric"
                                                        data-widx="${activeTab}"
                                                        data-orig="${origIdx}"
                                                        data-vidx="${vIdx}"
                                                        data-sidx="${sIdx}"
                                                        data-field="kg"
                                                        class="inp-metric"
                                                    />
                                                    <span class="inp-lbl">KG</span>
                                                </div>
                                                <div>
                                                    <input
                                                        id="inp-reps-${activeTab}-${origIdx}-${sIdx}"
                                                        type="text"
                                                        inputmode="decimal"
                                                        value="${escapeHTML(curSet.reps)}"
                                                        placeholder="${escapeHTML(repsPh)}"
                                                        data-input="set-metric"
                                                        data-widx="${activeTab}"
                                                        data-orig="${origIdx}"
                                                        data-vidx="${vIdx}"
                                                        data-sidx="${sIdx}"
                                                        data-field="reps"
                                                        class="inp-metric reps"
                                                    />
                                                    <span class="inp-lbl">REPS</span>
                                                </div>
                                            </div>
                                        </div>
                                        `;
                                    })
                                    .join("")}
                            </div>

                            <!-- CHAMP RÉGLAGES MACHINE / NOTE -->
                            <div class="note-bar">
                                <span class="note-bar-lbl">📝 Réglages machine / Note :</span>
                                <input
                                    type="text"
                                    value="${escapeHTML(rec.note)}"
                                    placeholder="Siège cran 4, poulie hauteur 3..."
                                    data-input="exercise-note"
                                    data-widx="${activeTab}"
                                    data-orig="${origIdx}"
                                    data-vidx="${vIdx}"
                                    class="inp-note"
                                />
                            </div>

                            <!-- TIROIR HISTORIQUE MULTI-DATES -->
                            ${
                                isHistoryOpen && rec.history.length > 0
                                    ? `
                                <div class="history-list">
                                    <div style="font-weight:800; color:#7dd3fc;">📜 Historique (${escapeHTML(curVar.name)}) :</div>
                                    ${rec.history
                                        .map(
                                            (h, hIdx) => `
                                        <div class="history-row">
                                            <div>
                                                <strong style="color:var(--amber); font-family:var(--font-mono);">${escapeHTML(h.date)}</strong>${isPulley ? ` <span class="pulley-tag">${h.pulleyRatio === 2 ? "2:1" : "1:1"}</span>` : ""} :
                                                <span style="color:#e2e8f0; font-family:var(--font-mono);">${escapeHTML(formatSetsSummary(h.sets))}</span>
                                            </div>
                                            <div style="display:flex; gap:4px;">
                                                <button data-action="restore-history" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" data-hidx="${hIdx}" class="chip-btn amber">Copier</button>
                                                <button data-action="delete-history" data-widx="${activeTab}" data-orig="${origIdx}" data-vidx="${vIdx}" data-hidx="${hIdx}" class="chip-btn danger">✕</button>
                                            </div>
                                        </div>
                                    `
                                        )
                                        .join("")}
                                </div>
                            `
                                    : ""
                            }
                        </div>

                        <!-- BANDEAU MODE SCREEN (1 SEUL ÉCRAN) -->
                        <div class="show-on-screen screen-perf-banner">
                            <div id="sc-summary-${activeTab}-${origIdx}">${escapeHTML(screenPerfStr)}</div>
                            <div id="sc-note-${activeTab}-${origIdx}" style="color:#7dd3fc; font-size:10.5px; display:${rec.note && rec.note.trim() ? "block" : "none"};">
                                ${rec.note && rec.note.trim() ? `📝 Réglage : ${escapeHTML(rec.note.trim())}` : ""}
                            </div>
                        </div>

                        <!-- CONSIGNE BIOMÉCANIQUE -->
                        <div class="hide-on-screen bio-callout">
                            ${escapeHTML(curVar.bio || ex.bio)}
                        </div>
                    </article>
                    `;
                })
                .join("")}
        </div>

        <!-- BOUTON DE FIN DE SÉANCE EN BAS DU FLUX -->
        <div class="hide-on-screen" style="margin-top:14px;">
            <button data-action="archive-session" data-widx="${activeTab}" class="btn-block emerald" style="padding:12px; font-size:13px; font-weight:900;">
                ✅ Valider & Archiver la séance ${w.shortTab}
            </button>
        </div>
    `;
}

/* =========================================================================
   DÉLÉGATION D'ÉVÉNEMENTS GLOBALE (CLICK, INPUT, CHANGE)
   ========================================================================= */
export function bindDOMEvents() {
    document.addEventListener("click", e => {
        // Fermeture modale en cliquant sur l'arrière-plan
        if (e.target && e.target.id === "storyModal") {
            closeStoryModal();
            return;
        }
        if (e.target && e.target.id === "pasteModal") {
            closePasteModal();
            return;
        }
        if (e.target && e.target.id === "confirmModal") {
            closeConfirmModal();
            return;
        }

        const btn = e.target.closest("[data-action]");
        if (!btn) return;
        const action = btn.dataset.action;

        switch (action) {
            case "switch-tab":
                switchTab(Number(btn.dataset.tab));
                break;
            case "toggle-wakelock":
                toggleWakeLock().catch(() => {});
                break;
            case "toggle-screen-mode":
                toggleScreenMode(showToast);
                break;
            case "open-story-modal":
                openStoryModal(activeTab < 4 ? activeTab : 0);
                break;
            case "close-story-modal":
                closeStoryModal();
                break;
            case "select-story-tab":
                selectStoryTab(Number(btn.dataset.idx));
                break;
            case "share-current-story":
                shareCurrentStoryPNG(showToast).catch(() => {});
                break;
            case "download-current-story":
                downloadSinglePNG(getCurrentStoryIdx(), showToast).catch(() => {});
                break;
            case "download-all-pngs":
                downloadAllPNGs(showToast).catch(() => {});
                break;
            case "download-zip":
                downloadProjectZip().catch(() => {});
                break;
            case "export-json":
                shareOrDownloadJSON(showToast).catch(() => {});
                break;
            case "import-json":
                triggerJSONImport();
                break;
            case "copy-backup":
                copyBackupToClipboard(showToast).catch(() => {});
                break;
            case "open-paste-modal":
                openPasteModal();
                break;
            case "close-paste-modal":
                closePasteModal();
                break;
            case "confirm-paste-restore":
                confirmPasteRestore();
                break;
            case "close-confirm-modal":
                closeConfirmModal();
                break;
            case "confirm-modal-ok": {
                const cb = pendingConfirmCallback;
                closeConfirmModal();
                if (typeof cb === "function") cb();
                break;
            }
            case "download-config":
                downloadConfigFile(btn.dataset.file).catch(() => {});
                break;
            case "set-variant":
                setVariant(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.orig),
                    Number(btn.dataset.vidx),
                    render
                );
                break;
            case "set-pulley":
                setPulleyRatio(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.orig),
                    Number(btn.dataset.vidx),
                    Number(btn.dataset.ratio),
                    render,
                    showToast
                );
                break;
            case "move-order":
                moveExerciseOrder(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.pos),
                    Number(btn.dataset.dir),
                    render,
                    showToast
                );
                break;
            case "reset-order":
                resetWorkoutOrder(Number(btn.dataset.widx), render, showToast);
                break;
            case "archive-session": {
                const wIdx = Number(btn.dataset.widx);
                const preview = getArchivePreview(wIdx);
                if (preview.filledExercises === 0) {
                    archiveWorkoutSession(wIdx, render, showToast);
                    break;
                }
                const wTitle = WORKOUTS[wIdx]?.shortTab || "séance";
                openConfirmModal({
                    title: `✅ Archiver la séance ${wTitle} ?`,
                    message: `${preview.filledExercises} exercice(s) saisi(s) (${preview.doneSets} / ${preview.totalSets} séries validées). Les champs du jour seront enregistrés dans l'historique puis réinitialisés.`,
                    confirmLabel: "Archiver la séance",
                    danger: false,
                    onConfirm: () => archiveWorkoutSession(wIdx, render, showToast)
                });
                break;
            }
            case "toggle-set-done":
                toggleSetDone(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.orig),
                    Number(btn.dataset.vidx),
                    Number(btn.dataset.sidx),
                    render,
                    showToast
                );
                break;
            case "prefill-sets":
                prefillFromLastSession(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.orig),
                    Number(btn.dataset.vidx),
                    render,
                    showToast
                );
                break;
            case "clear-sets": {
                const wIdx = Number(btn.dataset.widx);
                const origIdx = Number(btn.dataset.orig);
                const vIdx = Number(btn.dataset.vidx);
                const varName = WORKOUTS[wIdx]?.exercises?.[origIdx]?.variants?.[vIdx]?.name || "cet exercice";
                openConfirmModal({
                    title: "🗑️ Vider la saisie du jour ?",
                    message: `Effacer les charges et répétitions saisies aujourd'hui pour « ${varName} » ?`,
                    confirmLabel: "Vider",
                    danger: true,
                    onConfirm: () => clearCurrentExerciseSets(wIdx, origIdx, vIdx, render, showToast)
                });
                break;
            }
            case "toggle-history":
                toggleHistoryDrawer(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.orig),
                    Number(btn.dataset.vidx),
                    render
                );
                break;
            case "toggle-warmup":
                toggleWarmupDrawer(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.orig),
                    Number(btn.dataset.vidx),
                    render
                );
                break;
            case "reset-session-timer":
                resetSessionTimer(Number(btn.dataset.widx), render, showToast);
                break;
            case "restore-history":
                restoreHistoryEntry(
                    Number(btn.dataset.widx),
                    Number(btn.dataset.orig),
                    Number(btn.dataset.vidx),
                    Number(btn.dataset.hidx),
                    render,
                    showToast
                );
                break;
            case "delete-history": {
                const wIdx = Number(btn.dataset.widx);
                const origIdx = Number(btn.dataset.orig);
                const vIdx = Number(btn.dataset.vidx);
                const hIdx = Number(btn.dataset.hidx);
                const rec = getRecord(wIdx, origIdx, vIdx);
                const entryDate = rec?.history?.[hIdx]?.date;
                openConfirmModal({
                    title: "🗑️ Supprimer cette entrée ?",
                    message: entryDate
                        ? `Supprimer définitivement la séance archivée du ${entryDate} ?`
                        : "Supprimer définitivement cette séance archivée ?",
                    confirmLabel: "Supprimer",
                    danger: true,
                    onConfirm: () => deleteHistoryEntry(wIdx, origIdx, vIdx, hIdx, render, showToast)
                });
                break;
            }
            case "start-timer":
                startRestTimer(Number(btn.dataset.secs));
                break;
            case "adjust-timer":
                adjustRestTimer(Number(btn.dataset.delta));
                break;
            case "toggle-timer":
                toggleTimerPlayPause();
                break;
            case "reset-timer":
                resetRestTimer();
                break;
            case "request-notif-perm":
                requestNativeNotificationPermission()
                    .then(granted => {
                        showToast(granted ? "✅ Notifications autorisées !" : "⚠️ Autorisation refusée");
                        return refreshSystemNotifStatusUI();
                    })
                    .catch(() => {});
                break;
            case "open-promoted-settings":
                openNativePromotedSettings().catch(() => {});
                break;
            case "check-app-update":
                checkForAppUpdate({
                    silent: false,
                    showToastFn: showToast,
                    onUpdate: () => {
                        renderUpdateBanner();
                        if (activeTab === 4) render();
                    }
                }).catch(() => {});
                break;
            case "install-app-update":
                startInAppUpdate({
                    showToastFn: showToast,
                    onProgress: () => {
                        renderUpdateBanner();
                        if (activeTab === 4) render();
                    },
                    onUpdate: () => {
                        renderUpdateBanner();
                        if (activeTab === 4) render();
                    }
                }).catch(() => {});
                break;
            case "dismiss-update-banner":
                dismissUpdateBanner();
                renderUpdateBanner();
                break;
            default:
                break;
        }
    });

    // Saisie directe dans les champs KG / REPS et Notes sans re-render du DOM
    document.addEventListener("input", e => {
        const el = e.target;
        if (!el || !el.dataset) return;
        if (el.dataset.input === "set-metric") {
            handleSetInput(
                Number(el.dataset.widx),
                Number(el.dataset.orig),
                Number(el.dataset.vidx),
                Number(el.dataset.sidx),
                el.dataset.field,
                el.value
            );
        } else if (el.dataset.input === "exercise-note") {
            handleNoteInput(
                Number(el.dataset.widx),
                Number(el.dataset.orig),
                Number(el.dataset.vidx),
                el.value
            );
        }
    });

    // Import de fichier .JSON
    const fileInput = document.getElementById("json-file-input");
    if (fileInput) {
        fileInput.addEventListener("change", e => {
            handleJSONFileInput(e, () => render(), showToast);
        });
    }

    // Rafraichit l'etat des permissions au retour depuis les reglages Samsung
    document.addEventListener("visibilitychange", () => {
        if (!document.hidden && activeTab === 4) {
            refreshSystemNotifStatusUI().catch(() => {});
        }
    });
}
