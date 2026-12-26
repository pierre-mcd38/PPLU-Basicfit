package com.basicfit.pplu.domain.logic

import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ImportPreview
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import com.basicfit.pplu.domain.program.PpluProgram
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Façade de normalisation, codec JSON 100 % rétrocompatible et délégation des migrations
 * ([BackupSchemaMigrations]) et fusions ([BackupSnapshotMerger]).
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
        exerciseOrder = PpluProgram.allWorkouts.indices.associate { wIdx ->
            wIdx.toString() to PpluProgram.defaultOrder(wIdx)
        },
        exercisePerformances = emptyMap(),
        sessionDrafts = emptyMap(),
        records = emptyMap(),
        activeProgram = TrainingProgram.PPL_U.id
    )

    fun extractJsonCandidate(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""
        val htmlMatch = legacyHtmlRegex.find(trimmed)
        return htmlMatch?.groupValues?.getOrNull(1)?.trim() ?: trimmed
    }

    fun migrateLegacyV5ToV6(snapshot: BackupSnapshot): BackupSnapshot =
        BackupSchemaMigrations.migrateLegacyV5ToV6(snapshot)

    fun migrateV6ToV7(snapshot: BackupSnapshot): BackupSnapshot =
        BackupSchemaMigrations.migrateV6ToV7(snapshot)

    fun migrateV7ToV8(snapshot: BackupSnapshot): BackupSnapshot =
        BackupSchemaMigrations.migrateV7ToV8(snapshot)

    fun migrateV8ToV9(snapshot: BackupSnapshot): BackupSnapshot =
        BackupSchemaMigrations.migrateV8ToV9(snapshot)

    fun normalize(input: BackupSnapshot): BackupSnapshot {
        val migrated = BackupSchemaMigrations.migrateToLatest(input)
        val cleanedStartTimes = migrated.sessionStartTimes.filterValues { it > 0L }

        return migrated.copy(
            version = BackupSnapshot.CURRENT_SCHEMA_VERSION,
            selectedVariants = normalizeSelectedVariants(migrated.selectedVariants),
            sessionStartTimes = cleanedStartTimes,
            exerciseOrder = normalizeExerciseOrders(migrated.exerciseOrder),
            exercisePerformances = normalizePerformances(migrated.exercisePerformances),
            sessionDrafts = normalizeDrafts(migrated.sessionDrafts),
            records = emptyMap(),
            sessionLogs = BackupSnapshotMerger.normalizeSessionLogs(migrated.sessionLogs),
            activeProgram = TrainingProgram.fromId(migrated.activeProgram).id
        )
    }

    private fun normalizeExerciseOrders(exerciseOrder: Map<String, List<Int>>): Map<String, List<Int>> {
        val normalized = linkedMapOf<String, List<Int>>()
        PpluProgram.allWorkouts.forEachIndexed { wIdx, _ ->
            val key = wIdx.toString()
            val cur = exerciseOrder[key]
            normalized[key] = if (cur != null && PpluProgram.isValidWorkoutOrder(wIdx, cur)) {
                cur
            } else {
                PpluProgram.defaultOrder(wIdx)
            }
        }
        return normalized
    }

    private fun normalizeSelectedVariants(selectedVariants: Map<String, Int>): Map<String, Int> {
        val normalized = linkedMapOf<String, Int>()
        selectedVariants.forEach { (svKey, vIdx) ->
            val parts = svKey.split("_")
            if (parts.size != 2) return@forEach
            val wIdx = parts[0].toIntOrNull() ?: return@forEach
            val origIdx = parts[1].toIntOrNull() ?: return@forEach
            val ex = PpluProgram.exerciseAt(wIdx, origIdx) ?: return@forEach
            normalized[svKey] = if (vIdx in ex.variants.indices) vIdx else 0
        }
        return normalized
    }

    private fun normalizePerformances(
        performances: Map<String, ExercisePerformance>
    ): Map<String, ExercisePerformance> {
        val normalized = linkedMapOf<String, ExercisePerformance>()
        performances.forEach { (exerciseId, perf) ->
            if (!ExercisePerformanceMerger.hasMeaningfulPerformance(perf)) return@forEach
            val numSets = PpluProgram.defaultNumSetsForExerciseId(exerciseId)
            val normalizedRecord = SetValidationEngine.normalizeRecord(
                ExerciseRecord.compose(perf, null),
                numSets
            )
            val sortedHistory = ExercisePerformanceMerger.mergeHistoryLists(normalizedRecord.history, emptyList())
            normalized[exerciseId] = normalizedRecord.toPerformance().copy(history = sortedHistory)
        }
        return normalized
    }

    private fun normalizeDrafts(drafts: Map<String, WorkoutSlotDraft>): Map<String, WorkoutSlotDraft> {
        val normalized = linkedMapOf<String, WorkoutSlotDraft>()
        drafts.forEach { (slotKey, draft) ->
            if (!ExercisePerformanceMerger.hasMeaningfulDraft(draft)) return@forEach
            val parsedKey = RecordKey.parse(slotKey)
            val numSets = parsedKey?.let { PpluProgram.exerciseAt(it.workoutIdx, it.exerciseOrigIdx)?.numSets } ?: 3
            val normalizedRecord = SetValidationEngine.normalizeRecord(
                ExerciseRecord.compose(null, draft),
                numSets
            )
            normalized[slotKey] = normalizedRecord.toSlotDraft()
        }
        return normalized
    }

    fun parseAndPrepareImport(rawInput: String): Result<PreparedImport> {
        val candidate = extractJsonCandidate(rawInput)
        if (candidate.isEmpty()) {
            return Result.failure(IllegalArgumentException("Le fichier ou texte de sauvegarde est vide."))
        }

        return runCatching {
            val rootElement = compactJson.parseToJsonElement(candidate)
            val obj = rootElement as? JsonObject
                ?: throw IllegalArgumentException("Ce fichier ne semble pas être une sauvegarde PPLU valide.")

            require(
                obj.containsKey("records") ||
                    obj.containsKey("exercisePerformances") ||
                    obj.containsKey("sessionDrafts") ||
                    obj.containsKey("selectedVariants")
            ) {
                "Cette sauvegarde est incomplète ou non reconnue."
            }

            val parsed = compactJson.decodeFromString<BackupSnapshot>(candidate)
            val sourceVersion = parsed.version
            val migratedFromV5 = sourceVersion < BackupSnapshot.CURRENT_SCHEMA_VERSION
            val normalized = normalize(parsed)

            val activeExerciseIds = linkedSetOf<String>()
            normalized.exercisePerformances.forEach { (exerciseId, perf) ->
                if (ProgressionEngine.hasAnyArchivedSetData(perf.lastSets) ||
                    perf.note.isNotBlank() ||
                    perf.history.isNotEmpty()
                ) {
                    activeExerciseIds.add(exerciseId)
                }
            }
            normalized.sessionDrafts.forEach { (slotKey, draft) ->
                if (SetValidationEngine.hasAnyCurrentSetData(draft.currentSets)) {
                    val parsedKey = RecordKey.parse(slotKey)
                    val id = parsedKey?.let { PpluProgram.canonicalExerciseIdOrFallback(it) } ?: slotKey
                    activeExerciseIds.add(id)
                }
            }
            val totalHistoryEntries = normalized.exercisePerformances.values.sumOf { it.history.size }

            PreparedImport(
                snapshot = normalized,
                preview = ImportPreview(
                    sourceVersion = sourceVersion,
                    migratedFromV5 = migratedFromV5,
                    updatedAt = normalized.updatedAt,
                    recordCount = normalized.exercisePerformances.size,
                    activeRecordsCount = activeExerciseIds.size,
                    totalHistoryEntries = totalHistoryEntries,
                    activeSessionsCount = normalized.sessionStartTimes.size,
                    selectedVariantsCount = normalized.selectedVariants.size,
                    sessionLogsCount = normalized.sessionLogs.size,
                    activeProgram = normalized.resolvedActiveProgram()
                )
            )
        }
    }

    /**
     * Fusion sécurisée : conserve les données locales non écrasées et fusionne l'historique sans doublons.
     */
    fun mergeSnapshots(local: BackupSnapshot, incoming: BackupSnapshot): BackupSnapshot =
        BackupSnapshotMerger.mergeSnapshots(local, incoming)

    fun encodeToJson(snapshot: BackupSnapshot, prettyPrint: Boolean = true): String {
        val normalized = normalize(snapshot)
        return if (prettyPrint) {
            prettyJson.encodeToString(normalized)
        } else {
            compactJson.encodeToString(normalized)
        }
    }
}
