/* =========================================================================
   LOGIQUE MÉTIER D'ENTRAÎNEMENT — SÉRIES, VALIDATION ✓ + AUTO-CHRONO,
   SURCHARGE PROGRESSIVE (DOUBLE PROGRESSION), VARIANTES & MODE SCREEN
   ========================================================================= */

import { WORKOUTS } from "../data/program.js";
import { getDB, getDefaultOrder, isValidWorkoutOrder, saveDatabase } from "../store/storage.js";
import { hapticTap, startRestTimer } from "./timer.js";

const openHistoryDrawers = {};
const openWarmupDrawers = {};

function roundGymWeight(val) {
    if (Number.isNaN(val) || val <= 0) return 0;
    if (val < 20) return Math.max(1, Math.round(val));
    return Math.round(val / 2.5) * 2.5;
}

/* =========================================================================
   GESTION DES POULIES SIMPLE (1:1) / DOUBLE (2:1) & CONVERSION AUTO ×2 / ÷2
   ========================================================================= */
export function isPulleyVariant(wIdx, origIdx, vIdx) {
    const ex = WORKOUTS[wIdx]?.exercises?.[origIdx];
    const variant = ex?.variants?.[vIdx];
    if (!variant) return false;
    return /poulie|tirage vertical|câble/i.test(`${variant.name} ${variant.grip}`);
}

export function getPulleyRatio(wIdx, origIdx, vIdx) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    return rec.pulleyRatio === 2 ? 2 : 1;
}

export function getLastPulleyRatio(wIdx, origIdx, vIdx) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    return rec.lastPulleyRatio === 2 ? 2 : 1;
}

export function convertPulleyWeight(kgStr, fromRatio, toRatio) {
    const raw = String(kgStr ?? "").trim();
    if (!raw || fromRatio === toRatio) return raw;
    const val = Number.parseFloat(raw.replace(",", "."));
    if (Number.isNaN(val) || val <= 0) return raw;
    const converted = (val * toRatio) / fromRatio;
    const rounded = Math.round(converted * 2) / 2;
    return String(rounded);
}

export function formatConvertedSetsSummary(setsArray, fromRatio, toRatio) {
    if (!setsArray || !setsArray.length) return "";
    if (fromRatio === toRatio) return formatSetsSummary(setsArray);
    const mapped = setsArray.map(s => ({
        kg: convertPulleyWeight(s.kg, fromRatio, toRatio),
        reps: s.reps
    }));
    return formatSetsSummary(mapped);
}

export function setPulleyRatio(wIdx, origIdx, vIdx, ratio, onRender, showToastFn) {
    hapticTap(8);
    const rec = getRecord(wIdx, origIdx, vIdx);
    const prevRatio = rec.pulleyRatio === 2 ? 2 : 1;
    const normalized = ratio === 2 ? 2 : 1;
    if (prevRatio === normalized) return;
    rec.pulleyRatio = normalized;

    let convertedCount = 0;
    if (Array.isArray(rec.currentSets)) {
        rec.currentSets.forEach(s => {
            if (!s) return;
            const rawKg = String(s.kg ?? "").trim();
            if (rawKg !== "") {
                const nextKg = convertPulleyWeight(rawKg, prevRatio, normalized);
                if (nextKg !== rawKg) {
                    s.kg = nextKg;
                    convertedCount++;
                }
            }
        });
    }

    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") {
        const suffix = convertedCount > 0 ? " (saisie convertie)" : "";
        showToastFn(
            normalized === 2
                ? `⚙️ Poulie Double (2:1) • Charges adaptées ×2${suffix}`
                : `⚙️ Poulie Simple (1:1) • Charge directe${suffix}`
        );
    }
}

export function isWarmupDrawerOpen(wIdx, origIdx, vIdx) {
    return Boolean(openWarmupDrawers[`${wIdx}_${origIdx}_${vIdx}`]);
}

