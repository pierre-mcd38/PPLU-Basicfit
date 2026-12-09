/* =========================================================================
   POINT D'ENTRÉE PRINCIPAL — APPLICATION PPLU BASIC-FIT
   Initialisation DOM, IndexedDB, Chronomètre & Événements
   ========================================================================= */

import { restoreFromIndexedDBIfNewer, restoreFromAutoBackupIfNewer, flushAutoBackup } from "./store/storage.js";
import { setTimerToastCallback, initTimerListeners } from "./features/timer.js";
import { updateWorkoutProgressDOM } from "./features/workout.js";
import { checkForAppUpdate, maybeRecheckForAppUpdate, handleAppResumeForUpdater } from "./features/updater.js";
import { render, renderUpdateBanner, bindDOMEvents, showToast, getActiveTab } from "./ui/render.js";

function syncUpdaterUI() {
    renderUpdateBanner();
    if (getActiveTab() === 4) render();
}

function initApp() {
    setTimerToastCallback(showToast);
    bindDOMEvents();
    initTimerListeners();
    render();
    restoreFromIndexedDBIfNewer(() => {
        render();
    });
    restoreFromAutoBackupIfNewer(() => {
        render();
    });

    setTimeout(() => {
        checkForAppUpdate({
            silent: true,
            onUpdate: syncUpdaterUI
        });
    }, 2000);

    document.addEventListener("visibilitychange", () => {
        if (document.hidden) {
            flushAutoBackup();
        } else {
            handleAppResumeForUpdater({
                onProgress: syncUpdaterUI,
                onUpdate: syncUpdaterUI,
                showToastFn: showToast
            });
        }
    });

    window.addEventListener("online", () => {
        maybeRecheckForAppUpdate({ onUpdate: syncUpdaterUI });
    });

    // Mise à jour périodique de la durée écoulée de la séance en cours
    setInterval(() => {
        const tab = getActiveTab();
        if (tab < 4) {
            updateWorkoutProgressDOM(tab);
        }
    }, 30000);
}

if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", initApp);
} else {
    initApp();
}
