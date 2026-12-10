/* =========================================================================
   CHRONOMÈTRE DE REPOS FLOTTANT, SERVICE NATIF ANDROID & SAMSUNG NOW BAR,
   WAKE LOCK API, AUDIO WEBAPI & VIBRATION
   ========================================================================= */

import { isCapacitorNative } from "../store/storage.js";

let wakeLockSentinel = null;
let wakeLockEnabled = false;

let timerInterval = null;
let timerEndTime = 0;
let timerRem = 0;
let timerTot = 0;
let isRunning = false;
let isPaused = false;
let toastCallback = null;
let notifPermissionRequested = false;
let nativeListenerBound = false;
let lastFinishedNoticeAt = 0;
let timerStartSeq = 0;
let sharedAudioCtx = null;

function getNativeTimerPlugin() {
    if (!isCapacitorNative()) return null;
    return window.Capacitor?.Plugins?.RestTimer || null;
}

async function ensureNotificationPermission() {
    const plugin = getNativeTimerPlugin();
    if (!plugin || notifPermissionRequested) return;
    notifPermissionRequested = true;
    try {
        await plugin.requestNotificationPermission();
    } catch (e) {}
}

export async function getNativeNotificationStatus() {
    const plugin = getNativeTimerPlugin();
    if (!plugin) {
        return { available: false };
    }
    try {
        const status = await plugin.getNotificationStatus();
        return {
            available: true,
            notificationsEnabled: Boolean(status?.notificationsEnabled),
            canPostPromoted: Boolean(status?.canPostPromoted),
            sdkInt: Number(status?.sdkInt || 0)
        };
    } catch (e) {
        return { available: false };
    }
}

export async function requestNativeNotificationPermission() {
    const plugin = getNativeTimerPlugin();
    if (!plugin) return false;
    try {
        const res = await plugin.requestNotificationPermission();
        return Boolean(res?.granted);
    } catch (e) {
        return false;
    }
}

export async function openNativePromotedSettings() {
    const plugin = getNativeTimerPlugin();
    if (!plugin) return false;
    try {
        await plugin.openPromotedSettings();
        return true;
    } catch (e) {
        return false;
    }
}

export function setTimerToastCallback(fn) {
    toastCallback = fn;
}

function notify(msg) {
    if (typeof toastCallback === "function") {
        toastCallback(msg);
    }
}

export function hapticTap(ms = 10) {
    if (navigator.vibrate) {
        try {
            navigator.vibrate(ms);
        } catch (e) {}
    }
}

/* =========================================================================
   WAKE LOCK API (MAINTIEN DE L'ÉCRAN ALLUMÉ EN SÉANCE)
   ========================================================================= */
async function acquireWakeLockSentinel() {
    if (!("wakeLock" in navigator)) return null;
    const sentinel = await navigator.wakeLock.request("screen");
    sentinel.addEventListener("release", () => {
        if (wakeLockSentinel === sentinel) {
            wakeLockSentinel = null;
        }
        updateWakeLockUI();
    });
    return sentinel;
}

export async function toggleWakeLock() {
    hapticTap(10);
    if (!("wakeLock" in navigator)) {
        notify("ℹ️ Maintien d'écran géré par les paramètres Android");
        return;
    }
    try {
        if (!wakeLockEnabled) {
            wakeLockSentinel = await acquireWakeLockSentinel();
            wakeLockEnabled = true;
            updateWakeLockUI();
            notify("🔒 Écran maintenu allumé pour la séance");
        } else {
            if (wakeLockSentinel) await wakeLockSentinel.release();
            wakeLockSentinel = null;
            wakeLockEnabled = false;
            updateWakeLockUI();
            notify("🔓 Extinction automatique d'écran rétablie");
        }
    } catch (e) {
        wakeLockSentinel = null;
        wakeLockEnabled = false;
        updateWakeLockUI();
        notify("⚠️ Impossible d'activer le maintien d'écran ici");
    }
}

export function updateWakeLockUI() {
    const btn = document.getElementById("wakelock-btn");
    const icn = document.getElementById("wakelock-icon");
    const txt = document.getElementById("wakelock-text");
    if (!btn || !icn || !txt) return;
    if (wakeLockEnabled && wakeLockSentinel !== null) {
        btn.className = "btn-wakelock active";
        icn.textContent = "🔒";
        txt.textContent = "Écran actif";
    } else {
        btn.className = "btn-wakelock";
        icn.textContent = "🔓";
        txt.textContent = "Écran auto";
    }
}