export function toggleWarmupDrawer(wIdx, origIdx, vIdx, onRender) {
    hapticTap(8);
    const k = `${wIdx}_${origIdx}_${vIdx}`;
    openWarmupDrawers[k] = !openWarmupDrawers[k];
    if (typeof onRender === "function") onRender();
}

/**
 * Calcule le protocole d'échauffement optimal sans fatigue :
 * - 1er exercice de la séance (ou 1er exo d'un groupe antagoniste froid) : 2 paliers courts (50% x 6-8 + 80% x 2-3)
 * - Exercices suivants (muscle et tendon déjà chauds) : 1 micro-série optionnelle de calibrage (70% x 3-4)
 */
export function getWarmupPlan(wIdx, origIdx, vIdx, posIdx) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    const isPulley = isPulleyVariant(wIdx, origIdx, vIdx);
    const curRatio = isPulley ? getPulleyRatio(wIdx, origIdx, vIdx) : 1;
    const lastRatio = isPulley ? getLastPulleyRatio(wIdx, origIdx, vIdx) : 1;

    const curKgStr = String(rec.currentSets[0]?.kg || "").replace(",", ".").trim();
    const rawLastKg = String(rec.lastSets[0]?.kg || "").trim();
    const convertedLastKg = isPulley
        ? convertPulleyWeight(rawLastKg, lastRatio, curRatio)
        : rawLastKg;
    const lastKgStr = String(convertedLastKg || "").replace(",", ".").trim();
    const refKg = Number.parseFloat(curKgStr) || Number.parseFloat(lastKgStr) || 0;

    // Groupe musculaire froid : 1er exo de la séance, ou 1er exo Chaîne postérieure (Legs pos 1), ou 1er exo Pecs/Dos en Upper (origIdx 0 ou 1)
    const isColdMuscle =
        posIdx === 0 ||
        (wIdx === 2 && origIdx === 1) ||
        (wIdx === 3 && (origIdx === 0 || origIdx === 1));

    if (isColdMuscle) {
        const w50 = refKg > 0 ? `${roundGymWeight(refKg * 0.5)} kg` : "50 % charge";
        const w80 = refKg > 0 ? `${roundGymWeight(refKg * 0.8)} kg` : "80 % charge";
        return {
            isCold: true,
            title: "🔥 Protocole Chauffe à Froid (2 paliers • Zéro fatigue)",
            subtitle: refKg > 0
                ? `Calculé sur ta charge de travail de ${refKg} kg :`
                : "Saisis ta charge en S1 pour le calcul exact en kg :",
            steps: [
                {
                    badge: "Chauffe 1 (50%)",
                    load: `${w50} × 6-8 reps`,
                    desc: "Synovie articulaire & vascularisation",
                    restLabel: "⏱️ Repos 45s",
                    restSec: 45
                },
                {
                    badge: "Chauffe 2 (80%)",
                    load: `${w80} × 2-3 reps MAX`,
                    desc: "Réveil nerveux & tendineux (zéro acide lactique)",
                    restLabel: "⏱️ Repos 1m30",
                    restSec: 90
                }
            ]
        };
    }

    const w70 = refKg > 0 ? `${roundGymWeight(refKg * 0.7)} kg` : "70 % charge";
    return {
        isCold: false,
        title: "⚡ Muscle déjà chaud (Calibrage optionnel)",
        subtitle: "Tes tendons et ton système nerveux sont déjà chauds. Ne te fatigue pas :",
        steps: [
            {
                badge: "Calibrage (70%)",
                load: `${w70} × 3-4 reps`,
                desc: "Optionnel : juste pour sentir la trajectoire et valider le réglage",
                restLabel: "⏱️ Repos 1m00",
                restSec: 60
            }
        ]
    };
}

/* =========================================================================
   PROGRESSION DE LA SÉANCE EN DIRECT & DURÉE ÉCOULÉE
   ========================================================================= */
const SESSION_STALE_MS = 12 * 60 * 60 * 1000;

