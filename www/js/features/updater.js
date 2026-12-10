/* =========================================================================
   AUTO-UPDATER IN-APP — VÉRIFICATION GITHUB RELEASES & INSTALLEUR ANDROID
   ========================================================================= */

import { isCapacitorNative } from "../store/storage.js";

const GITHUB_LATEST_RELEASE_API = "https://api.github.com/repos/pierre-mcd38/PPLU-Basicfit/releases/latest";
const RECHECK_COOLDOWN_MS = 6 * 60 * 60 * 1000;

export function isTrustedUpdateUrl(url) {
    if (!url || typeof url !== "string") return false;
    try {
        const parsed = new URL(url.trim());
        if (parsed.protocol !== "https:") return false;
        const host = parsed.hostname.toLowerCase();
        if (host === "github.com") {
            return parsed.pathname.toLowerCase().startsWith("/pierre-mcd38/pplu-basicfit/");
        }
        return host === "objects.githubusercontent.com" || host === "release-assets.githubusercontent.com";
    } catch (e) {
        return false;
    }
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
    webOnly: false,
    lastCheckedAt: 0,
    pendingInstallAfterPermission: false,
    pendingBackgroundInstall: false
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
        .map(p => Number.parseInt(p, 10) || 0);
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
        const trustedUrl = isTrustedUpdateUrl(rawDownloadUrl) ? rawDownloadUrl : null;
        updateState.latestVersion = isVersionString(tag) ? cleanLatest : null;
        updateState.downloadUrl = trustedUrl;
        updateState.releaseUrl = release?.html_url || null;
        updateState.checked = true;
        updateState.lastCheckedAt = Date.now();

        if (rawDownloadUrl && !trustedUrl) {
            updateState.error = "URL de téléchargement non reconnue";
        }

        const isNewer = Boolean(
            updateState.latestVersion &&
            updateState.downloadUrl &&
            compareVersions(updateState.latestVersion, updateState.currentVersion) > 0
        );
        updateState.available = isNewer;
        if (isNewer) {
            updateState.dismissed = false;
        } else {
            updateState.pendingBackgroundInstall = false;
            if (typeof plugin.cleanupUpdateCache === "function") {
                plugin.cleanupUpdateCache().catch(() => {});
            }
        }

        if (!silent && typeof showToastFn === "function") {
            if (rawDownloadUrl && !trustedUrl) {
                showToastFn("⚠️ URL de téléchargement GitHub non reconnue");
            } else {
                showToastFn(
                    isNewer
                        ? `🚀 Mise à jour v${updateState.latestVersion} disponible !`
                        : `✅ Application à jour (v${updateState.currentVersion})`
                );
            }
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

    if (updateState.pendingBackgroundInstall && typeof plugin.installDownloadedApk === "function") {
        try {
            const cachedRes = await plugin.installDownloadedApk();
            if (cachedRes?.needsPermission) {
                updateState.pendingInstallAfterPermission = true;
                if (typeof showToastFn === "function") {
                    showToastFn("⚙️ Autorise « Installer des applis inconnues » puis reviens sur l'app");
                }
                await plugin.openInstallPermissionSettings();
                return false;
            }
            if (cachedRes?.started) {
                updateState.pendingBackgroundInstall = false;
                updateState.pendingInstallAfterPermission = false;
                if (typeof showToastFn === "function") {
                    showToastFn("📦 Ouverture de l'installeur Android...");
                }
                if (typeof onUpdate === "function") onUpdate(getUpdateState());
                return true;
            }
            if (cachedRes?.missingFile) {
                updateState.pendingBackgroundInstall = false;
            }
        } catch (e) {
            updateState.pendingBackgroundInstall = false;
        }
    }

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
            updateState.pendingInstallAfterPermission = true;
            if (typeof showToastFn === "function") {
                showToastFn("⚙️ Autorise « Installer des applis inconnues » puis reviens sur l'app");
            }
            await plugin.openInstallPermissionSettings();
            return false;
        }
        if (res?.pendingInBackground) {
            updateState.pendingBackgroundInstall = true;
            updateState.pendingInstallAfterPermission = false;
            if (typeof showToastFn === "function") {
                showToastFn("📥 APK prêt — touche la notification ou reviens sur l'app");
            }
            return true;
        }
        if (res?.started) {
            updateState.pendingBackgroundInstall = false;
            updateState.pendingInstallAfterPermission = false;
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

export async function maybeRecheckForAppUpdate({ onUpdate } = {}) {
    if (updateState.checking || updateState.downloading || updateState.available) {
        return getUpdateState();
    }
    if (!updateState.error && updateState.lastCheckedAt > 0 && (Date.now() - updateState.lastCheckedAt) < RECHECK_COOLDOWN_MS) {
        return getUpdateState();
    }
    return checkForAppUpdate({ silent: true, onUpdate });
}

export async function handleAppResumeForUpdater({ onProgress, onUpdate, showToastFn } = {}) {
    const plugin = getNativeUpdaterPlugin();
    if (!plugin) return;

    if (updateState.pendingBackgroundInstall && typeof plugin.installDownloadedApk === "function") {
        updateState.pendingBackgroundInstall = false;
        try {
            const res = await plugin.installDownloadedApk();
            if (res?.started) {
                if (typeof showToastFn === "function") {
                    showToastFn("📦 Ouverture de l'installeur Android...");
                }
                if (typeof onUpdate === "function") onUpdate(getUpdateState());
                return;
            }
        } catch (e) {}
        if (typeof onUpdate === "function") onUpdate(getUpdateState());
    }

    if (updateState.pendingInstallAfterPermission && !updateState.downloading) {
        updateState.pendingInstallAfterPermission = false;
        try {
            const info = await plugin.getAppInfo();
            if (info?.canRequestPackageInstalls) {
                await startInAppUpdate({ onProgress, onUpdate, showToastFn });
                return;
            }
        } catch (e) {}
    }

    await maybeRecheckForAppUpdate({ onUpdate });
}
