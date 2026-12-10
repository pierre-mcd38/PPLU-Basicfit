/* =========================================================================
   COUCHE D'ABSTRACTION PERSISTANCE HYBRIDE — LOCALSTORAGE + INDEXEDDB
   Export / Import JSON avec support natif Capacitor Android (@capacitor/filesystem & @capacitor/share)
   ========================================================================= */

import { WORKOUTS } from "../data/program.js";

const DB_KEY = "pplu_tracker_v4_db";
const IDB_NAME = "pplu_native_idb";
const IDB_STORE = "app_state";
const AUTO_BACKUP_DIR = "PPLU-BasicFit";
const AUTO_BACKUP_FILE = `${AUTO_BACKUP_DIR}/pplu-autobackup.json`;

let autoBackupTimer = null;
let lastAutoBackupPath = AUTO_BACKUP_FILE;
let lastAutoBackupOk = false;

export function getDefaultOrder(wIdx) {
    return WORKOUTS[wIdx].exercises.map((_, i) => i);
}

export function createEmptyDB() {
    return {
        version: 7,
        updatedAt: 0,
        selectedVariants: {},
        sessionStartTimes: {},
        exerciseOrder: {
            0: [0, 1, 2, 3, 4, 5],
            1: [0, 1, 2, 3, 4, 5],
            2: [0, 1, 2, 3, 4, 5, 6],
            3: [0, 1, 2, 3, 4, 5, 6]
        },
        records: {}
    };
}

/**
 * Migre automatiquement une sauvegarde issue de l'ancienne version (v5 monolithique)
 * vers le nouveau référentiel d'exercices et variantes optimisé (v6).
 */
function migrateLegacyV5ToV6(data) {
    if (!data || typeof data !== "object" || (data.version && data.version >= 6)) {
        return data;
    }

    const oldRec = data.records || {};
    const newRec = { ...oldRec };

    const remapRecordKey = pairs => {
        const snapshot = {};
        pairs.forEach(([fromKey]) => {
            if (oldRec[fromKey] !== undefined) {
                snapshot[fromKey] = JSON.parse(JSON.stringify(oldRec[fromKey]));
                delete newRec[fromKey];
            }
        });
        pairs.forEach(([fromKey, toKey]) => {
            if (snapshot[fromKey] !== undefined) {
                newRec[toKey] = snapshot[fromKey];
            }
        });
    };

    // 1. PUSH : inversion Ex 1 (Haut Pecs) <-> Ex 2 (Shoulder Press) + Écarté poulie en Principal
    remapRecordKey([
        ["0_2_0", "0_1_0"],
        ["0_2_1", "0_1_1"],
        ["0_2_2", "0_1_2"],
        ["0_1_1", "0_2_0"],
        ["0_1_0", "0_2_1"],
        ["0_1_2", "0_2_2"]
    ]);

    // 2. PULL : inversion V1 <-> V2 sur Tirage vertical (Ex 0)
    remapRecordKey([
        ["1_0_1", "1_0_2"],
        ["1_0_2", "1_0_1"]
    ]);

    // 3. UPPER : Développé incliné haltères passé en Principal (0 <-> 2) & Élévations latérales (1 <-> 2)
    remapRecordKey([
        ["3_0_0", "3_0_2"],
        ["3_0_2", "3_0_0"],
        ["3_4_1", "3_4_2"],
        ["3_4_2", "3_4_1"]
    ]);

    data.records = newRec;

    if (data.selectedVariants && typeof data.selectedVariants === "object") {
        const oldSv = data.selectedVariants;
        const nextSv = { ...oldSv };
        const snap01 = oldSv["0_1"];
        const snap02 = oldSv["0_2"];
        const snap10 = oldSv["1_0"];
        const snap30 = oldSv["3_0"];
        const snap34 = oldSv["3_4"];

        if (snap02 !== undefined) {
            nextSv["0_1"] = snap02;
        } else {
            delete nextSv["0_1"];
        }

        if (snap01 !== undefined) {
            const vMap01 = { 0: 1, 1: 0, 2: 2 };
            nextSv["0_2"] = vMap01[snap01] !== undefined ? vMap01[snap01] : snap01;
        } else {
            delete nextSv["0_2"];
        }

        if (snap10 === 1) nextSv["1_0"] = 2;
        else if (snap10 === 2) nextSv["1_0"] = 1;

        if (snap30 === 0) nextSv["3_0"] = 2;
        else if (snap30 === 2) nextSv["3_0"] = 0;

        if (snap34 === 1) nextSv["3_4"] = 2;
        else if (snap34 === 2) nextSv["3_4"] = 1;

        data.selectedVariants = nextSv;
    }

    data.version = 6;
    return data;
}