/* =========================================================================
   CHRONOMÈTRE DE REPOS (TIMESTAMP DELTA + SERVICE NATIF + AUDIO WEBAPI)
   ========================================================================= */
export function playBeepAlert() {
    try {
        const AudioCtx = window.AudioContext || window.webkitAudioContext;
        if (AudioCtx) {
            if (!sharedAudioCtx || sharedAudioCtx.state === "closed") {
                sharedAudioCtx = new AudioCtx();
            }
            const ctx = sharedAudioCtx;
            if (ctx.state === "suspended" && typeof ctx.resume === "function") {
                ctx.resume().catch(() => {});
            }
            [0, 0.22, 0.44].forEach(delay => {
                const osc = ctx.createOscillator();
                const gain = ctx.createGain();
                osc.type = "sine";
                osc.frequency.setValueAtTime(880, ctx.currentTime + delay);
                gain.gain.setValueAtTime(0.2, ctx.currentTime + delay);
                gain.gain.exponentialRampToValueAtTime(0.001, ctx.currentTime + delay + 0.16);
                osc.connect(gain);
                gain.connect(ctx.destination);
                osc.start(ctx.currentTime + delay);
                osc.stop(ctx.currentTime + delay + 0.17);
            });
        }
    } catch (e) {}
    if (navigator.vibrate) {
        try {
            navigator.vibrate([220, 100, 220]);
        } catch (e) {}
    }
}

export function updateTimerUI() {
    const displayEl = document.getElementById("timer-display");
    const progressEl = document.getElementById("timer-progress");
    const playBtn = document.getElementById("timer-play-btn");
    const pillBox = document.getElementById("timer-pill-box");

    const m = String(Math.floor(timerRem / 60)).padStart(2, "0");
    const s = String(timerRem % 60).padStart(2, "0");
    if (displayEl) displayEl.textContent = `${m}:${s}`;
    if (progressEl) {
        progressEl.style.width = timerTot > 0
            ? `${Math.min(100, ((timerTot - timerRem) / timerTot) * 100)}%`
            : "0%";
    }
    if (playBtn) {
        playBtn.setAttribute("aria-label", isRunning ? "Mettre en pause" : "Démarrer");
    }
    if (pillBox) {
        pillBox.className = isRunning ? "timer-pill running" : "timer-pill";
    }
}

function triggerFinishedNotice(withWebBeep) {
    const now = Date.now();
    if (now - lastFinishedNoticeAt < 2500) {
        return;
    }
    lastFinishedNoticeAt = now;
    if (withWebBeep) {
        playBeepAlert();
    }
    notify("⏱️ Temps de repos terminé !");
}

function applyNativeTimerState(state) {
    if (!state) return;
    const lbl = document.getElementById("timer-label");

    if (state.finished) {
        clearInterval(timerInterval);
        isRunning = false;
        isPaused = false;
        timerRem = 0;
        timerTot = 0;
        timerEndTime = 0;
        updateTimerUI();
        if (lbl) lbl.textContent = "🔥 Prêt !";
        triggerFinishedNotice(false);
        return;
    }

    if (state.isRunning) {
        clearInterval(timerInterval);
        timerTot = state.totalSec || state.remainingSec || timerTot;
        timerEndTime = state.endTimeMs > 0
            ? state.endTimeMs
            : Date.now() + (state.remainingSec || 0) * 1000;
        timerRem = Math.max(0, Math.ceil((timerEndTime - Date.now()) / 1000));
        isRunning = true;
        isPaused = false;
        if (lbl) lbl.textContent = "Repos actif";
        updateTimerUI();
        timerInterval = setInterval(tickTimer, 250);
        return;
    }

    if (state.isPaused) {
        clearInterval(timerInterval);
        isRunning = false;
        isPaused = true;
        timerTot = state.totalSec || timerTot;
        timerRem = Math.max(0, state.remainingSec || 0);
        timerEndTime = 0;
        if (lbl) lbl.textContent = "En pause";
        updateTimerUI();
        return;
    }

    // Etat inactif
    if (isRunning || isPaused || timerRem > 0) {
        clearInterval(timerInterval);
        isRunning = false;
        isPaused = false;
        timerRem = 0;
        timerTot = 0;
        timerEndTime = 0;
        if (lbl) lbl.textContent = "Chrono Repos";
        updateTimerUI();
    }
}

async function syncNativeTimerState() {
    const plugin = getNativeTimerPlugin();
    if (!plugin) return;
    try {
        const state = await plugin.getState();
        applyNativeTimerState(state);
    } catch (e) {}
}