export function ensureSessionTimerStarted(wIdx) {
    const db = getDB();
    if (!db.sessionStartTimes) db.sessionStartTimes = {};
    const existing = db.sessionStartTimes[wIdx];
    const now = Date.now();
    if (!existing || typeof existing !== "number" || !Number.isFinite(existing) || existing <= 0 || now - existing > SESSION_STALE_MS) {
        db.sessionStartTimes[wIdx] = now;
    }
}

export function resetSessionTimer(wIdx, onRender, showToastFn) {
    hapticTap(10);
    const db = getDB();
    if (db.sessionStartTimes) {
        delete db.sessionStartTimes[wIdx];
    }
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") showToastFn("⏱️ Durée de séance réinitialisée");
}

export function getWorkoutSessionStats(wIdx) {
    if (wIdx < 0 || wIdx > 3) return null;
    const db = getDB();
    const w = WORKOUTS[wIdx];
    let doneSets = 0;
    let totalSets = 0;
    let hasAnyActivity = false;

    w.exercises.forEach((ex, origIdx) => {
        const vIdx = getVarIdx(wIdx, origIdx);
        const rec = getRecord(wIdx, origIdx, vIdx);
        totalSets += ex.numSets;
        for (let i = 0; i < ex.numSets; i++) {
            const s = rec.currentSets[i];
            if (!s) continue;
            const hasKg = String(s.kg || "").trim() !== "";
            const hasReps = String(s.reps || "").trim() !== "";
            if (s.done || hasKg || hasReps) {
                hasAnyActivity = true;
            }
            if (Boolean(s.done)) {
                doneSets++;
            }
        }
    });

    const pct = totalSets > 0 ? Math.min(100, Math.round((doneSets / totalSets) * 100)) : 0;
    const startTs = db.sessionStartTimes?.[wIdx] || null;
    let elapsedMin = null;
    if (!hasAnyActivity) {
        if (db.sessionStartTimes?.[wIdx]) {
            delete db.sessionStartTimes[wIdx];
        }
    } else if (typeof startTs === "number" && Number.isFinite(startTs) && startTs > 0) {
        const elapsedMs = Date.now() - startTs;
        if (elapsedMs >= 0 && elapsedMs <= SESSION_STALE_MS) {
            elapsedMin = Math.max(1, Math.floor(elapsedMs / 60000));
        }
    }

    return { doneSets, totalSets, pct, elapsedMin };
}

export function updateWorkoutProgressDOM(wIdx) {
    const stats = getWorkoutSessionStats(wIdx);
    if (!stats) return;
    const lblEl = document.getElementById("session-progress-lbl");
    const barEl = document.getElementById("session-progress-fill");
    const durEl = document.getElementById("session-duration-pill");
    if (lblEl) {
        lblEl.textContent = `📊 ${stats.doneSets} / ${stats.totalSets} séries (${stats.pct} %)`;
    }
    if (barEl) {
        barEl.style.width = `${stats.pct}%`;
    }
    if (durEl) {
        if (stats.elapsedMin !== null) {
            durEl.style.display = "inline-flex";
            const txt = durEl.querySelector(".dur-txt");
            if (txt) txt.textContent = `⏱️ ${stats.elapsedMin} min`;
        } else {
            durEl.style.display = "none";
        }
    }
}

export function getVarIdx(wIdx, origIdx) {
    const db = getDB();
    return db.selectedVariants[`${wIdx}_${origIdx}`] || 0;
}

export function setVariant(wIdx, origIdx, vIdx, onRender) {
    hapticTap(8);
    const db = getDB();
    db.selectedVariants[`${wIdx}_${origIdx}`] = vIdx;
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
}

export function getWorkoutOrder(wIdx) {
    const db = getDB();
    if (!isValidWorkoutOrder(wIdx, db.exerciseOrder[wIdx])) {
        db.exerciseOrder[wIdx] = getDefaultOrder(wIdx);
    }
    return db.exerciseOrder[wIdx];
}