/**
 * Migre automatiquement une sauvegarde v6 vers le référentiel v7
 * (Hypertrophie optimale : Overhead triceps, Tirage large, RDL/Adducteurs en LEGS, Bayesian Curl en UPPER).
 */
function migrateV6ToV7(data) {
    if (!data || typeof data !== "object" || (data.version && data.version >= 7)) {
        return data;
    }

    const oldRec = data.records || {};
    const newRec = { ...oldRec };

    const remapRecordKey = pairs => {
        const snapshot = {};
        pairs.forEach(([fromKey]) => {
            if (oldRec[fromKey] !== undefined) {
                snapshot[fromKey] = JSON.parse(JSON.stringify(oldRec[fromKey]));
                delete newRec[fromKey];
            }
        });
        pairs.forEach(([fromKey, toKey]) => {
            if (snapshot[fromKey] !== undefined) {
                newRec[toKey] = snapshot[fromKey];
            }
        });
    };

    // 1. PUSH : Triceps Pushdown (4 -> 5) & Overhead Poulie passé en Principal (5 -> 4)
    remapRecordKey([
        ["0_4_0", "0_5_0"],
        ["0_4_1", "0_5_1"],
        ["0_4_2", "0_5_2"],
        ["0_5_1", "0_4_0"],
        ["0_5_2", "0_4_1"],
        ["0_5_0", "0_4_2"]
    ]);

    // 2. PULL : Tirage unilatéral V1 <-> V2 (1_0), Oiseau croisé V1 <-> V2 (1_3)
    remapRecordKey([
        ["1_0_1", "1_0_2"],
        ["1_0_2", "1_0_1"],
        ["1_3_1", "1_3_2"],
        ["1_3_2", "1_3_1"]
    ]);

    // 3. LEGS : Insertion Chaîne postérieure (pos 1) & Adducteurs (pos 4)
    // Leg Curl (1 -> 2), Leg Ext (2 -> 3), Mollets (3 -> 5), Abdos (4 -> 6)
    remapRecordKey([
        ["2_1_0", "2_2_0"],
        ["2_1_1", "2_2_1"],
        ["2_1_2", "2_2_2"],
        ["2_2_0", "2_3_0"],
        ["2_2_1", "2_3_1"],
        ["2_2_2", "2_3_2"],
        ["2_3_0", "2_5_0"],
        ["2_3_1", "2_5_1"],
        ["2_3_2", "2_5_2"],
        ["2_4_0", "2_6_0"],
        ["2_4_1", "2_6_2"],
        ["2_4_2", "2_6_1"]
    ]);

    // 4. UPPER : Ancien Curl face poulie (3_5_0) déplacé en V2 (3_5_2), 3_5_0 vierge pour Bayesian Curl
    remapRecordKey([
        ["3_5_0", "3_5_2"]
    ]);

    data.records = newRec;

    if (data.selectedVariants && typeof data.selectedVariants === "object") {
        const oldSv = data.selectedVariants;
        const nextSv = { ...oldSv };

        // PUSH
        if (oldSv["0_4"] !== undefined) {
            nextSv["0_5"] = oldSv["0_4"];
        } else {
            delete nextSv["0_5"];
        }
        if (oldSv["0_5"] !== undefined) {
            const vMap05 = { 0: 2, 1: 0, 2: 1 };
            nextSv["0_4"] = vMap05[oldSv["0_5"]] !== undefined ? vMap05[oldSv["0_5"]] : oldSv["0_5"];
        } else {
            delete nextSv["0_4"];
        }

        // PULL
        if (oldSv["1_0"] === 1) nextSv["1_0"] = 2;
        else if (oldSv["1_0"] === 2) nextSv["1_0"] = 1;

        if (oldSv["1_3"] === 1) nextSv["1_3"] = 2;
        else if (oldSv["1_3"] === 2) nextSv["1_3"] = 1;

        // LEGS
        if (oldSv["2_1"] !== undefined) nextSv["2_2"] = oldSv["2_1"];
        else delete nextSv["2_2"];

        if (oldSv["2_2"] !== undefined) nextSv["2_3"] = oldSv["2_2"];
        else delete nextSv["2_3"];

        if (oldSv["2_3"] !== undefined) nextSv["2_5"] = oldSv["2_3"];
        else delete nextSv["2_5"];

        if (oldSv["2_4"] !== undefined) {
            const vMap24 = { 0: 0, 1: 2, 2: 1 };
            nextSv["2_6"] = vMap24[oldSv["2_4"]] !== undefined ? vMap24[oldSv["2_4"]] : oldSv["2_4"];
        } else {
            delete nextSv["2_6"];
        }

        delete nextSv["2_1"];
        delete nextSv["2_4"];

        // UPPER
        if (oldSv["3_5"] === 0) {
            nextSv["3_5"] = 2;
        } else {
            delete nextSv["3_5"];
        }

        data.selectedVariants = nextSv;
    }

    data.version = 7;
    return data;
}

