package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.ImportPreview
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Migrations v5 -> v6 -> v7 -> v8, normalisation et codec JSON 100 % rétrocompatible avec storage.js.
 */
object BackupMigrator {

    val prettyJson: Json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    val compactJson: Json = Json {
        prettyPrint = false
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    private val legacyHtmlRegex = Regex(
        pattern = """window\.__INITIAL_DB__\s*=\s*(\{[\s\S]*?\});\s*</script>""",
        option = RegexOption.IGNORE_CASE
    )

    fun createEmptySnapshot(): BackupSnapshot = BackupSnapshot(
        version = BackupSnapshot.CURRENT_SCHEMA_VERSION,
        updatedAt = 0L,
        selectedVariants = emptyMap(),
        sessionStartTimes = emptyMap(),
        exerciseOrder = PpluProgram.workouts.indices.associate { wIdx ->
            wIdx.toString() to PpluProgram.defaultOrder(wIdx)
        },
        records = emptyMap()
    )

    fun extractJsonCandidate(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        val htmlMatch = legacyHtmlRegex.find(trimmed)
        return htmlMatch?.groupValues?.getOrNull(1)?.trim() ?: trimmed
    }

    /**
     * Migre une sauvegarde du schéma v5 vers v6 (remappage des clés de séances et variantes).
     */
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
            val snap10 = snapshot.selectedVariants["1_0"]
            val snap30 = snapshot.selectedVariants["3_0"]
            val snap34 = snapshot.selectedVariants["3_4"]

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

            when (snap10) {
                1 -> nextSv["1_0"] = 2
                2 -> nextSv["1_0"] = 1
            }
            when (snap30) {
                0 -> nextSv["3_0"] = 2
                2 -> nextSv["3_0"] = 0
            }
            when (snap34) {
                1 -> nextSv["3_4"] = 2
                2 -> nextSv["3_4"] = 1
            }
        }