export function isCustomOrder(wIdx) {
    return getWorkoutOrder(wIdx).some((val, idx) => val !== idx);
}

export function isExerciseOrderLocked(wIdx, origIdx) {
    return !WORKOUTS[wIdx]?.exercises?.[origIdx]?.orderGroup;
}

export function canMoveExerciseOrder(wIdx, posIdx, dir) {
    const ord = getWorkoutOrder(wIdx);
    const target = posIdx + dir;
    if (posIdx < 0 || posIdx >= ord.length || target < 0 || target >= ord.length) {
        return false;
    }
    const exercises = WORKOUTS[wIdx]?.exercises || [];
    const exA = exercises[ord[posIdx]];
    const exB = exercises[ord[target]];
    return Boolean(exA?.orderGroup && exA.orderGroup === exB?.orderGroup);
}

export function moveExerciseOrder(wIdx, posIdx, dir, onRender, showToastFn) {
    if (!canMoveExerciseOrder(wIdx, posIdx, dir)) return;
    const ord = getWorkoutOrder(wIdx);
    const target = posIdx + dir;
    hapticTap(12);
    const tmp = ord[posIdx];
    ord[posIdx] = ord[target];
    ord[target] = tmp;
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") showToastFn("↕️ Ordre des exercices ajusté");
}

export function resetWorkoutOrder(wIdx, onRender, showToastFn) {
    hapticTap(12);
    const db = getDB();
    db.exerciseOrder[wIdx] = getDefaultOrder(wIdx);
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") showToastFn("↺ Ordre initial rétabli");
}

export function getRecord(wIdx, origIdx, vIdx) {
    const db = getDB();
    const key = `${wIdx}_${origIdx}_${vIdx}`;
    const numSets = WORKOUTS[wIdx].exercises[origIdx].numSets;
    if (!db.records[key]) {
        db.records[key] = {
            currentSets: Array.from({ length: numSets }, () => ({ kg: "", reps: "", done: false })),
            lastSets: Array.from({ length: numSets }, () => ({ kg: "", reps: "" })),
            lastDate: null,
            note: "",
            history: []
        };
    }
    const rec = db.records[key];
    if (!Array.isArray(rec.currentSets)) rec.currentSets = [];
    if (!Array.isArray(rec.lastSets)) rec.lastSets = [];
    if (!Array.isArray(rec.history)) rec.history = [];
    if (typeof rec.note !== "string") rec.note = "";

    while (rec.currentSets.length < numSets) rec.currentSets.push({ kg: "", reps: "", done: false });
    while (rec.lastSets.length < numSets) rec.lastSets.push({ kg: "", reps: "" });

    // Normalise à numSets (3 séries effectives)
    if (rec.currentSets.length > numSets) rec.currentSets = rec.currentSets.slice(0, numSets);
    if (rec.lastSets.length > numSets) rec.lastSets = rec.lastSets.slice(0, numSets);

    return rec;
}

export function formatSetsSummary(setsArray) {
    if (!setsArray || !setsArray.length) return "";
    const parts = [];
    setsArray.forEach((s, idx) => {
        const kg = (s.kg || "").toString().trim();
        const reps = (s.reps || "").toString().trim();
        if (kg !== "" || reps !== "") {
            parts.push(`S${idx + 1}: ${kg || "0"}kg×${reps || "0"}`);
        }
    });
    return parts.join(" • ");
}

export function hasAnySetData(setsArray) {
    if (!setsArray) return false;
    return setsArray.some(
        s => (s.kg && s.kg.toString().trim() !== "") || (s.reps && s.reps.toString().trim() !== "") || s.done
    );
}

/**
 * Analyse la dernière séance par rapport à la fourchette cible (Double Progression)
 */
