package com.basicfit.pplu.data.mapper

import com.basicfit.pplu.data.local.RoomSnapshotBundle
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExerciseHistoryEntryEntity
import com.basicfit.pplu.data.local.entities.ExercisePerformanceEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import com.basicfit.pplu.data.local.entities.WorkoutSessionLogEntity
import com.basicfit.pplu.data.local.entities.WorkoutSlotDraftEntity
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import kotlinx.serialization.encodeToString

/**
 * Mapping bidirectionnel lossless entre BackupSnapshot (JSON v9)
 * et RoomSnapshotBundle (8 tables SQLite v5).
 */
object BackupRoomMapper {

    private val json = BackupMigrator.compactJson

    fun toRoomBundle(snapshot: BackupSnapshot): RoomSnapshotBundle {
        val normalized = BackupMigrator.normalize(snapshot)
        val metadata = BackupMetadataEntity(
            id = 1,
            schemaVersion = normalized.version,
            updatedAt = normalized.updatedAt
        )
        val performanceEntities = mutableListOf<ExercisePerformanceEntity>()
        val historyEntities = mutableListOf<ExerciseHistoryEntryEntity>()
        normalized.exercisePerformances.forEach { (exerciseId, perf) ->
            performanceEntities.add(toExercisePerformanceEntity(exerciseId, perf))
            historyEntities.addAll(toHistoryEntryEntities(exerciseId, perf.history))
        }
        val draftEntities = normalized.sessionDrafts.mapNotNull { (slotKey, draft) ->
            val key = RecordKey.parse(slotKey) ?: return@mapNotNull null
            toWorkoutSlotDraftEntity(key, draft)
        }

        return RoomSnapshotBundle(
            metadata = metadata,
            workoutOrders = mapWorkoutOrders(normalized.exerciseOrder),
            selectedVariants = mapSelectedVariants(normalized.selectedVariants),
            sessionStates = mapSessionStates(normalized.sessionStartTimes),
            exercisePerformances = performanceEntities,
            historyEntries = historyEntities,
            slotDrafts = draftEntities,
            sessionLogs = normalized.sessionLogs.map(::toSessionLogEntity)
        )
    }

    private fun mapWorkoutOrders(exerciseOrder: Map<String, List<Int>>): List<WorkoutOrderEntity> =
        exerciseOrder.mapNotNull { (wKey, list) ->
            val wIdx = wKey.toIntOrNull() ?: return@mapNotNull null
            WorkoutOrderEntity(workoutIdx = wIdx, orderCsv = list.joinToString(","))
        }

    private fun mapSelectedVariants(selectedVariants: Map<String, Int>): List<SelectedVariantEntity> =
        selectedVariants.mapNotNull { (svKey, vIdx) ->
            val parts = svKey.split("_")
            if (parts.size != 2) return@mapNotNull null
            val wIdx = parts[0].toIntOrNull() ?: return@mapNotNull null
            val origIdx = parts[1].toIntOrNull() ?: return@mapNotNull null
            SelectedVariantEntity(workoutIdx = wIdx, exerciseOrigIdx = origIdx, variantIdx = vIdx)
        }

    private fun mapSessionStates(sessionStartTimes: Map<String, Long>): List<SessionStateEntity> =
        sessionStartTimes.mapNotNull { (wKey, ts) ->
            val wIdx = wKey.toIntOrNull() ?: return@mapNotNull null
            SessionStateEntity(workoutIdx = wIdx, startedAtMs = ts)
        }

    fun toExercisePerformance(
        entity: ExercisePerformanceEntity?,
        historyEntities: List<ExerciseHistoryEntryEntity> = emptyList()
    ): ExercisePerformance {
        val historyList = decodeHistoryEntries(historyEntities.sortedBy { it.sortOrder })
        if (entity == null) {
            return ExercisePerformance(history = historyList)
        }
        return decodeExercisePerformance(entity, historyList)
    }

    fun toWorkoutSlotDraft(entity: WorkoutSlotDraftEntity?): WorkoutSlotDraft {
        if (entity == null) return WorkoutSlotDraft()
        return WorkoutSlotDraft(
            currentSets = decodeJsonList(entity.currentSetsJson),
            currentFeeling = EffortFeeling.fromStorage(entity.currentFeeling)
        )
    }

