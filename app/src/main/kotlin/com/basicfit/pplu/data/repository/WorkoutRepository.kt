package com.basicfit.pplu.data.repository

import com.basicfit.pplu.data.local.PpluDao
import com.basicfit.pplu.data.local.RoomSnapshotBundle
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExerciseRecordEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import com.basicfit.pplu.data.mapper.BackupRoomMapper
import com.basicfit.pplu.domain.logic.ArchiveSessionResult
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.ToggleSetResult
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.program.PpluProgram
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WorkoutRepository(private val dao: PpluDao) {

    private val writeMutex = Mutex()

    val snapshotFlow: Flow<BackupSnapshot> = combine(
        combine(
            dao.observeMetadata(),
            dao.observeWorkoutOrders(),
            dao.observeSelectedVariants()
        ) { metadata, orders, variants ->
            Triple(metadata, orders, variants)
        },
        combine(
            dao.observeSessionStates(),
            dao.observeExerciseRecords(),
            dao.observeHistoryEntries()
        ) { sessions, records, history ->
            Triple(sessions, records, history)
        }
    ) { left, right ->
        val bundle = RoomSnapshotBundle(
            metadata = left.first,
            workoutOrders = left.second,
            selectedVariants = left.third,
            sessionStates = right.first,
            exerciseRecords = right.second,
            historyEntries = right.third
        )
        BackupRoomMapper.toDomainSnapshot(bundle)
    }

    suspend fun getSnapshot(): BackupSnapshot {
        val bundle = dao.getSnapshotBundle()
        return BackupRoomMapper.toDomainSnapshot(bundle)
    }

    suspend fun exportJsonSnapshot(prettyPrint: Boolean = true): String {
        val snapshot = getSnapshot()
        return BackupMigrator.encodeToJson(snapshot, prettyPrint = prettyPrint)
    }

    suspend fun importPreparedBackup(prepared: PreparedImport, mode: ImportMode): BackupSnapshot =
        writeMutex.withLock {
            val targetSnapshot = when (mode) {
                ImportMode.REPLACE -> prepared.snapshot
                ImportMode.SAFE_MERGE -> {
                    val local = getSnapshot()
                    BackupMigrator.mergeSnapshots(local, prepared.snapshot)
                }
            }
            val bundle = BackupRoomMapper.toRoomBundle(targetSnapshot)
            dao.replaceAllSnapshot(bundle)
            targetSnapshot
        }

    suspend fun setVariant(workoutIdx: Int, origIdx: Int, variantIdx: Int) = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val safeV = variantIdx.coerceIn(ex.variants.indices)
        dao.upsertSelectedVariant(SelectedVariantEntity(workoutIdx, origIdx, safeV))
        touchMetadata()
    }

    suspend fun moveExerciseOrder(workoutIdx: Int, posIdx: Int, delta: Int): Boolean = writeMutex.withLock {
        val current = getSnapshot()
        val order = (current.exerciseOrder[workoutIdx.toString()] ?: PpluProgram.defaultOrder(workoutIdx)).toMutableList()
        if (!PpluProgram.canSwapPositions(workoutIdx, order, posIdx, delta)) return@withLock false
        val target = posIdx + delta
        val tmp = order[posIdx]
        order[posIdx] = order[target]
        order[target] = tmp
        dao.upsertWorkoutOrder(WorkoutOrderEntity(workoutIdx, order.joinToString(",")))
        touchMetadata()
        true
    }

    suspend fun resetWorkoutOrder(workoutIdx: Int) = writeMutex.withLock {
        val def = PpluProgram.defaultOrder(workoutIdx)
        dao.upsertWorkoutOrder(WorkoutOrderEntity(workoutIdx, def.joinToString(",")))
        touchMetadata()
    }

    suspend fun updateSetMetric(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        setIdx: Int,
        kg: String? = null,
        reps: String? = null
    ) = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)
        val curSet = rec.currentSets.getOrNull(setIdx) ?: return@withLock

        val nextSet = curSet.copy(
            kg = kg ?: curSet.kg,
            reps = reps ?: curSet.reps
        )
        val updatedSets = rec.currentSets.toMutableList()
        updatedSets[setIdx] = nextSet
        val updatedRec = rec.copy(currentSets = updatedSets)

        persistRecordOnly(key, updatedRec)

        if (nextSet.kg.trim().isNotEmpty() || nextSet.reps.trim().isNotEmpty()) {
            ensureSessionTimerStartedLocked(current, workoutIdx)
        }
        touchMetadata()
    }

    suspend fun toggleSetDone(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        setIdx: Int
    ): ToggleSetResult? = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock null
        val variant = ex.variants.getOrNull(variantIdx)
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)

        val res = SetValidationEngine.toggleSetDone(ex, variant, rec, setIdx)
        persistRecordOnly(key, res.updatedRecord)
        if (res.shouldEnsureSessionTimer) {
            ensureSessionTimerStartedLocked(current, workoutIdx)
        }
        touchMetadata()
        res
    }

    suspend fun setPulleyRatio(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        ratio: Int
    ): Int = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock 0
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)
        val (updatedRec, convertedCount) = PulleyCalculator.applyPulleyRatioChange(rec, ratio)
        persistRecordOnly(key, updatedRec)
        touchMetadata()
        convertedCount
    }

    suspend fun updateNote(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        note: String
    ) = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)
        persistRecordOnly(key, rec.copy(note = note))
        touchMetadata()
    }

    suspend fun prefillFromLastSession(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int
    ): Pair<Boolean, Boolean> = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock (false to false)
        val variant = ex.variants.getOrNull(variantIdx)
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)
        val (updatedRec, converted) = SetValidationEngine.prefillFromLastSession(ex, variant, rec)
        if (updatedRec == rec) return@withLock (false to false)
        persistRecordOnly(key, updatedRec)
        touchMetadata()
        true to converted
    }

    suspend fun clearCurrentSets(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int
    ) = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)
        val cleared = List(ex.numSets) { CurrentSetEntry() }
        persistRecordOnly(key, rec.copy(currentSets = cleared))
        touchMetadata()
    }

    suspend fun restoreHistoryEntry(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        historyIdx: Int
    ): Pair<String?, Boolean> = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock (null to false)
        val variant = ex.variants.getOrNull(variantIdx)
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)
        val entryDate = rec.history.getOrNull(historyIdx)?.date ?: return@withLock (null to false)
        val (updatedRec, converted) = SetValidationEngine.restoreHistoryEntry(ex, variant, rec, historyIdx)
        persistRecordOnly(key, updatedRec)
        touchMetadata()
        entryDate to converted
    }

    suspend fun deleteHistoryEntry(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        historyIdx: Int
    ) = writeMutex.withLock {
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val current = getSnapshot()
        val key = RecordKey(workoutIdx, origIdx, variantIdx).toStorageKey()
        val rec = SetValidationEngine.normalizeRecord(current.records[key], ex.numSets)
        if (historyIdx !in rec.history.indices) return@withLock
        val nextHistory = rec.history.toMutableList().apply { removeAt(historyIdx) }
        val updatedRec = rec.copy(history = nextHistory)
        val historyEntities = nextHistory.mapIndexed { idx, entry ->
            com.basicfit.pplu.data.local.entities.HistoryEntryEntity(
                workoutIdx = workoutIdx,
                exerciseOrigIdx = origIdx,
                variantIdx = variantIdx,
                sortOrder = idx,
                dateLabel = entry.date,
                setsJson = BackupRoomMapper.encodeArchivedSets(entry.sets),
                pulleyRatio = entry.pulleyRatio
            )
        }
        dao.replaceHistoryForVariant(workoutIdx, origIdx, variantIdx, historyEntities)
        persistRecordOnly(key, updatedRec)
        touchMetadata()
    }

    suspend fun resetSessionTimer(workoutIdx: Int) = writeMutex.withLock {
        dao.deleteSessionState(workoutIdx)
        touchMetadata()
    }

    suspend fun archiveWorkoutSession(workoutIdx: Int): ArchiveSessionResult = writeMutex.withLock {
        val current = getSnapshot()
        val nowMs = System.currentTimeMillis()
        val todayStr = SimpleDateFormat("dd/MM/yy", Locale.FRANCE).format(Date(nowMs))
        val res = SetValidationEngine.archiveWorkoutSession(current, workoutIdx, todayStr, nowMs)
        if (res.archivedExercisesCount > 0) {
            dao.replaceAllSnapshot(BackupRoomMapper.toRoomBundle(res.updatedSnapshot))
        }
        res
    }

    private suspend fun persistRecordOnly(rawKey: String, record: ExerciseRecord) {
        val parsed = RecordKey.parse(rawKey) ?: return
        dao.upsertExerciseRecord(
            ExerciseRecordEntity(
                workoutIdx = parsed.workoutIdx,
                exerciseOrigIdx = parsed.exerciseOrigIdx,
                variantIdx = parsed.variantIdx,
                currentSetsJson = BackupRoomMapper.encodeCurrentSets(record.currentSets),
                lastSetsJson = BackupRoomMapper.encodeArchivedSets(record.lastSets),
                lastDate = record.lastDate,
                note = record.note,
                pulleyRatio = record.pulleyRatio,
                lastPulleyRatio = record.lastPulleyRatio
            )
        )
    }

    private suspend fun ensureSessionTimerStartedLocked(snapshot: BackupSnapshot, workoutIdx: Int) {
        val nowMs = System.currentTimeMillis()
        val existing = snapshot.sessionStartTimes[workoutIdx.toString()]
        if (existing == null || existing <= 0L || (nowMs - existing) > SetValidationEngine.SESSION_STALE_MS) {
            dao.upsertSessionState(SessionStateEntity(workoutIdx = workoutIdx, startedAtMs = nowMs))
        }
    }

    private suspend fun touchMetadata() {
        dao.upsertMetadata(
            BackupMetadataEntity(
                id = 1,
                schemaVersion = BackupSnapshot.CURRENT_SCHEMA_VERSION,
                updatedAt = System.currentTimeMillis()
            )
        )
    }
}