export function getProgressionAdvice(wIdx, origIdx, vIdx) {
    const ex = WORKOUTS[wIdx].exercises[origIdx];
    const rec = getRecord(wIdx, origIdx, vIdx);
    const activeLastSets = rec.lastSets.slice(0, ex.numSets);
    if (!hasAnySetData(activeLastSets)) return null;

    const repMin = ex.repMin || 8;
    const repMax = ex.repMax || 10;

    const validSets = activeLastSets.filter(s => {
        const r = Number.parseInt(String(s.reps || "").trim(), 10);
        return !Number.isNaN(r) && r > 0;
    });

    if (validSets.length === 0) return null;

    const allHitMax =
        validSets.length >= ex.numSets &&
        validSets.every(s => Number.parseInt(String(s.reps).trim(), 10) >= repMax);

    const firstKgRaw = isPulleyVariant(wIdx, origIdx, vIdx)
        ? convertPulleyWeight(
              activeLastSets[0]?.kg,
              getLastPulleyRatio(wIdx, origIdx, vIdx),
              getPulleyRatio(wIdx, origIdx, vIdx)
          )
        : String(activeLastSets[0]?.kg || "");
    const firstKg = Number.parseFloat(String(firstKgRaw || "").replace(",", ".").trim());
    const curRatio = isPulleyVariant(wIdx, origIdx, vIdx) ? getPulleyRatio(wIdx, origIdx, vIdx) : 1;
    const stepKg = curRatio === 2 ? 5 : 2.5;

    if (allHitMax) {
        const nextKgVal = !Number.isNaN(firstKg) && firstKg > 0 ? Math.round((firstKg + stepKg) * 2) / 2 : null;
        const nextKgStr = nextKgVal !== null ? `${nextKgVal} kg` : `+${stepKg} kg`;
        return {
            type: "up_weight",
            text: `🚀 Objectif : Monte à ${nextKgStr} (vise ${repMin} reps)`
        };
    }

    return {
        type: "up_reps",
        text: `🎯 Objectif : Garde la charge & vise +1 rep (cible ${repMax})`
    };
}

export function getScreenModePerfString(wIdx, origIdx, vIdx) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    const curStr = formatSetsSummary(rec.currentSets);
    if (curStr) return `🔥 Aujourd'hui : ${curStr}`;
    const lastStr = formatSetsSummary(rec.lastSets);
    if (lastStr) {
        const isPulley = isPulleyVariant(wIdx, origIdx, vIdx);
        const curRatio = isPulley ? getPulleyRatio(wIdx, origIdx, vIdx) : 1;
        const lastRatio = isPulley ? getLastPulleyRatio(wIdx, origIdx, vIdx) : 1;
        if (isPulley && curRatio !== lastRatio) {
            const convStr = formatConvertedSetsSummary(rec.lastSets, lastRatio, curRatio);
            return `🎯 Équiv. ${curRatio}:1 (${lastRatio}:1→${curRatio}:1) : ${convStr}`;
        }
        const ratioTag = isPulley ? ` • ${lastRatio}:1` : "";
        return `🎯 Dernière (${rec.lastDate || "Archivée"}${ratioTag}) : ${lastStr}`;
    }
    return "🎯 Aucune série enregistrée";
}

