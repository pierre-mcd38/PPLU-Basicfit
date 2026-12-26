package com.basicfit.pplu.data.repository

import com.basicfit.pplu.data.local.ExerciseHistoryReplacement
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.local.PpluLocalStore
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExercisePerformanceEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.local.entities.SessionStateEntity
import com.basicfit.pplu.data.local.entities.WorkoutOrderEntity
import com.basicfit.pplu.data.mapper.BackupRoomMapper
import com.basicfit.pplu.domain.logic.ArchiveSessionResult
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.ExercisePerformanceMerger
import com.basicfit.pplu.domain.logic.MetricFormatters
import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.logic.PulleyCalculator
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.logic.ToggleSetResult
import com.basicfit.pplu.domain.model.BackupSnapshot
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.PreparedImport
import com.basicfit.pplu.domain.model.RecordKey
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import com.basicfit.pplu.domain.program.PpluProgram
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class WorkoutRepository(private val localStore: PpluLocalStore) {

    constructor(database: PpluDatabase) : this(PpluLocalStore(database))

    private val configDao = localStore.configDao
    private val sessionLogDao = localStore.sessionLogDao
    private val exerciseDataDao = localStore.exerciseDataDao
    private val writeMutex = Mutex()

    val snapshotFlow: Flow<BackupSnapshot> =
        localStore.observeSnapshotBundle().map(BackupRoomMapper::toDomainSnapshot)

    suspend fun getSnapshot(): BackupSnapshot =
        BackupRoomMapper.toDomainSnapshot(localStore.getSnapshotBundle())

    suspend fun exportJsonSnapshot(
        prettyPrint: Boolean = true,
        activeProgram: TrainingProgram = TrainingProgram.PPL_U
    ): String {
        val snapshot = getSnapshot().copy(activeProgram = activeProgram.id)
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
            localStore.replaceAllSnapshot(BackupRoomMapper.toRoomBundle(targetSnapshot))
            targetSnapshot
        }

    suspend fun setVariant(workoutIdx: Int, origIdx: Int, variantIdx: Int) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val safeV = variantIdx.coerceIn(ex.variants.indices)
        configDao.upsertSelectedVariant(SelectedVariantEntity(workoutIdx, origIdx, safeV))
        touchMetadata()
    }

    suspend fun moveExerciseOrder(workoutIdx: Int, posIdx: Int, delta: Int): Boolean = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val rawOrder = configDao.getWorkoutOrder(workoutIdx)?.orderCsv
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
        val order = (if (rawOrder != null && PpluProgram.isValidWorkoutOrder(workoutIdx, rawOrder)) {
            rawOrder
        } else {
            PpluProgram.defaultOrder(workoutIdx)
        }).toMutableList()

        if (!PpluProgram.canSwapPositions(workoutIdx, order, posIdx, delta)) return@withLock false
        val target = posIdx + delta
        val tmp = order[posIdx]
        order[posIdx] = order[target]
        order[target] = tmp
        configDao.upsertWorkoutOrder(WorkoutOrderEntity(workoutIdx, order.joinToString(",")))
        touchMetadata()
        true
    }

    suspend fun resetWorkoutOrder(workoutIdx: Int) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val def = PpluProgram.defaultOrder(workoutIdx)
        configDao.upsertWorkoutOrder(WorkoutOrderEntity(workoutIdx, def.joinToString(",")))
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
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        val curSet = rec.currentSets.getOrNull(setIdx) ?: return@withLock

        val nextSet = curSet.copy(
            kg = kg ?: curSet.kg,
            reps = reps ?: curSet.reps
        )
        val updatedSets = rec.currentSets.toMutableList()
        updatedSets[setIdx] = nextSet
        persistDraftLocked(key, rec.copy(currentSets = updatedSets).toSlotDraft())

        if (nextSet.kg.trim().isNotEmpty() || nextSet.reps.trim().isNotEmpty()) {
            ensureSessionTimerStartedLocked(workoutIdx)
        }
        touchMetadata()
    }

    suspend fun toggleSetDone(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        setIdx: Int
    ): ToggleSetResult? = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock null
        val variant = ex.variants.getOrNull(variantIdx)
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)

        val res = SetValidationEngine.toggleSetDone(ex, variant, rec, setIdx)
        persistDraftLocked(key, res.updatedRecord.toSlotDraft())
        if (res.shouldEnsureSessionTimer) {
            ensureSessionTimerStartedLocked(workoutIdx)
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
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock 0
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(key)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        val prevRatio = PulleyCalculator.normalizeRatio(rec.pulleyRatio)
        val nextRatio = PulleyCalculator.normalizeRatio(ratio)
        val (updatedRec, convertedCount) = PulleyCalculator.applyPulleyRatioChange(rec, nextRatio)

        exerciseDataDao.upsertExercisePerformance(
            BackupRoomMapper.toExercisePerformanceEntity(exerciseId, updatedRec.toPerformance())
        )
        if (prevRatio != nextRatio) {
            persistDraftLocked(key, updatedRec.toSlotDraft())
            convertSiblingDraftsPulleyRatioLocked(exerciseId, key, prevRatio, nextRatio)
        }
        touchMetadata()
        convertedCount
    }

    suspend fun updateNote(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        note: String
    ) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(key)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        exerciseDataDao.upsertExercisePerformance(
            BackupRoomMapper.toExercisePerformanceEntity(exerciseId, rec.copy(note = note).toPerformance())
        )
        touchMetadata()
    }

    suspend fun setCurrentFeeling(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        feeling: EffortFeeling?
    ) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        persistDraftLocked(key, rec.copy(currentFeeling = feeling).toSlotDraft())
        touchMetadata()
    }

    suspend fun prefillFromLastSession(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int
    ): Pair<Boolean, Boolean> = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock (false to false)
        val variant = ex.variants.getOrNull(variantIdx)
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        val (updatedRec, converted) = SetValidationEngine.prefillFromLastSession(ex, variant, rec)
        if (updatedRec == rec) return@withLock (false to false)
        persistDraftLocked(key, updatedRec.toSlotDraft())
        touchMetadata()
        true to converted
    }

    suspend fun applyProgressionTarget(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        deload: DeloadConfig = DeloadConfig()
    ): Pair<Boolean, Boolean> = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock (false to false)
        val variant = ex.variants.getOrNull(variantIdx)
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        val advice = ProgressionEngine.getAdvice(ex, variant, rec, deload) ?: return@withLock (false to false)
        val (updatedRec, converted) = SetValidationEngine.applyProgressionTarget(ex, variant, rec, advice, deload)
        if (updatedRec == rec) return@withLock (false to converted)
        persistDraftLocked(key, updatedRec.toSlotDraft())
        ensureSessionTimerStartedLocked(workoutIdx)
        touchMetadata()
        true to converted
    }

    suspend fun clearCurrentSets(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int
    ): List<CurrentSetEntry> = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock emptyList()
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        val previousSets = rec.currentSets
        exerciseDataDao.deleteSlotDraft(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)
        touchMetadata()
        previousSets
    }

    suspend fun restoreCurrentSets(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        sets: List<CurrentSetEntry>
    ) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        val restored = SetValidationEngine.normalizeRecord(rec.copy(currentSets = sets), ex.numSets).currentSets
        persistDraftLocked(key, rec.copy(currentSets = restored).toSlotDraft())
        if (SetValidationEngine.hasAnyCurrentSetData(restored)) {
            ensureSessionTimerStartedLocked(workoutIdx)
        }
        touchMetadata()
    }

    suspend fun applyWeightToOpenSets(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        weightKg: String
    ): Int = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock 0
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = false)
        var updatedCount = 0
        val updatedSets = rec.currentSets.map { s ->
            if (!s.done) {
                updatedCount++
                s.copy(kg = weightKg)
            } else {
                s
            }
        }
        if (updatedCount > 0) {
            persistDraftLocked(key, rec.copy(currentSets = updatedSets).toSlotDraft())
            ensureSessionTimerStartedLocked(workoutIdx)
            touchMetadata()
        }
        updatedCount
    }

    suspend fun restoreHistoryEntry(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        historyIdx: Int
    ): Pair<String?, Boolean> = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock (null to false)
        val variant = ex.variants.getOrNull(variantIdx)
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = true)
        val entryDate = rec.history.getOrNull(historyIdx)?.date ?: return@withLock (null to false)
        val (updatedRec, converted) = SetValidationEngine.restoreHistoryEntry(ex, variant, rec, historyIdx)
        persistDraftLocked(key, updatedRec.toSlotDraft())
        touchMetadata()
        entryDate to converted
    }

    suspend fun deleteHistoryEntry(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        historyIdx: Int
    ): HistoryEntry? = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock null
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(key)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = true)
        if (historyIdx !in rec.history.indices) return@withLock null
        val removed = rec.history[historyIdx]
        val nextHistory = rec.history.toMutableList().apply { removeAt(historyIdx) }
        val historyEntities = BackupRoomMapper.toHistoryEntryEntities(exerciseId, nextHistory)
        exerciseDataDao.replaceHistoryForExercise(exerciseId, historyEntities)
        exerciseDataDao.upsertExercisePerformance(
            BackupRoomMapper.toExercisePerformanceEntity(exerciseId, rec.copy(history = nextHistory).toPerformance())
        )
        touchMetadata()
        removed
    }

    suspend fun insertHistoryEntry(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        index: Int,
        entry: HistoryEntry
    ) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val ex = PpluProgram.exerciseAt(workoutIdx, origIdx) ?: return@withLock
        val key = RecordKey(workoutIdx, origIdx, variantIdx)
        val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(key)
        val rec = loadCompositeRecordLocked(key, ex.numSets, includeHistory = true)
        val nextHistory = rec.history.toMutableList().apply {
            add(index.coerceIn(0, size), entry)
        }
        val historyEntities = BackupRoomMapper.toHistoryEntryEntities(exerciseId, nextHistory)
        exerciseDataDao.replaceHistoryForExercise(exerciseId, historyEntities)
        exerciseDataDao.upsertExercisePerformance(
            BackupRoomMapper.toExercisePerformanceEntity(exerciseId, rec.copy(history = nextHistory).toPerformance())
        )
        touchMetadata()
    }

    suspend fun deleteSessionLog(logId: String) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        sessionLogDao.deleteSessionLog(logId)
        touchMetadata()
    }

    suspend fun restoreSessionLog(log: WorkoutSessionLog) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        sessionLogDao.upsertSessionLog(BackupRoomMapper.toSessionLogEntity(log))
        touchMetadata()
    }

    suspend fun resetSessionTimer(workoutIdx: Int) = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        sessionLogDao.deleteSessionState(workoutIdx)
        touchMetadata()
    }

    suspend fun resetAllData() = writeMutex.withLock {
        val empty = BackupMigrator.createEmptySnapshot().copy(updatedAt = 0L)
        localStore.replaceAllSnapshot(BackupRoomMapper.toRoomBundle(empty))
    }

    suspend fun archiveWorkoutSession(
        workoutIdx: Int,
        deload: DeloadConfig = DeloadConfig()
    ): ArchiveSessionResult = writeMutex.withLock {
        ensureSchemaUpToDateLocked()
        val current = getSnapshot()
        val nowMs = System.currentTimeMillis()
        val todayStr = MetricFormatters.formatShortDate(nowMs)
        val res = SetValidationEngine.archiveWorkoutSession(current, workoutIdx, todayStr, nowMs, deload)
        val createdLog = res.createdLog
        if (res.archivedExercisesCount > 0 && createdLog != null) {
            val updatedPerformances = mutableListOf<ExercisePerformanceEntity>()
            val historyReplacements = mutableListOf<ExerciseHistoryReplacement>()
            res.archivedExerciseIds.distinct().forEach { exerciseId ->
                val perf = res.updatedSnapshot.exercisePerformances[exerciseId] ?: return@forEach
                updatedPerformances.add(BackupRoomMapper.toExercisePerformanceEntity(exerciseId, perf))
                historyReplacements.add(
                    ExerciseHistoryReplacement(
                        exerciseId = exerciseId,
                        entries = BackupRoomMapper.toHistoryEntryEntities(exerciseId, perf.history)
                    )
                )
            }
            localStore.archiveSessionTargeted(
                workoutIdx = workoutIdx,
                updatedPerformances = updatedPerformances,
                historyReplacements = historyReplacements,
                clearedDraftKeys = res.archivedRecordKeys,
                sessionLog = BackupRoomMapper.toSessionLogEntity(createdLog),
                metadata = BackupMetadataEntity(
                    id = 1,
                    schemaVersion = BackupSnapshot.CURRENT_SCHEMA_VERSION,
                    updatedAt = res.updatedSnapshot.updatedAt
                )
            )
        }
        res
    }

    private suspend fun loadCompositeRecordLocked(
        key: RecordKey,
        numSets: Int,
        includeHistory: Boolean
    ): ExerciseRecord {
        val exerciseId = PpluProgram.canonicalExerciseIdOrFallback(key)
        val perfEntity = exerciseDataDao.getExercisePerformance(exerciseId)
        val historyEntities = if (includeHistory) exerciseDataDao.getHistoryForExercise(exerciseId) else emptyList()
        val draftEntity = exerciseDataDao.getSlotDraft(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)
        val perf = BackupRoomMapper.toExercisePerformance(perfEntity, historyEntities)
        val draft = BackupRoomMapper.toWorkoutSlotDraft(draftEntity)
        return SetValidationEngine.normalizeRecord(ExerciseRecord.compose(perf, draft), numSets)
    }

    private suspend fun persistDraftLocked(key: RecordKey, draft: WorkoutSlotDraft) {
        if (ExercisePerformanceMerger.hasMeaningfulDraft(draft)) {
            exerciseDataDao.upsertSlotDraft(BackupRoomMapper.toWorkoutSlotDraftEntity(key, draft))
        } else {
            exerciseDataDao.deleteSlotDraft(key.workoutIdx, key.exerciseOrigIdx, key.variantIdx)
        }
    }

    private suspend fun convertSiblingDraftsPulleyRatioLocked(
        exerciseId: String,
        activeKey: RecordKey,
        prevRatio: Int,
        nextRatio: Int
    ) {
        PpluProgram.slotsForExerciseId(exerciseId).forEach { siblingKey ->
            if (siblingKey == activeKey) return@forEach
            val siblingEntity = exerciseDataDao.getSlotDraft(
                siblingKey.workoutIdx,
                siblingKey.exerciseOrigIdx,
                siblingKey.variantIdx
            ) ?: return@forEach
            val siblingDraft = BackupRoomMapper.toWorkoutSlotDraft(siblingEntity)
            val convertedSets = siblingDraft.currentSets.map { s ->
                if (s.kg.trim().isNotEmpty()) {
                    s.copy(kg = PulleyCalculator.convertPulleyWeight(s.kg, prevRatio, nextRatio))
                } else {
                    s
                }
            }
            persistDraftLocked(siblingKey, siblingDraft.copy(currentSets = convertedSets))
        }
    }

    private suspend fun ensureSessionTimerStartedLocked(workoutIdx: Int) {
        val nowMs = System.currentTimeMillis()
        val existing = sessionLogDao.getSessionState(workoutIdx)?.startedAtMs
        if (existing == null || existing <= 0L || (nowMs - existing) > SetValidationEngine.SESSION_STALE_MS) {
            sessionLogDao.upsertSessionState(SessionStateEntity(workoutIdx = workoutIdx, startedAtMs = nowMs))
        }
    }

    private suspend fun ensureSchemaUpToDateLocked() {
        val currentVersion = configDao.getMetadata()?.schemaVersion ?: return
        if (currentVersion < BackupSnapshot.CURRENT_SCHEMA_VERSION) {
            val migrated = BackupRoomMapper.toDomainSnapshot(localStore.getSnapshotBundle())
            localStore.replaceAllSnapshot(BackupRoomMapper.toRoomBundle(migrated))
        }
    }

    private suspend fun touchMetadata() {
        configDao.upsertMetadata(
            BackupMetadataEntity(
                id = 1,
                schemaVersion = BackupSnapshot.CURRENT_SCHEMA_VERSION,
                updatedAt = System.currentTimeMillis()
            )
        )
    }
}