        return snapshot.copy(
            version = 6,
            selectedVariants = nextSv,
            records = newRec
        )
    }

    /**
     * Migre une sauvegarde du schéma v6 vers v7 (réorganisation PPLU hypertrophie v7).
     */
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

    /**
     * Migre une sauvegarde du schéma v7 vers v8 (UPPER Ex 6 : Pushdown en Principal, Overhead en V1/V2).
     */
    fun migrateV7ToV8(snapshot: BackupSnapshot): BackupSnapshot {
        if (snapshot.version >= BackupSnapshot.CURRENT_SCHEMA_VERSION) {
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
            version = BackupSnapshot.CURRENT_SCHEMA_VERSION,
            selectedVariants = nextSv,
            records = newRec
        )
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

    fun isValidOrderPermutation(order: List<Int>?, expectedLength: Int): Boolean {
        if (order == null || order.size != expectedLength) return false
        val seen = HashSet<Int>(expectedLength)
        for (value in order) {
            if (value !in 0 until expectedLength || !seen.add(value)) {
                return false
            }
        }
        return seen.size == expectedLength
    }

    fun normalize(input: BackupSnapshot): BackupSnapshot {
        val migrated = migrateV7ToV8(migrateV6ToV7(migrateLegacyV5ToV6(input)))

        val cleanedStartTimes = migrated.sessionStartTimes.filterValues { it > 0L }

        val normalizedOrder = linkedMapOf<String, List<Int>>()
        PpluProgram.workouts.forEachIndexed { wIdx, _ ->
            val key = wIdx.toString()
            val cur = migrated.exerciseOrder[key]
            normalizedOrder[key] = if (PpluProgram.isValidWorkoutOrder(wIdx, cur)) {
                cur!!
            } else {
                PpluProgram.defaultOrder(wIdx)
            }
        }

        val normalizedVariants = linkedMapOf<String, Int>()
        migrated.selectedVariants.forEach { (svKey, vIdx) ->
            val parts = svKey.split("_")
            if (parts.size == 2) {
                val wIdx = parts[0].toIntOrNull()
                val origIdx = parts[1].toIntOrNull()
                val ex = if (wIdx != null && origIdx != null) PpluProgram.exerciseAt(wIdx, origIdx) else null
                if (ex != null) {
                    normalizedVariants[svKey] = if (vIdx in ex.variants.indices) vIdx else 0
                }
            }
        }

        val normalizedRecords = linkedMapOf<String, ExerciseRecord>()
        migrated.records.forEach { (recKey, rec) ->
            val parsedKey = RecordKey.parse(recKey)
            val ex = parsedKey?.let { PpluProgram.exerciseAt(it.workoutIdx, it.exerciseOrigIdx) }
            val numSets = ex?.numSets ?: 3
            normalizedRecords[recKey] = SetValidationEngine.normalizeRecord(rec, numSets)
        }

        val normalizedLogs = normalizeSessionLogs(migrated.sessionLogs)

        return migrated.copy(
            version = BackupSnapshot.CURRENT_SCHEMA_VERSION,
            selectedVariants = normalizedVariants,
            sessionStartTimes = cleanedStartTimes,
            exerciseOrder = normalizedOrder,
            records = normalizedRecords,
            sessionLogs = normalizedLogs
        )
    }

    private fun normalizeSessionLogs(logs: List<WorkoutSessionLog>): List<WorkoutSessionLog> {
        if (logs.isEmpty()) return emptyList()
        val seenKeys = HashSet<String>()
        return logs.asSequence()
            .filter { it.workoutIdx in PpluProgram.workouts.indices && it.completedAtMs > 0L }
            .map { log ->
                val resolvedId = log.id.ifBlank { "${log.workoutIdx}_${log.completedAtMs}" }
                log.copy(id = resolvedId)
            }
            .sortedByDescending { it.completedAtMs }
            .filter { log ->
                seenKeys.add("${log.workoutIdx}_${log.completedAtMs}") && seenKeys.add("id:${log.id}")
            }
            .toList()
    }

    fun parseAndPrepareImport(rawInput: String): Result<PreparedImport> {
        val candidate = extractJsonCandidate(rawInput)
        if (candidate.isEmpty()) {
            return Result.failure(IllegalArgumentException("Fichier ou code JSON vide"))
        }

        return runCatching {
            val rootElement = compactJson.parseToJsonElement(candidate)
            val obj = rootElement as? JsonObject
                ?: throw IllegalArgumentException("Format de sauvegarde invalide")

            require(obj.containsKey("records") || obj.containsKey("selectedVariants")) {
                "Format de sauvegarde invalide : clés records/selectedVariants absentes"
            }

            val parsed = compactJson.decodeFromString<BackupSnapshot>(candidate)
            val sourceVersion = parsed.version
            val migratedFromV5 = sourceVersion < BackupSnapshot.CURRENT_SCHEMA_VERSION
            val normalized = normalize(parsed)

            val activeRecordsCount = normalized.records.values.count { rec ->
                SetValidationEngine.hasAnyCurrentSetData(rec.currentSets) ||
                    ProgressionEngine.hasAnyArchivedSetData(rec.lastSets) ||
                    rec.note.isNotBlank() ||
                    rec.history.isNotEmpty()
            }
            val totalHistoryEntries = normalized.records.values.sumOf { it.history.size }

            PreparedImport(
                snapshot = normalized,
                preview = ImportPreview(
                    sourceVersion = sourceVersion,
                    migratedFromV5 = migratedFromV5,
                    updatedAt = normalized.updatedAt,
                    recordCount = normalized.records.size,
                    activeRecordsCount = activeRecordsCount,
                    totalHistoryEntries = totalHistoryEntries,
                    activeSessionsCount = normalized.sessionStartTimes.size,
                    selectedVariantsCount = normalized.selectedVariants.size,
                    sessionLogsCount = normalized.sessionLogs.size
                )
            )
        }
    }

    /**
     * Fusion sécurisée : conserve les données locales non écrasées et fusionne l'historique sans doublons.
     */
    fun mergeSnapshots(local: BackupSnapshot, incoming: BackupSnapshot): BackupSnapshot {
        val normLocal = normalize(local)
        val normIncoming = normalize(incoming)

        val mergedVariants = normLocal.selectedVariants + normIncoming.selectedVariants
        val mergedStartTimes = mergeSessionStartTimes(normLocal.sessionStartTimes, normIncoming.sessionStartTimes)
        val mergedOrder = mergeExerciseOrders(normLocal.exerciseOrder, normIncoming.exerciseOrder)
        val mergedRecords = mergeRecordMaps(normLocal.records, normIncoming.records)
        val mergedSessionLogs = normalizeSessionLogs(normIncoming.sessionLogs + normLocal.sessionLogs)

        return BackupSnapshot(
            version = BackupSnapshot.CURRENT_SCHEMA_VERSION,
            updatedAt = maxOf(normLocal.updatedAt, normIncoming.updatedAt),
            selectedVariants = mergedVariants,
            sessionStartTimes = mergedStartTimes,
            exerciseOrder = mergedOrder,
            records = mergedRecords,
            sessionLogs = mergedSessionLogs
        )
    }

    private fun mergeSessionStartTimes(local: Map<String, Long>, incoming: Map<String, Long>): Map<String, Long> =
        local.toMutableMap().apply {
            incoming.forEach { (k, v) ->
                val cur = this[k]
                if (cur == null || v > cur) this[k] = v
            }
        }

    private fun mergeExerciseOrders(
        local: Map<String, List<Int>>,
        incoming: Map<String, List<Int>>
    ): Map<String, List<Int>> = local.toMutableMap().apply {
        incoming.forEach { (k, v) ->
            val wIdx = k.toIntOrNull()
            if (wIdx != null && v != PpluProgram.defaultOrder(wIdx)) {
                this[k] = v
            }
        }
    }

    private fun mergeRecordMaps(
        local: Map<String, ExerciseRecord>,
        incoming: Map<String, ExerciseRecord>
    ): Map<String, ExerciseRecord> = local.toMutableMap().apply {
        incoming.forEach { (key, incRec) ->
            val locRec = this[key]
            this[key] = if (locRec == null) incRec else mergeRecord(locRec, incRec)
        }
    }

    private fun mergeRecord(locRec: ExerciseRecord, incRec: ExerciseRecord): ExerciseRecord {
        val incHasCurrent = SetValidationEngine.hasAnyCurrentSetData(incRec.currentSets)
        val incHasLast = ProgressionEngine.hasAnyArchivedSetData(incRec.lastSets)
        return locRec.copy(
            currentSets = if (incHasCurrent) incRec.currentSets else locRec.currentSets,
            lastSets = if (incHasLast) incRec.lastSets else locRec.lastSets,
            lastDate = incRec.lastDate ?: locRec.lastDate,
            note = incRec.note.ifBlank { locRec.note },
            pulleyRatio = incRec.pulleyRatio ?: locRec.pulleyRatio,
            lastPulleyRatio = incRec.lastPulleyRatio ?: locRec.lastPulleyRatio,
            currentFeeling = if (incHasCurrent || incRec.currentFeeling != null) incRec.currentFeeling else locRec.currentFeeling,
            lastFeeling = if (incHasLast) (incRec.lastFeeling ?: locRec.lastFeeling) else locRec.lastFeeling,
            history = mergeHistoryLists(locRec.history, incRec.history)
        )
    }

    private fun mergeHistoryLists(
        local: List<HistoryEntry>,
        incoming: List<HistoryEntry>
    ): List<HistoryEntry> {
        val result = mutableListOf<HistoryEntry>()
        val seen = HashSet<String>()
        fun signature(entry: HistoryEntry): String = buildString {
            append(entry.date.trim())
            append('|')
            append(entry.pulleyRatio ?: -1)
            append('|')
            append(entry.feeling?.name ?: "")
            append('|')
            append(if (entry.isDeload) '1' else '0')
            entry.sets.forEach { s ->
                append('|').append(s.kg.trim()).append('x').append(s.reps.trim())
            }
        }

        (incoming + local).forEach { entry ->
            val sig = signature(entry)
            if (seen.add(sig)) {
                result.add(entry)
            }
        }
        return result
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

    fun encodeToJson(snapshot: BackupSnapshot, prettyPrint: Boolean = true): String {
        val normalized = normalize(snapshot)
        return if (prettyPrint) {
            prettyJson.encodeToString(normalized)
        } else {
            compactJson.encodeToString(normalized)
        }
    }
}