    private fun decodeHistoryEntries(entities: List<ExerciseHistoryEntryEntity>): List<HistoryEntry> =
        entities.map { h ->
            HistoryEntry(
                date = h.dateLabel,
                sets = decodeJsonList(h.setsJson),
                pulleyRatio = h.pulleyRatio,
                feeling = EffortFeeling.fromStorage(h.feeling),
                isDeload = h.isDeload,
                workoutIdx = h.workoutIdx
            )
        }

    private fun decodeExercisePerformance(
        entity: ExercisePerformanceEntity,
        historyList: List<HistoryEntry>
    ): ExercisePerformance = ExercisePerformance(
        lastSets = decodeJsonList(entity.lastSetsJson),
        lastDate = entity.lastDate,
        note = entity.note,
        pulleyRatio = entity.pulleyRatio,
        lastPulleyRatio = entity.lastPulleyRatio,
        lastFeeling = EffortFeeling.fromStorage(entity.lastFeeling),
        history = historyList
    )

    private inline fun <reified T> decodeJsonList(raw: String): List<T> =
        runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())

    fun toSessionLogEntity(log: WorkoutSessionLog): WorkoutSessionLogEntity {
        val resolvedId = log.id.ifBlank { "${log.workoutIdx}_${log.completedAtMs}" }
        val stringKeyMap = log.setsByVolumeGroup.mapKeys { it.key.toString() }
        return WorkoutSessionLogEntity(
            id = resolvedId,
            workoutIdx = log.workoutIdx,
            completedAtMs = log.completedAtMs,
            dateLabel = log.dateLabel,
            durationMin = log.durationMin,
            completedSets = log.completedSets,
            totalSets = log.totalSets,
            exercisesCount = log.exercisesCount,
            totalVolumeKg = log.totalVolumeKg,
            prCount = log.prCount,
            setsByVolumeGroupJson = json.encodeToString(stringKeyMap),
            isDeload = log.isDeload,
            prHighlightsJson = json.encodeToString(log.prHighlights)
        )
    }

    fun toDomainSessionLog(entity: WorkoutSessionLogEntity): WorkoutSessionLog {
        val stringKeyMap = runCatching {
            json.decodeFromString<Map<String, Int>>(entity.setsByVolumeGroupJson)
        }.getOrDefault(emptyMap())
        val intKeyMap = stringKeyMap.mapNotNull { (k, v) ->
            val idx = k.toIntOrNull() ?: return@mapNotNull null
            idx to v
        }.toMap()
        val prHighlights = runCatching {
            json.decodeFromString<List<SessionPrHighlight>>(entity.prHighlightsJson)
        }.getOrDefault(emptyList())

        return WorkoutSessionLog(
            id = entity.id,
            workoutIdx = entity.workoutIdx,
            completedAtMs = entity.completedAtMs,
            dateLabel = entity.dateLabel,
            durationMin = entity.durationMin,
            completedSets = entity.completedSets,
            totalSets = entity.totalSets,
            exercisesCount = entity.exercisesCount,
            totalVolumeKg = entity.totalVolumeKg,
            prCount = entity.prCount,
            setsByVolumeGroup = intKeyMap,
            isDeload = entity.isDeload,
            prHighlights = prHighlights
        )
    }

    fun toDomainSnapshot(bundle: RoomSnapshotBundle): BackupSnapshot {
        val selectedVariants = linkedMapOf<String, Int>()
        bundle.selectedVariants.forEach { entity ->
            selectedVariants["${entity.workoutIdx}_${entity.exerciseOrigIdx}"] = entity.variantIdx
        }
        val sessionStartTimes = linkedMapOf<String, Long>()
        bundle.sessionStates.forEach { entity ->
            if (entity.startedAtMs > 0L) {
                sessionStartTimes[entity.workoutIdx.toString()] = entity.startedAtMs
            }
        }
        val exerciseOrder = linkedMapOf<String, List<Int>>()
        bundle.workoutOrders.forEach { entity ->
            exerciseOrder[entity.workoutIdx.toString()] = entity.orderCsv
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
        }

        val performances = buildDomainPerformances(bundle.exercisePerformances, bundle.historyEntries)
        val drafts = linkedMapOf<String, WorkoutSlotDraft>()
        bundle.slotDrafts.forEach { entity ->
            val slotKey = RecordKey(entity.workoutIdx, entity.exerciseOrigIdx, entity.variantIdx).toStorageKey()
            drafts[slotKey] = toWorkoutSlotDraft(entity)
        }
        val sessionLogs = bundle.sessionLogs
            .map(::toDomainSessionLog)
            .sortedByDescending { it.completedAtMs }

        val rawSnapshot = BackupSnapshot(
            version = bundle.metadata?.schemaVersion ?: BackupSnapshot.CURRENT_SCHEMA_VERSION,
            updatedAt = bundle.metadata?.updatedAt ?: 0L,
            selectedVariants = selectedVariants,
            sessionStartTimes = sessionStartTimes,
            exerciseOrder = exerciseOrder,
            exercisePerformances = performances,
            sessionDrafts = drafts,
            records = emptyMap(),
            sessionLogs = sessionLogs
        )
        return BackupMigrator.normalize(rawSnapshot)
    }

    private fun buildDomainPerformances(
        performanceEntities: List<ExercisePerformanceEntity>,
        historyEntities: List<ExerciseHistoryEntryEntity>
    ): Map<String, ExercisePerformance> {
        val historyGrouped = historyEntities
            .sortedBy { it.sortOrder }
            .groupBy { it.exerciseId }

        val performances = linkedMapOf<String, ExercisePerformance>()
        performanceEntities.forEach { entity ->
            val historyList = decodeHistoryEntries(historyGrouped[entity.exerciseId].orEmpty())
            performances[entity.exerciseId] = decodeExercisePerformance(entity, historyList)
        }

        // Sécurité : si une entrée d'historique existait sans fiche de performance parente
        historyGrouped.forEach { (exerciseId, entries) ->
            if (!performances.containsKey(exerciseId)) {
                performances[exerciseId] = ExercisePerformance(history = decodeHistoryEntries(entries))
            }
        }
        return performances
    }

    fun toExercisePerformanceEntity(
        exerciseId: String,
        performance: ExercisePerformance
    ): ExercisePerformanceEntity = ExercisePerformanceEntity(
        exerciseId = exerciseId,
        lastSetsJson = json.encodeToString(performance.lastSets),
        lastDate = performance.lastDate,
        note = performance.note,
        pulleyRatio = performance.pulleyRatio,
        lastPulleyRatio = performance.lastPulleyRatio,
        lastFeeling = performance.lastFeeling?.name
    )

    fun toWorkoutSlotDraftEntity(
        key: RecordKey,
        draft: WorkoutSlotDraft
    ): WorkoutSlotDraftEntity = WorkoutSlotDraftEntity(
        workoutIdx = key.workoutIdx,
        exerciseOrigIdx = key.exerciseOrigIdx,
        variantIdx = key.variantIdx,
        currentSetsJson = json.encodeToString(draft.currentSets),
        currentFeeling = draft.currentFeeling?.name
    )

    fun toHistoryEntryEntities(
        exerciseId: String,
        history: List<HistoryEntry>
    ): List<ExerciseHistoryEntryEntity> = history.mapIndexed { sortOrder, entry ->
        ExerciseHistoryEntryEntity(
            exerciseId = exerciseId,
            sortOrder = sortOrder,
            dateLabel = entry.date,
            setsJson = json.encodeToString(entry.sets),
            pulleyRatio = entry.pulleyRatio,
            feeling = entry.feeling?.name,
            isDeload = entry.isDeload,
            workoutIdx = entry.workoutIdx
        )
    }

    fun encodeCurrentSets(sets: List<CurrentSetEntry>): String = json.encodeToString(sets)

    fun encodeArchivedSets(sets: List<ArchivedSetEntry>): String = json.encodeToString(sets)
}