export function handleSetInput(wIdx, origIdx, vIdx, sIdx, field, value) {
    const ex = WORKOUTS[wIdx].exercises[origIdx];
    const rec = getRecord(wIdx, origIdx, vIdx);
    rec.currentSets[sIdx][field] = value;

    if (String(value || "").trim() !== "") {
        ensureSessionTimerStarted(wIdx);
    }

    // Si l'utilisateur modifie les KG de S1, on met à jour le placeholder des séries suivantes si elles sont vides
    if (field === "kg" && sIdx === 0) {
        const cleanVal = value.trim();
        const isPulley = isPulleyVariant(wIdx, origIdx, vIdx);
        const curRatio = isPulley ? getPulleyRatio(wIdx, origIdx, vIdx) : 1;
        const lastRatio = isPulley ? getLastPulleyRatio(wIdx, origIdx, vIdx) : 1;
        for (let i = 1; i < ex.numSets; i++) {
            const nextInp = document.getElementById(`inp-kg-${wIdx}-${origIdx}-${i}`);
            if (nextInp && !rec.currentSets[i].kg) {
                const rawLast = rec.lastSets[i]?.kg || "";
                const fallbackPh = rawLast
                    ? isPulley
                        ? convertPulleyWeight(rawLast, lastRatio, curRatio)
                        : rawLast
                    : "kg";
                nextInp.placeholder = cleanVal || fallbackPh;
            }
        }
    }

    saveDatabase(true);
    updateWorkoutProgressDOM(wIdx);

    const scEl = document.getElementById(`sc-summary-${wIdx}-${origIdx}`);
    if (scEl) {
        scEl.textContent = getScreenModePerfString(wIdx, origIdx, vIdx);
    }
}

/**
 * Valide une série (bouton ✓) :
 * - Remplit automatiquement KG/REPS si les champs sont vides (depuis la série précédente ou la dernière séance)
 * - Marque visuellement la boîte en vert
 * - Lance automatiquement le chronomètre de repos de l'exercice
 */
export function toggleSetDone(wIdx, origIdx, vIdx, sIdx, onRender, showToastFn) {
    const ex = WORKOUTS[wIdx].exercises[origIdx];
    const rec = getRecord(wIdx, origIdx, vIdx);
    const curSet = rec.currentSets[sIdx];
    if (!curSet) return;

    if (!curSet.done) {
        curSet.done = true;
        ensureSessionTimerStarted(wIdx);

        // Auto-complétion intelligente si le champ KG est vide
        if (!String(curSet.kg || "").trim()) {
            const prevSetKg = sIdx > 0 ? String(rec.currentSets[sIdx - 1]?.kg || "").trim() : "";
            const rawLastKg = String(rec.lastSets[sIdx]?.kg || rec.lastSets[0]?.kg || "").trim();
            const isPulley = isPulleyVariant(wIdx, origIdx, vIdx);
            const lastSetKg = isPulley
                ? convertPulleyWeight(rawLastKg, getLastPulleyRatio(wIdx, origIdx, vIdx), getPulleyRatio(wIdx, origIdx, vIdx))
                : rawLastKg;
            if (prevSetKg) {
                curSet.kg = prevSetKg;
            } else if (lastSetKg) {
                curSet.kg = lastSetKg;
            }
        }

        // Auto-complétion intelligente si le champ REPS est vide
        if (!String(curSet.reps || "").trim()) {
            const lastSetReps = String(rec.lastSets[sIdx]?.reps || "").trim();
            const prevSetReps = sIdx > 0 ? String(rec.currentSets[sIdx - 1]?.reps || "").trim() : "";
            if (lastSetReps) {
                curSet.reps = lastSetReps;
            } else if (prevSetReps) {
                curSet.reps = prevSetReps;
            } else if (ex.repMin) {
                curSet.reps = String(ex.repMin);
            }
        }

        saveDatabase(true);
        if (typeof onRender === "function") onRender();

        // Lancement automatique du chronomètre de repos de l'exercice
        startRestTimer(ex.restSec);
        if (typeof showToastFn === "function") {
            showToastFn(`✅ Série S${sIdx + 1} validée • Repos ${ex.rest} lancé !`);
        }
    } else {
        hapticTap(8);
        curSet.done = false;
        saveDatabase(true);
        if (typeof onRender === "function") onRender();
    }
}

export function handleNoteInput(wIdx, origIdx, vIdx, value) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    rec.note = value;
    saveDatabase(true);

    const scNoteEl = document.getElementById(`sc-note-${wIdx}-${origIdx}`);
    if (scNoteEl) {
        const t = value.trim();
        scNoteEl.textContent = t ? `📝 Réglage : ${t}` : "";
        scNoteEl.style.display = t ? "block" : "none";
    }
}