function isValidOrderPermutation(arr, len) {
    if (!Array.isArray(arr) || arr.length !== len) return false;
    const seen = new Set();
    for (let i = 0; i < arr.length; i++) {
        const v = arr[i];
        if (!Number.isInteger(v) || v < 0 || v >= len || seen.has(v)) {
            return false;
        }
        seen.add(v);
    }
    return seen.size === len;
}

export function isValidWorkoutOrder(wIdx, arr) {
    const exercises = WORKOUTS[wIdx]?.exercises;
    if (!exercises || !isValidOrderPermutation(arr, exercises.length)) {
        return false;
    }
    for (let pos = 0; pos < exercises.length; pos++) {
        const defEx = exercises[pos];
        const curEx = exercises[arr[pos]];
        if (!defEx.orderGroup) {
            if (arr[pos] !== pos) return false;
        } else if (curEx?.orderGroup !== defEx.orderGroup) {
            return false;
        }
    }
    return true;
}

export function normalizeDB(data) {
    if (!data || typeof data !== "object") return createEmptyDB();
    migrateLegacyV5ToV6(data);
    migrateV6ToV7(data);
    if (!data.selectedVariants || typeof data.selectedVariants !== "object") {
        data.selectedVariants = {};
    }
    if (!data.sessionStartTimes || typeof data.sessionStartTimes !== "object") {
        data.sessionStartTimes = {};
    }
    Object.keys(data.sessionStartTimes).forEach(k => {
        const ts = data.sessionStartTimes[k];
        if (typeof ts !== "number" || !Number.isFinite(ts) || ts <= 0) {
            delete data.sessionStartTimes[k];
        }
    });
    if (!data.records || typeof data.records !== "object") {
        data.records = {};
    }
    if (!data.exerciseOrder || typeof data.exerciseOrder !== "object") {
        data.exerciseOrder = {};
    }
    WORKOUTS.forEach((w, wIdx) => {
        const def = getDefaultOrder(wIdx);
        const cur = data.exerciseOrder[wIdx];
        if (!isValidWorkoutOrder(wIdx, cur)) {
            data.exerciseOrder[wIdx] = def;
        }
        w.exercises.forEach((ex, origIdx) => {
            const svKey = `${wIdx}_${origIdx}`;
            if (svKey in data.selectedVariants) {
                const parsed = Number.parseInt(data.selectedVariants[svKey], 10);
                if (!Number.isInteger(parsed) || parsed < 0 || parsed >= ex.variants.length) {
                    data.selectedVariants[svKey] = 0;
                } else {
                    data.selectedVariants[svKey] = parsed;
                }
            }
        });
    });
    return data;
}

