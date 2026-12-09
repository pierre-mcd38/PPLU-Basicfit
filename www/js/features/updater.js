/* =========================================================================
   AUTO-UPDATER IN-APP — VÉRIFICATION GITHUB RELEASES & INSTALLEUR ANDROID
   ========================================================================= */

import { isCapacitorNative } from "../store/storage.js";

const GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/pierre-mcd38/PPLU-Basicfit/releases/latest";

function isTrustedUpdateUrl(url) {
    if (!url || typeof url !== "string") return false;
    const trimmed = url.trim();
    return (
        trimmed.startsWith("https://github.com/pierre-mcd38/PPLU-Basicfit/") ||
        trimmed.startsWith("https://objects.githubusercontent.com/") ||
        trimmed.startsWith("https://release-assets.githubusercontent.com/")
    );
}

const updateState = {
    checked: false,
    checking: false,
    available: false,
    downloading: false,
    progress: 0,
    dismissed: false,
    currentVersion: null,
    latestVersion: null,
    downloadUrl: null,
    releaseUrl: null,
    error: null,
    webOnly: false
};

function getNativeUpdaterPlugin() {
    if (!isCapacitorNative()) return null;
    return window.Capacitor?.Plugins?.AppUpdater || null;
}

function isVersionString(str) {
    return /^v?\d+(\.\d+)*$/i.test(String(str || "").trim());
}

function parseVersionParts(str) {
    return String(str || "")
        .trim()
        .replace(/^v/i, "")
        .split(".")
        .map(p => parseInt(p, 10) || 0);
}

/**
 * Retourne 1 si a > b, -1 si a < b, 0 si égaux ou non comparables
 */
export function compareVersions(a, b) {
    if (!isVersionString(a) || !isVersionString(b)) return 0;
    const pa = parseVersionParts(a);
    const pb = parseVersionParts(b);
    const len = Math.max(pa.length, pb.length);
    for (let i = 0; i < len; i++) {
        const va = pa[i] || 0;
        const vb = pb[i] || 0;
        if (va > vb) return 1;
        if (va < vb) return -1;
    }
    return 0;
}

export function getUpdateState() {
    return { ...updateState };
}

export function dismissUpdateBanner() {
    updateState.dismissed = true;
}

export async function checkForAppUpdate({ silent = true, onUpdate, showToastFn } = {}) {
    const plugin = getNativeUpdaterPlugin();
    if (!plugin) {
        updateState.webOnly = true;
        updateState.checked = true;
        updateState.available = false;
        if (!silent && typeof showToastFn === "function") {
            showToastFn("ℹ️ Mise à jour auto disponible uniquement sur l'APK Android");
        }
        if (typeof onUpdate === "function") onUpdate(getUpdateState());
        return getUpdateState();
    }

    if (updateState.checking) return getUpdateState();
    updateState.checking = true;
    updateState.error = null;
    if (!silent && typeof onUpdate === "function") onUpdate(getUpdateState());

    try {
        const info = await plugin.getAppInfo();
        updateState.currentVersion = info?.versionName || "1.0.0";

        const controller = new AbortController();
        const timerId = setTimeout(() => controller.abort(), 6000);
        let response;
        try {
            response = await fetch(GITHUB_LATEST_RELEASE_API, {
                headers: { Accept: "application/vnd.github+json" },
                signal: controller.signal
            });
        } finally {
            clearTimeout(timerId);
        }

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        const release = await response.json();
        const tag = String(release?.tag_name || "").trim();
        const cleanLatest = tag.replace(/^v/i, "");
        const assets = Array.isArray(release?.assets) ? release.assets : [];
        const apkAsset = assets.find(a => /\.apk$/i.test(String(a?.name || "")));

        const rawDownloadUrl = apkAsset?.browser_download_url || null;
        updateState.latestVersion = isVersionString(tag) ? cleanLatest : null;
        updateState.downloadUrl = isTrustedUpdateUrl(rawDownloadUrl) ? rawDownloadUrl : null;
        updateState.releaseUrl = release?.html_url || null;
        updateState.checked = true;

        const isNewer = Boolean(
            updateState.latestVersion &&
            updateState.downloadUrl &&
            compareVersions(updateState.latestVersion, updateState.currentVersion) > 0
        );
        updateState.available = isNewer;
        if (isNewer) {
            updateState.dismissed = false;
        }

        if (!silent && typeof showToastFn === "function") {
            showToastFn(
                isNewer
                    ? `🚀 Mise à jour v${updateState.latestVersion} disponible !`
                    : `✅ Application à jour (v${updateState.currentVersion})`
            );
        }
    } catch (err) {
        updateState.error = String(err?.message || err);
        if (!silent && typeof showToastFn === "function") {
            showToastFn("⚠️ Impossible de joindre GitHub (hors-ligne ?)");
        }
    } finally {
        updateState.checking = false;
        if (typeof onUpdate === "function") onUpdate(getUpdateState());
    }

    return getUpdateState();
}

export async function startInAppUpdate({ onProgress, onUpdate, showToastFn } = {}) {
    const plugin = getNativeUpdaterPlugin();
    if (!plugin) return false;
    if (updateState.downloading) return false;
    if (!updateState.downloadUrl || !isTrustedUpdateUrl(updateState.downloadUrl)) {
        if (typeof showToastFn === "function") {
            showToastFn("⚠️ Aucun APK de mise à jour valide trouvé");
        }
        return false;
    }

    updateState.downloading = true;
    updateState.progress = 0;
    updateState.error = null;
    if (typeof onUpdate === "function") onUpdate(getUpdateState());

    let listenerHandle = null;
    try {
        listenerHandle = await plugin.addListener("downloadProgress", data => {
            updateState.progress = Number(data?.percent || 0);
            if (typeof onProgress === "function") onProgress(updateState.progress);
        });

        const res = await plugin.downloadAndInstall({ url: updateState.downloadUrl });
        if (res?.needsPermission) {
            if (typeof showToastFn === "function") {
                showToastFn("⚙️ Autorise « Installer des applis inconnues » puis relance la MAJ");
            }
            await plugin.openInstallPermissionSettings();
            return false;
        }
        if (res?.started) {
            if (typeof showToastFn === "function") {
                showToastFn("📦 Ouverture de l'installeur Android...");
            }
            return true;
        }
        return false;
    } catch (err) {
        updateState.error = String(err?.message || err);
        if (typeof showToastFn === "function") {
            showToastFn("❌ Échec du téléchargement de la mise à jour");
        }
        return false;
    } finally {
        updateState.downloading = false;
        if (listenerHandle && typeof listenerHandle.remove === "function") {
            try {
                await listenerHandle.remove();
            } catch (e) {}
        }
        if (typeof onUpdate === "function") onUpdate(getUpdateState());
    }
}
