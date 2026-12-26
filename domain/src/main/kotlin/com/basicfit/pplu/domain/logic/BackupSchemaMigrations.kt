package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import com.basicfit.pplu.domain.program.PpluProgram

/**
 * Migrations de schéma JSON historiques (v5 -> v6 -> v7 -> v8 -> v9).
 */
internal object BackupSchemaMigrations {

    fun migrateToLatest(snapshot: BackupSnapshot): BackupSnapshot =
        migrateV8ToV9(migrateV7ToV8(migrateV6ToV7(migrateLegacyV5ToV6(snapshot))))

    fun migrateLegacyV5ToV6(snapshot: BackupSnapshot): BackupSnapshot {
        if (snapshot.version >= 6) {
            return snapshot
        }

        val oldRec = snapshot.records
        val newRec = oldRec.toMutableMap()

        // 1. PUSH : inversion Ex 1 (Haut Pecs) <-> Ex 2 (Shoulder Press) + Écarté poulie en Principal
        remapRecordKeys(
            oldRec,
            newRec,
            listOf(
                "0_2_0" to "0_1_0",
                "0_2_1" to "0_1_1",
                "0_2_2" to "0_1_2",
                "0_1_1" to "0_2_0",
                "0_1_0" to "0_2_1",
                "0_1_2" to "0_2_2"
            )
        )

        // 2. PULL : inversion V1 <-> V2 sur Tirage vertical (Ex 0)
        remapRecordKeys(
            oldRec,
            newRec,
            listOf(
                "1_0_1" to "1_0_2",
                "1_0_2" to "1_0_1"
            )
        )

        // 3. UPPER : Développé incliné haltères passé en Principal (0 <-> 2) & Élévations latérales (1 <-> 2)
        remapRecordKeys(
            oldRec,
            newRec,
            listOf(
                "3_0_0" to "3_0_2",
                "3_0_2" to "3_0_0",
                "3_4_1" to "3_4_2",
                "3_4_2" to "3_4_1"
            )
        )

        val nextSv = snapshot.selectedVariants.toMutableMap()
        if (snapshot.selectedVariants.isNotEmpty()) {
            val snap01 = snapshot.selectedVariants["0_1"]
            val snap02 = snapshot.selectedVariants["0_2"]

            if (snap02 != null) nextSv["0_1"] = snap02 else nextSv.remove("0_1")

            if (snap01 != null) {
                val mapped01 = when (snap01) {
                    0 -> 1
                    1 -> 0
                    2 -> 2
                    else -> snap01
                }
                nextSv["0_2"] = mapped01
            } else {
                nextSv.remove("0_2")
            }

            swapSelectedVariant12(snapshot.selectedVariants, nextSv, "1_0")
            when (snapshot.selectedVariants["3_0"]) {
                0 -> nextSv["3_0"] = 2
                2 -> nextSv["3_0"] = 0
            }
            swapSelectedVariant12(snapshot.selectedVariants, nextSv, "3_4")
        }

        return snapshot.copy(
            version = 6,
            selectedVariants = nextSv,
            records = newRec
        )
    }

    fun migrateV6ToV7(snapshot: BackupSnapshot): BackupSnapshot {
        if (snapshot.version >= 7) {
            return snapshot
        }

        val newRec = remapV6ToV7Records(snapshot.records)
        val nextSv = if (snapshot.selectedVariants.isNotEmpty()) {
            remapV6ToV7SelectedVariants(snapshot.selectedVariants)
        } else {
            snapshot.selectedVariants
        }

        return snapshot.copy(
            version = 7,
            selectedVariants = nextSv,
            records = newRec
        )
    }

    fun migrateV7ToV8(snapshot: BackupSnapshot): BackupSnapshot {
        if (snapshot.version >= 8) {
            return snapshot
        }

        val oldRec = snapshot.records
        val newRec = oldRec.toMutableMap()
        remapRecordKeys(
            oldRec,
            newRec,
            listOf(
                "3_6_0" to "3_6_1",
                "3_6_1" to "3_6_2",
                "3_6_2" to "3_6_0"
            )
        )

        val nextSv = snapshot.selectedVariants.toMutableMap()
        when (snapshot.selectedVariants["3_6"]) {
            0 -> nextSv["3_6"] = 1
            1 -> nextSv["3_6"] = 2
            2 -> nextSv["3_6"] = 0
        }

        return snapshot.copy(
            version = 8,
            selectedVariants = nextSv,
            records = newRec
        )
    }