function loadInitialDatabase() {
    let localData = null;
    try {
        const raw = localStorage.getItem(DB_KEY);
        if (raw) localData = JSON.parse(raw);
    } catch (e) {
        console.warn("Erreur lecture localStorage:", e);
    }

    const embeddedData = window.__INITIAL_DB__ || null;
    if (embeddedData && (!localData || (embeddedData.updatedAt || 0) > (localData.updatedAt || 0))) {
        localData = JSON.parse(JSON.stringify(embeddedData));
        try {
            localStorage.setItem(DB_KEY, JSON.stringify(localData));
        } catch (e) {}
    }

    return normalizeDB(localData);
}

let db = loadInitialDatabase();

export function getDB() {
    return db;
}

export function setDB(newData) {
    db = normalizeDB(newData);
    saveDatabase(true);
    return db;
}

function saveToIndexedDB(stateObj) {
    if (!window.indexedDB) return;
    try {
        const req = indexedDB.open(IDB_NAME, 1);
        req.onupgradeneeded = function (e) {
            const idb = e.target.result;
            if (!idb.objectStoreNames.contains(IDB_STORE)) {
                idb.createObjectStore(IDB_STORE);
            }
        };
        req.onsuccess = function (e) {
            const idb = e.target.result;
            const tx = idb.transaction(IDB_STORE, "readwrite");
            tx.objectStore(IDB_STORE).put(stateObj, DB_KEY);
        };
    } catch (e) {
        console.warn("Erreur sauvegarde IndexedDB:", e);
    }
}

export function restoreFromIndexedDBIfNewer(onRestored) {
    if (!window.indexedDB) return;
    try {
        const req = indexedDB.open(IDB_NAME, 1);
        req.onupgradeneeded = function (e) {
            const idb = e.target.result;
            if (!idb.objectStoreNames.contains(IDB_STORE)) {
                idb.createObjectStore(IDB_STORE);
            }
        };
        req.onsuccess = function (e) {
            const idb = e.target.result;
            const tx = idb.transaction(IDB_STORE, "readonly");
            const getReq = tx.objectStore(IDB_STORE).get(DB_KEY);
            getReq.onsuccess = function () {
                const idbData = getReq.result;
                if (idbData && (idbData.updatedAt || 0) > (db.updatedAt || 0)) {
                    db = normalizeDB(idbData);
                    try {
                        localStorage.setItem(DB_KEY, JSON.stringify(db));
                    } catch (err) {}
                    if (typeof onRestored === "function") onRestored(db);
                }
            };
        };
    } catch (e) {
        console.warn("Erreur restauration IndexedDB:", e);
    }
}

export function saveDatabase(silent = true, showToastFn = null) {
    db.updatedAt = Date.now();
    try {
        localStorage.setItem(DB_KEY, JSON.stringify(db));
    } catch (e) {}
    saveToIndexedDB(db);
    scheduleAutoBackup(false);

    const dot = document.getElementById("save-dot");
    if (dot) {
        dot.style.transform = "scale(1.4)";
        setTimeout(() => {
            dot.style.transform = "scale(1)";
        }, 180);
    }
    if (!silent && typeof showToastFn === "function") {
        showToastFn("💾 Données enregistrées !");
    }
}

async function writeAutoBackupNow() {
    const capPlugins = window.Capacitor?.Plugins;
    if (!isCapacitorNative() || !capPlugins?.Filesystem) return false;

    const jsonStr = JSON.stringify(db, null, 2);
    try {
        await capPlugins.Filesystem.writeFile({
            path: AUTO_BACKUP_FILE,
            data: jsonStr,
            directory: "DOCUMENTS",
            encoding: "utf8",
            recursive: true
        });
        lastAutoBackupPath = AUTO_BACKUP_FILE;
        lastAutoBackupOk = true;
        return true;
    } catch (err) {
        // Fallback si un ancien fichier verrouille par Scoped Storage bloque l'ecriture directe
        const dateTag = new Date().toISOString().slice(0, 10);
        const fallbackPath = `${AUTO_BACKUP_DIR}/pplu-backup-${dateTag}.json`;
        try {
            await capPlugins.Filesystem.writeFile({
                path: fallbackPath,
                data: jsonStr,
                directory: "DOCUMENTS",
                encoding: "utf8",
                recursive: true
            });
            lastAutoBackupPath = fallbackPath;
            lastAutoBackupOk = true;
            return true;
        } catch (fallbackErr) {
            lastAutoBackupOk = false;
            return false;
        }
    }
}