export function tickTimer() {
    if (!isRunning) return;
    const diffSec = Math.ceil((timerEndTime - Date.now()) / 1000);
    timerRem = Math.max(0, diffSec);
    updateTimerUI();

    if (timerRem <= 0) {
        clearInterval(timerInterval);
        isRunning = false;
        isPaused = false;
        updateTimerUI();
        const lbl = document.getElementById("timer-label");
        if (lbl) lbl.textContent = "🔥 Prêt !";
        const hasNative = Boolean(getNativeTimerPlugin());
        triggerFinishedNotice(!hasNative);
    }
}

export function startRestTimer(secs) {
    hapticTap(12);
    const seq = ++timerStartSeq;
    clearInterval(timerInterval);
    timerTot = secs;
    timerRem = secs;
    timerEndTime = Date.now() + secs * 1000;
    isRunning = true;
    isPaused = false;
    const lbl = document.getElementById("timer-label");
    if (lbl) lbl.textContent = "Repos actif";
    updateTimerUI();
    timerInterval = setInterval(tickTimer, 250);

    const plugin = getNativeTimerPlugin();
    if (plugin) {
        ensureNotificationPermission().then(() => {
            if (seq !== timerStartSeq || !isRunning) return;
            const remNow = Math.max(1, Math.ceil((timerEndTime - Date.now()) / 1000));
            plugin.start({ durationSec: remNow }).catch(() => {});
        }).catch(() => {});
    }
}

export function adjustRestTimer(deltaSecs) {
    hapticTap(8);
    if (timerTot <= 0 && !isRunning && !isPaused) {
        if (deltaSecs > 0) startRestTimer(deltaSecs);
        return;
    }
    timerRem = Math.max(0, timerRem + deltaSecs);
    timerTot = Math.max(timerTot, timerRem);
    if (timerRem <= 0) {
        resetRestTimer();
        return;
    }
    if (isRunning) {
        timerEndTime = Date.now() + timerRem * 1000;
    }
    updateTimerUI();

    const plugin = getNativeTimerPlugin();
    if (plugin) {
        plugin.adjust({ deltaSec: deltaSecs }).catch(() => {});
    }
}

export function toggleTimerPlayPause() {
    hapticTap(10);
    if (timerRem <= 0) {
        startRestTimer(120);
        return;
    }
    const lbl = document.getElementById("timer-label");
    const plugin = getNativeTimerPlugin();
    if (isRunning) {
        timerStartSeq++;
        clearInterval(timerInterval);
        isRunning = false;
        isPaused = true;
        if (lbl) lbl.textContent = "En pause";
        updateTimerUI();
        if (plugin) {
            plugin.pause().catch(() => {});
        }
    } else {
        isRunning = true;
        isPaused = false;
        timerEndTime = Date.now() + timerRem * 1000;
        if (lbl) lbl.textContent = "Repos actif";
        updateTimerUI();
        timerInterval = setInterval(tickTimer, 250);
        if (plugin) {
            plugin.resume().catch(() => {});
        }
    }
}

export function resetRestTimer() {
    hapticTap(10);
    timerStartSeq++;
    clearInterval(timerInterval);
    isRunning = false;
    isPaused = false;
    timerRem = 0;
    timerTot = 0;
    timerEndTime = 0;
    const lbl = document.getElementById("timer-label");
    if (lbl) lbl.textContent = "Chrono Repos";
    updateTimerUI();

    const plugin = getNativeTimerPlugin();
    if (plugin) {
        plugin.stop().catch(() => {});
    }
}

export function initTimerListeners() {
    const plugin = getNativeTimerPlugin();
    if (plugin && !nativeListenerBound) {
        nativeListenerBound = true;
        try {
            plugin.addListener("timerStateChanged", state => {
                applyNativeTimerState(state);
            });
        } catch (e) {}
        syncNativeTimerState().catch(() => {});
    }

    document.addEventListener("visibilitychange", async () => {
        if (!document.hidden) {
            if (getNativeTimerPlugin()) {
                await syncNativeTimerState();
            } else if (isRunning) {
                tickTimer();
            }
            if (wakeLockEnabled && !wakeLockSentinel && "wakeLock" in navigator) {
                try {
                    wakeLockSentinel = await acquireWakeLockSentinel();
                } catch (e) {
                    wakeLockSentinel = null;
                    wakeLockEnabled = false;
                }
                updateWakeLockUI();
            }
        }
    });
}