    fun migrateV8ToV9(snapshot: BackupSnapshot): BackupSnapshot {
        if (snapshot.version >= BackupSnapshot.CURRENT_SCHEMA_VERSION && snapshot.records.isEmpty()) {
            return snapshot
        }

        val mergedPerformances = linkedMapOf<String, ExercisePerformance>()
        snapshot.exercisePerformances.forEach { (exerciseId, perf) ->
            if (ExercisePerformanceMerger.hasMeaningfulPerformance(perf)) {
                mergedPerformances[exerciseId] = perf
            }
        }
        val mergedDrafts = linkedMapOf<String, WorkoutSlotDraft>()
        snapshot.sessionDrafts.forEach { (slotKey, draft) ->
            if (ExercisePerformanceMerger.hasMeaningfulDraft(draft)) {
                mergedDrafts[slotKey] = draft
            }
        }

        val ambiguousKeys = collectAmbiguousLegacyHistoryKeys(snapshot.records)

        snapshot.records.forEach { (rawKey, rec) ->
            val parsedKey = RecordKey.parse(rawKey)
            val exerciseId = parsedKey?.let { PpluProgram.canonicalExerciseIdOrFallback(it) } ?: rawKey

            val taggedRecord = tagLegacyRecordHistory(rec, exerciseId, parsedKey, ambiguousKeys)
            val perf = taggedRecord.toPerformance()
            if (ExercisePerformanceMerger.hasMeaningfulPerformance(perf)) {
                val existing = mergedPerformances[exerciseId]
                mergedPerformances[exerciseId] = if (existing == null) {
                    perf
                } else {
                    ExercisePerformanceMerger.mergePerformances(existing, perf, preferIncomingOnTie = true)
                }
            }

            val draft = rec.toSlotDraft()
            if (ExercisePerformanceMerger.hasMeaningfulDraft(draft)) {
                mergedDrafts[rawKey] = draft
            }
        }

        return snapshot.copy(
            version = BackupSnapshot.CURRENT_SCHEMA_VERSION,
            exercisePerformances = mergedPerformances,
            sessionDrafts = mergedDrafts,
            records = emptyMap()
        )
    }

    private fun collectAmbiguousLegacyHistoryKeys(
        records: Map<String, ExerciseRecord>
    ): Set<Pair<String, String>> {
        val workoutsByKey = mutableMapOf<Pair<String, String>, MutableSet<Int>>()
        records.forEach { (rawKey, rec) ->
            val parsedKey = RecordKey.parse(rawKey) ?: return@forEach
            val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(parsedKey)
            rec.history.forEach { entry ->
                val key = exerciseId to ExercisePerformanceMerger.historySignature(entry)
                workoutsByKey.getOrPut(key) { mutableSetOf() }.add(parsedKey.workoutIdx)
            }
        }
        return workoutsByKey.filterValues { it.size > 1 }.keys
    }

    private fun tagLegacyRecordHistory(
        rec: ExerciseRecord,
        exerciseId: String,
        parsedKey: RecordKey?,
        ambiguousKeys: Set<Pair<String, String>>
    ): ExerciseRecord {
        if (rec.history.isEmpty()) return rec
        val updatedHistory = rec.history.map { entry ->
            val key = exerciseId to ExercisePerformanceMerger.historySignature(entry)
            when {
                key in ambiguousKeys -> entry.copy(workoutIdx = null)
                entry.workoutIdx == null && parsedKey != null -> entry.copy(workoutIdx = parsedKey.workoutIdx)
                else -> entry
            }
        }
        return rec.copy(history = updatedHistory)
    }