function scheduleAutoBackup(immediate = false) {
    if (!isCapacitorNative()) return;
    if (autoBackupTimer) {
        clearTimeout(autoBackupTimer);
        autoBackupTimer = null;
    }
    if (immediate) {
        writeAutoBackupNow().catch(() => {});
    } else {
        autoBackupTimer = setTimeout(() => {
            autoBackupTimer = null;
            writeAutoBackupNow().catch(() => {});
        }, 1500);
    }
}

export async function flushAutoBackup() {
    if (!isCapacitorNative() || !db || !(db.updatedAt > 0)) return false;
    if (autoBackupTimer) {
        clearTimeout(autoBackupTimer);
        autoBackupTimer = null;
    }
    return writeAutoBackupNow();
}

export async function restoreFromAutoBackupIfNewer(onRestored) {
    const capPlugins = window.Capacitor?.Plugins;
    if (!isCapacitorNative() || !capPlugins?.Filesystem) return false;
    try {
        const res = await capPlugins.Filesystem.readFile({
            path: AUTO_BACKUP_FILE,
            directory: "DOCUMENTS",
            encoding: "utf8"
        });
        const raw = res?.data;
        if (!raw || typeof raw !== "string") return false;
        const parsed = JSON.parse(raw);
        if (parsed && typeof parsed === "object" && (parsed.updatedAt || 0) > (db.updatedAt || 0)) {
            db = normalizeDB(parsed);
            try {
                localStorage.setItem(DB_KEY, JSON.stringify(db));
            } catch (e) {}
            saveToIndexedDB(db);
            lastAutoBackupOk = true;
            if (typeof onRestored === "function") onRestored(db);
            return true;
        }
    } catch (e) {
        // Ignorer silencieusement (fichier inexistant ou inaccessible sous Scoped Storage)
    }
    return false;
}

export function getAutoBackupPath() {
    return `Documents/${lastAutoBackupPath}`;
}

export function isAutoBackupActive() {
    return lastAutoBackupOk;
}

/**
 * Détecte si l'application tourne dans le conteneur natif Capacitor (Android/iOS)
 */
export function isCapacitorNative() {
    return Boolean(
        window.Capacitor &&
        typeof window.Capacitor.isNativePlatform === "function" &&
        window.Capacitor.isNativePlatform()
    );
}

/**
 * Export / Partage JSON compatible Android WebView (Capacitor Filesystem + Share)
 * avec fallback Web Share API et téléchargement <a download> sur PC.
 */