export function prefillFromLastSession(wIdx, origIdx, vIdx, onRender, showToastFn) {
    const ex = WORKOUTS[wIdx].exercises[origIdx];
    const rec = getRecord(wIdx, origIdx, vIdx);
    if (!hasAnySetData(rec.lastSets)) {
        if (typeof showToastFn === "function") {
            showToastFn("Aucune séance précédente pour cette variante");
        }
        return;
    }
    hapticTap(15);
    const isPulley = isPulleyVariant(wIdx, origIdx, vIdx);
    const curRatio = isPulley ? getPulleyRatio(wIdx, origIdx, vIdx) : 1;
    const lastRatio = isPulley ? getLastPulleyRatio(wIdx, origIdx, vIdx) : 1;
    const converted = isPulley && curRatio !== lastRatio;

    for (let idx = 0; idx < ex.numSets; idx++) {
        const s = rec.lastSets[idx] || { kg: "", reps: "" };
        rec.currentSets[idx] = {
            kg: isPulley ? convertPulleyWeight(s.kg || "", lastRatio, curRatio) : s.kg || "",
            reps: s.reps || "",
            done: rec.currentSets[idx]?.done || false
        };
    }
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") {
        showToastFn(
            converted
                ? `⚡ Charges pré-remplies (converties ${lastRatio}:1 → ${curRatio}:1) !`
                : "⚡ Charges pré-remplies !"
        );
    }
}

export function clearCurrentExerciseSets(wIdx, origIdx, vIdx, onRender, showToastFn) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    const numSets = WORKOUTS[wIdx].exercises[origIdx].numSets;
    rec.currentSets = Array.from({ length: numSets }, () => ({ kg: "", reps: "", done: false }));
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") showToastFn("🗑️ Saisie du jour effacée");
}

export function isHistoryDrawerOpen(wIdx, origIdx, vIdx) {
    return Boolean(openHistoryDrawers[`${wIdx}_${origIdx}_${vIdx}`]);
}

export function toggleHistoryDrawer(wIdx, origIdx, vIdx, onRender) {
    const k = `${wIdx}_${origIdx}_${vIdx}`;
    openHistoryDrawers[k] = !openHistoryDrawers[k];
    if (typeof onRender === "function") onRender();
}

export function restoreHistoryEntry(wIdx, origIdx, vIdx, hIdx, onRender, showToastFn) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    const entry = rec.history[hIdx];
    if (!entry || !Array.isArray(entry.sets)) return;
    hapticTap(15);
    const isPulley = isPulleyVariant(wIdx, origIdx, vIdx);
    const curRatio = isPulley ? getPulleyRatio(wIdx, origIdx, vIdx) : 1;
    const entryRatio = entry.pulleyRatio === 2 ? 2 : 1;
    const converted = isPulley && curRatio !== entryRatio;

    entry.sets.forEach((s, idx) => {
        if (rec.currentSets[idx]) {
            rec.currentSets[idx] = {
                kg: isPulley ? convertPulleyWeight(s.kg || "", entryRatio, curRatio) : s.kg || "",
                reps: s.reps || "",
                done: false
            };
        }
    });
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") {
        showToastFn(
            converted
                ? `⚡ Séance du ${entry.date} copiée (${entryRatio}:1 → ${curRatio}:1)`
                : `⚡ Séance du ${entry.date} copiée`
        );
    }
}

export function deleteHistoryEntry(wIdx, origIdx, vIdx, hIdx, onRender, showToastFn) {
    const rec = getRecord(wIdx, origIdx, vIdx);
    rec.history.splice(hIdx, 1);
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") showToastFn("🗑️ Historique mis à jour");
}