    private fun remapV6ToV7Records(oldRec: Map<String, ExerciseRecord>): Map<String, ExerciseRecord> {
        val newRec = oldRec.toMutableMap()

        // 1. PUSH : Triceps Pushdown (4 -> 5) & Overhead Poulie passé en Principal (5 -> 4)
        remapRecordKeys(
            oldRec,
            newRec,
            listOf(
                "0_4_0" to "0_5_0", "0_4_1" to "0_5_1", "0_4_2" to "0_5_2",
                "0_5_1" to "0_4_0", "0_5_2" to "0_4_1", "0_5_0" to "0_4_2"
            )
        )

        // 2. PULL : Tirage unilatéral V1 <-> V2 (1_0), Oiseau croisé V1 <-> V2 (1_3)
        remapRecordKeys(
            oldRec,
            newRec,
            listOf(
                "1_0_1" to "1_0_2", "1_0_2" to "1_0_1",
                "1_3_1" to "1_3_2", "1_3_2" to "1_3_1"
            )
        )

        // 3. LEGS : Insertion Chaîne postérieure (pos 1) & Adducteurs (pos 4)
        remapRecordKeys(
            oldRec,
            newRec,
            listOf(
                "2_1_0" to "2_2_0", "2_1_1" to "2_2_1", "2_1_2" to "2_2_2",
                "2_2_0" to "2_3_0", "2_2_1" to "2_3_1", "2_2_2" to "2_3_2",
                "2_3_0" to "2_5_0", "2_3_1" to "2_5_1", "2_3_2" to "2_5_2",
                "2_4_0" to "2_6_0", "2_4_1" to "2_6_2", "2_4_2" to "2_6_1"
            )
        )

        // 4. UPPER : Ancien Curl face poulie (3_5_0) déplacé en V2 (3_5_2), 3_5_0 vierge pour Bayesian Curl
        remapRecordKeys(oldRec, newRec, listOf("3_5_0" to "3_5_2"))
        return newRec
    }

    private fun remapV6ToV7SelectedVariants(oldSv: Map<String, Int>): Map<String, Int> {
        val nextSv = oldSv.toMutableMap()

        oldSv["0_4"]?.let { nextSv["0_5"] = it } ?: nextSv.remove("0_5")
        val snap05 = oldSv["0_5"]
        if (snap05 != null) {
            nextSv["0_4"] = mapOf(0 to 2, 1 to 0, 2 to 1)[snap05] ?: snap05
        } else {
            nextSv.remove("0_4")
        }

        swapSelectedVariant12(oldSv, nextSv, "1_0")
        swapSelectedVariant12(oldSv, nextSv, "1_3")

        oldSv["2_1"]?.let { nextSv["2_2"] = it } ?: nextSv.remove("2_2")
        oldSv["2_2"]?.let { nextSv["2_3"] = it } ?: nextSv.remove("2_3")
        oldSv["2_3"]?.let { nextSv["2_5"] = it } ?: nextSv.remove("2_5")
        val snap24 = oldSv["2_4"]
        if (snap24 != null) {
            nextSv["2_6"] = mapOf(0 to 0, 1 to 2, 2 to 1)[snap24] ?: snap24
        } else {
            nextSv.remove("2_6")
        }
        nextSv.remove("2_1")
        nextSv.remove("2_4")

        if (oldSv["3_5"] == 0) nextSv["3_5"] = 2 else nextSv.remove("3_5")
        return nextSv
    }

    private fun swapSelectedVariant12(oldSv: Map<String, Int>, nextSv: MutableMap<String, Int>, key: String) {
        when (oldSv[key]) {
            1 -> nextSv[key] = 2
            2 -> nextSv[key] = 1
        }
    }

    private fun remapRecordKeys(
        oldRec: Map<String, ExerciseRecord>,
        newRec: MutableMap<String, ExerciseRecord>,
        pairs: List<Pair<String, String>>
    ) {
        val captured = mutableMapOf<String, ExerciseRecord>()
        pairs.forEach { (fromKey, _) ->
            oldRec[fromKey]?.let {
                captured[fromKey] = it
                newRec.remove(fromKey)
            }
        }
        pairs.forEach { (fromKey, toKey) ->
            captured[fromKey]?.let { rec ->
                newRec[toKey] = rec
            }
        }
    }
}