export async function shareOrDownloadJSON(showToastFn) {
    saveDatabase(true);
    const jsonStr = JSON.stringify(db, null, 2);
    const dateTag = new Date().toISOString().slice(0, 10);
    const fileName = `pplu-performances-${dateTag}.json`;

    // 1. Mode Natif Android via @capacitor/filesystem & @capacitor/share
    const capPlugins = window.Capacitor?.Plugins;
    if (isCapacitorNative() && capPlugins?.Filesystem && capPlugins?.Share) {
        try {
            const writeResult = await capPlugins.Filesystem.writeFile({
                path: fileName,
                data: jsonStr,
                directory: "CACHE",
                encoding: "utf8"
            });
            await capPlugins.Share.share({
                title: "Sauvegarde PPLU Basic-Fit",
                text: `Sauvegarde des performances PPLU (${dateTag})`,
                url: writeResult.uri,
                files: [writeResult.uri],
                dialogTitle: "Exporter / Partager la sauvegarde JSON"
            });
            if (showToastFn) showToastFn("📤 Partage Android ouvert !");
            return;
        } catch (err) {
            // Si l'utilisateur annule la boîte de dialogue de partage, on ne déclenche pas d'erreur
            if (err && /cancel/i.test(String(err.message || err))) {
                return;
            }
            console.warn("Fallback partage JSON après erreur Capacitor:", err);
        }
    }

    // 2. Fallback Web Share API Level 2 (navigateurs mobiles compatibles)
    const blob = new Blob([jsonStr], { type: "application/json;charset=utf-8" });
    if (navigator.canShare) {
        try {
            const file = new File([blob], fileName, { type: "application/json" });
            if (navigator.canShare({ files: [file] })) {
                await navigator.share({
                    title: "Sauvegarde PPLU Basic-Fit",
                    files: [file]
                });
                if (showToastFn) showToastFn("📤 Partage JSON ouvert !");
                return;
            }
        } catch (e) {
            if (e && e.name === "AbortError") return;
        }
    }

    // 3. Fallback standard Navigateur Desktop (<a download>)
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = fileName;
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
    setTimeout(() => URL.revokeObjectURL(url), 1500);
    if (showToastFn) showToastFn("📤 Fichier .JSON téléchargé !");
}

/**
 * Import d'une chaîne JSON ou d'un ancien fichier .HTML auto-porteur
 */
export function importDatabaseFromJSONString(rawInput, onSuccess, showToastFn) {
    if (!rawInput || !rawInput.trim()) {
        if (showToastFn) showToastFn("⚠️ Fichier ou code JSON vide");
        return false;
    }
    let jsonCandidate = rawInput.trim();

    // Si l'utilisateur importe un ancien fichier .html auto-porteur contenant window.__INITIAL_DB__ = {...};
    const htmlMatch = jsonCandidate.match(/window\.__INITIAL_DB__\s*=\s*(\{[\s\S]*?\});\s*<\/script>/i);
    if (htmlMatch && htmlMatch[1]) {
        jsonCandidate = htmlMatch[1];
    }

    try {
        const parsed = JSON.parse(jsonCandidate);
        if (!parsed || typeof parsed !== "object" || (!parsed.records && !parsed.selectedVariants)) {
            if (showToastFn) showToastFn("❌ Format de sauvegarde invalide");
            return false;
        }
        db = normalizeDB(parsed);
        saveDatabase(true);
        if (typeof onSuccess === "function") onSuccess(db);
        if (showToastFn) showToastFn("✅ Ancienne sauvegarde importée et migrée !");
        return true;
    } catch (e) {
        if (showToastFn) showToastFn("❌ Code JSON invalide ou corrompu");
        return false;
    }
}

export function handleJSONFileInput(event, onSuccess, showToastFn) {
    const file = event?.target?.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = function (e) {
        const content = e.target?.result;
        importDatabaseFromJSONString(String(content || ""), onSuccess, showToastFn);
        event.target.value = "";
    };
    reader.onerror = function () {
        if (showToastFn) showToastFn("❌ Erreur lors de la lecture du fichier");
    };
    reader.readAsText(file);
}

export async function copyBackupToClipboard(showToastFn) {
    saveDatabase(true);
    const jsonStr = JSON.stringify(db);
    try {
        if (navigator.clipboard && navigator.clipboard.writeText) {
            await navigator.clipboard.writeText(jsonStr);
            if (showToastFn) showToastFn("📋 Code de sauvegarde copié !");
            return true;
        }
    } catch (e) {}

    // Fallback textarea pour WebView ancienne
    const ta = document.createElement("textarea");
    ta.value = jsonStr;
    ta.style.position = "fixed";
    ta.style.opacity = "0";
    document.body.appendChild(ta);
    ta.select();
    try {
        document.execCommand("copy");
        if (showToastFn) showToastFn("📋 Code de sauvegarde copié !");
    } catch (err) {
        if (showToastFn) showToastFn("⚠️ Impossible de copier automatiquement");
    }
    document.body.removeChild(ta);
    return true;
}