export function getArchivePreview(wIdx) {
    if (wIdx < 0 || wIdx > 3) {
        return { filledExercises: 0, doneSets: 0, totalSets: 0 };
    }
    const w = WORKOUTS[wIdx];
    let filledExercises = 0;
    let doneSets = 0;
    let totalSets = 0;

    w.exercises.forEach((ex, origIdx) => {
        const vIdx = getVarIdx(wIdx, origIdx);
        const rec = getRecord(wIdx, origIdx, vIdx);
        const activeCurrent = rec.currentSets.slice(0, ex.numSets);
        totalSets += ex.numSets;

        let exHasFilled = false;
        activeCurrent.forEach(s => {
            if (!s) return;
            const hasKg = String(s.kg || "").trim() !== "";
            const hasReps = String(s.reps || "").trim() !== "";
            if (hasKg || hasReps) {
                exHasFilled = true;
            }
            if (Boolean(s.done)) {
                doneSets++;
            }
        });
        if (exHasFilled) {
            filledExercises++;
        }
    });

    return { filledExercises, doneSets, totalSets };
}

export function archiveWorkoutSession(wIdx, onRender, showToastFn) {
    if (wIdx < 0 || wIdx > 3) return;
    const w = WORKOUTS[wIdx];
    const todayStr = new Date().toLocaleDateString("fr-FR", {
        day: "2-digit",
        month: "2-digit",
        year: "2-digit"
    });
    let archivedCount = 0;

    w.exercises.forEach((ex, origIdx) => {
        const vIdx = getVarIdx(wIdx, origIdx);
        const rec = getRecord(wIdx, origIdx, vIdx);
        const activeCurrent = rec.currentSets.slice(0, ex.numSets);
        const hasFilledSet = activeCurrent.some(
            s => (s.kg && String(s.kg).trim() !== "") || (s.reps && String(s.reps).trim() !== "")
        );

        if (hasFilledSet) {
            const newLastSets = Array.from({ length: ex.numSets }, (_, sIdx) => {
                const s = activeCurrent[sIdx] || {};
                return {
                    kg: (s.kg || "").toString().trim(),
                    reps: (s.reps || "").toString().trim()
                };
            });
            rec.lastSets = newLastSets;
            const snapshotSets = newLastSets.map(s => ({ kg: s.kg, reps: s.reps }));

            const isPulley = isPulleyVariant(wIdx, origIdx, vIdx);
            const curRatio = isPulley ? getPulleyRatio(wIdx, origIdx, vIdx) : undefined;
            if (isPulley) {
                rec.lastPulleyRatio = curRatio;
            }

            rec.lastDate = todayStr;
            const historyItem = { date: todayStr, sets: snapshotSets };
            if (isPulley) {
                historyItem.pulleyRatio = curRatio;
            }
            rec.history.unshift(historyItem);
            if (rec.history.length > 15) rec.history = rec.history.slice(0, 15);
            rec.currentSets = Array.from({ length: ex.numSets }, () => ({
                kg: "",
                reps: "",
                done: false
            }));
            archivedCount++;
        }
    });

    if (archivedCount === 0) {
        if (typeof showToastFn === "function") {
            showToastFn("⚠️ Saisissez ou validez au moins une série avant d'archiver");
        }
        return;
    }

    const db = getDB();
    if (db.sessionStartTimes) {
        delete db.sessionStartTimes[wIdx];
    }

    hapticTap(25);
    saveDatabase(true);
    if (typeof onRender === "function") onRender();
    if (typeof showToastFn === "function") {
        showToastFn(`✅ Séance ${w.shortTab} archivée (${archivedCount} exo(s)) !`);
    }
}

export function toggleScreenMode(showToastFn) {
    hapticTap(10);
    document.body.classList.toggle("screen-mode");
    const btn = document.getElementById("screenModeBtn");
    if (document.body.classList.contains("screen-mode")) {
        if (btn) btn.className = "btn-top-action active";
        if (typeof showToastFn === "function") showToastFn("📱 Mode Screen 1 écran activé");
    } else {
        if (btn) btn.className = "btn-top-action";
    }
}
