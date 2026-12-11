package com.basicfit.pplu.data.mapper

import com.basicfit.pplu.data.local.RoomSnapshotBundle
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExerciseRecordEntity
import com.basicfit.pplu.data.local.entities.HistoryEntryEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import com.basicfit.pplu.data.local.entities.WorkoutSessionLogEntity
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import kotlinx.serialization.encodeToString

/**
 * Mapping bidirectionnel lossless entre BackupSnapshot (modèle domaine/JSON v6)
 * et RoomSnapshotBundle (6 tables SQLite).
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

        val orders = normalized.exerciseOrder.mapNotNull { (wKey, list) ->
            val wIdx = wKey.toIntOrNull() ?: return@mapNotNull null
            WorkoutOrderEntity(
                workoutIdx = wIdx,
                orderCsv = list.joinToString(",")
            )
        }

        val variants = normalized.selectedVariants.mapNotNull { (svKey, vIdx) ->
            val parts = svKey.split("_")
            if (parts.size != 2) return@mapNotNull null
            val wIdx = parts[0].toIntOrNull() ?: return@mapNotNull null
            val origIdx = parts[1].toIntOrNull() ?: return@mapNotNull null
            SelectedVariantEntity(
                workoutIdx = wIdx,
                exerciseOrigIdx = origIdx,
                variantIdx = vIdx
            )
        }

        val sessions = normalized.sessionStartTimes.mapNotNull { (wKey, ts) ->
            val wIdx = wKey.toIntOrNull() ?: return@mapNotNull null
            SessionStateEntity(
                workoutIdx = wIdx,
                startedAtMs = ts
            )
        }

        val recordEntities = mutableListOf<ExerciseRecordEntity>()
        val historyEntities = mutableListOf<HistoryEntryEntity>()

        normalized.records.forEach { (rawKey, rec) ->
            val key = RecordKey.parse(rawKey) ?: return@forEach
            recordEntities.add(
                ExerciseRecordEntity(
                    workoutIdx = key.workoutIdx,
                    exerciseOrigIdx = key.exerciseOrigIdx,
                    variantIdx = key.variantIdx,
                    currentSetsJson = json.encodeToString(rec.currentSets),
                    lastSetsJson = json.encodeToString(rec.lastSets),
                    lastDate = rec.lastDate,
                    note = rec.note,
                    pulleyRatio = rec.pulleyRatio,
                    lastPulleyRatio = rec.lastPulleyRatio,
                    currentFeeling = rec.currentFeeling?.name,
                    lastFeeling = rec.lastFeeling?.name
                )
            )
            rec.history.forEachIndexed { sortOrder, entry ->
                historyEntities.add(
                    HistoryEntryEntity(
                        workoutIdx = key.workoutIdx,
                        exerciseOrigIdx = key.exerciseOrigIdx,
                        variantIdx = key.variantIdx,
                        sortOrder = sortOrder,
                        dateLabel = entry.date,
                        setsJson = json.encodeToString(entry.sets),
                        pulleyRatio = entry.pulleyRatio,
                        feeling = entry.feeling?.name,
                        isDeload = entry.isDeload
                    )
                )
            }
        }

        val logEntities = normalized.sessionLogs.map { log ->
            toSessionLogEntity(log)
        }

        return RoomSnapshotBundle(
            metadata = metadata,
            workoutOrders = orders,
            selectedVariants = variants,
            sessionStates = sessions,
            exerciseRecords = recordEntities,
            historyEntries = historyEntities,
            sessionLogs = logEntities
        )
    }

    fun toExerciseRecord(
        entity: ExerciseRecordEntity?,
        historyEntities: List<HistoryEntryEntity> = emptyList()
    ): ExerciseRecord {
        val historyList = historyEntities
            .sortedBy { it.sortOrder }
            .map { h ->
                val hSets = runCatching {
                    json.decodeFromString<List<ArchivedSetEntry>>(h.setsJson)
                }.getOrDefault(emptyList())
                HistoryEntry(
                    date = h.dateLabel,
                    sets = hSets,
                    pulleyRatio = h.pulleyRatio,
                    feeling = EffortFeeling.fromStorage(h.feeling),
                    isDeload = h.isDeload
                )
            }
        if (entity == null) {
            return ExerciseRecord(history = historyList)
        }
        val curSets = runCatching {
            json.decodeFromString<List<CurrentSetEntry>>(entity.currentSetsJson)
        }.getOrDefault(emptyList())
        val lastSets = runCatching {
            json.decodeFromString<List<ArchivedSetEntry>>(entity.lastSetsJson)
        }.getOrDefault(emptyList())

        return ExerciseRecord(
            currentSets = curSets,
            lastSets = lastSets,
            lastDate = entity.lastDate,
            note = entity.note,
            pulleyRatio = entity.pulleyRatio,
            lastPulleyRatio = entity.lastPulleyRatio,
            currentFeeling = EffortFeeling.fromStorage(entity.currentFeeling),
            lastFeeling = EffortFeeling.fromStorage(entity.lastFeeling),
            history = historyList
        )
    }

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
            val list = entity.orderCsv
                .split(",")
                .mapNotNull { it.trim().toIntOrNull() }
            exerciseOrder[entity.workoutIdx.toString()] = list
        }

        val historyGrouped = bundle.historyEntries
            .sortedBy { it.sortOrder }
            .groupBy { RecordKey(it.workoutIdx, it.exerciseOrigIdx, it.variantIdx).toStorageKey() }

        val records = linkedMapOf<String, ExerciseRecord>()
        bundle.exerciseRecords.forEach { entity ->
            val key = RecordKey(entity.workoutIdx, entity.exerciseOrigIdx, entity.variantIdx).toStorageKey()
            val curSets = runCatching {
                json.decodeFromString<List<CurrentSetEntry>>(entity.currentSetsJson)
            }.getOrDefault(emptyList())
            val lastSets = runCatching {
                json.decodeFromString<List<ArchivedSetEntry>>(entity.lastSetsJson)
            }.getOrDefault(emptyList())
            val historyList = historyGrouped[key].orEmpty().map { h ->
                val hSets = runCatching {
                    json.decodeFromString<List<ArchivedSetEntry>>(h.setsJson)
                }.getOrDefault(emptyList())
                HistoryEntry(
                    date = h.dateLabel,
                    sets = hSets,
                    pulleyRatio = h.pulleyRatio,
                    feeling = EffortFeeling.fromStorage(h.feeling),
                    isDeload = h.isDeload
                )
            }

            records[key] = ExerciseRecord(
                currentSets = curSets,
                lastSets = lastSets,
                lastDate = entity.lastDate,
                note = entity.note,
                pulleyRatio = entity.pulleyRatio,
                lastPulleyRatio = entity.lastPulleyRatio,
                currentFeeling = EffortFeeling.fromStorage(entity.currentFeeling),
                lastFeeling = EffortFeeling.fromStorage(entity.lastFeeling),
                history = historyList
            )
        }

        // Sécurité : si une entrée d'historique existait sans ExerciseRecord parent
        historyGrouped.forEach { (key, entries) ->
            if (!records.containsKey(key)) {
                val historyList = entries.map { h ->
                    val hSets = runCatching {
                        json.decodeFromString<List<ArchivedSetEntry>>(h.setsJson)
                    }.getOrDefault(emptyList())
                    HistoryEntry(
                        date = h.dateLabel,
                        sets = hSets,
                        pulleyRatio = h.pulleyRatio,
                        feeling = EffortFeeling.fromStorage(h.feeling),
                        isDeload = h.isDeload
                    )
                }
                records[key] = ExerciseRecord(history = historyList)
            }
        }

        val sessionLogs = bundle.sessionLogs
            .map { toDomainSessionLog(it) }
            .sortedByDescending { it.completedAtMs }

        val rawSnapshot = BackupSnapshot(
            version = bundle.metadata?.schemaVersion ?: BackupSnapshot.CURRENT_SCHEMA_VERSION,
            updatedAt = bundle.metadata?.updatedAt ?: 0L,
            selectedVariants = selectedVariants,
            sessionStartTimes = sessionStartTimes,
            exerciseOrder = exerciseOrder,
            records = records,
            sessionLogs = sessionLogs
        )

        return BackupMigrator.normalize(rawSnapshot)
    }

    fun encodeCurrentSets(sets: List<CurrentSetEntry>): String = json.encodeToString(sets)

    fun encodeArchivedSets(sets: List<ArchivedSetEntry>): String = json.encodeToString(sets)
}
