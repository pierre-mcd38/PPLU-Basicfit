package com.basicfit.pplu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.ImportMode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutRepositoryOperationsTest {

    private lateinit var db: PpluDatabase
    private lateinit var repository: WorkoutRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PpluDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun targetedOperationsApplyProgressionArchiveAndDeleteLog() = runTest {
        val seedJson = """
            {
              "version": 7,
              "updatedAt": 1000,
              "records": {
                "0_0_0": {
                  "lastSets": [
                    {"kg": "70", "reps": "8"},
                    {"kg": "70", "reps": "8"},
                    {"kg": "70", "reps": "8"}
                  ],
                  "lastDate": "01/12/26"
                }
              }
            }
        """.trimIndent()
        repository.importPreparedBackup(
            BackupMigrator.parseAndPrepareImport(seedJson).getOrThrow(),
            ImportMode.REPLACE
        )

        // Apply coach progression target -> UpWeight to 72.5 x 6
        val (applied, converted) = repository.applyProgressionTarget(0, 0, 0)
        assertTrue(applied)
        assertTrue(!converted)

        // Edit S2 reps & toggle S1/S2/S3 done
        repository.updateSetMetric(0, 0, 0, 1, reps = "7")
        repository.updateNote(0, 0, 0, "Siège cran 3")
        val toggleRes = requireNotNull(repository.toggleSetDone(0, 0, 0, 0))
        assertTrue(toggleRes.nowDone)

        val midSnap = repository.getSnapshot()
        val rec = midSnap.recordFor(0, 0, 0)
        assertEquals("72.5", rec.currentSets[0].kg)
        assertEquals("7", rec.currentSets[1].reps)
        assertEquals("Siège cran 3", rec.note)
        assertNotNull(midSnap.sessionStartTimes["0"])

        // Archive workout -> creates WorkoutSessionLog & clears current sets
        val archiveRes = repository.archiveWorkoutSession(0)
        assertEquals(1, archiveRes.archivedExercisesCount)
        val createdLog = requireNotNull(archiveRes.createdLog)
        assertEquals(3, createdLog.completedSets)
        assertTrue(createdLog.totalVolumeKg > 0.0)

        val afterArchive = repository.getSnapshot()
        assertEquals(1, afterArchive.sessionLogs.size)
        assertEquals(createdLog.id, afterArchive.sessionLogs[0].id)

        // Delete session log keeps exercise history intact
        repository.deleteSessionLog(createdLog.id)
        val afterDelete = repository.getSnapshot()
        assertTrue(afterDelete.sessionLogs.isEmpty())
        assertEquals(1, afterDelete.recordFor(0, 0, 0).history.size)
    }

    @Test
    fun undoOperationsRestoreClearedSetsHistoryEntryAndSessionLog() = runTest {
        val seedJson = """
            {
              "version": 7,
              "updatedAt": 2000,
              "records": {
                "0_0_0": {
                  "currentSets": [
                    {"kg": "80", "reps": "8", "done": true},
                    {"kg": "80", "reps": "7", "done": false},
                    {"kg": "75", "reps": "8", "done": false}
                  ],
                  "history": [
                    {"date": "05/12/26", "sets": [{"kg": "77.5", "reps": "8"}]},
                    {"date": "01/12/26", "sets": [{"kg": "75", "reps": "8"}]}
                  ]
                }
              },
              "sessionLogs": [
                {
                  "id": "0_2000",
                  "workoutIdx": 0,
                  "completedAtMs": 2000,
                  "dateLabel": "05/12/26",
                  "durationMin": 45,
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 6200.0,
                  "prCount": 1
                }
              ]
            }
        """.trimIndent()
        repository.importPreparedBackup(
            BackupMigrator.parseAndPrepareImport(seedJson).getOrThrow(),
            ImportMode.REPLACE
        )

        // 1. applyWeightToOpenSets updates only non-done sets
        val updatedCount = repository.applyWeightToOpenSets(0, 0, 0, "82.5")
        assertEquals(2, updatedCount)
        val afterPlateApply = repository.getSnapshot().recordFor(0, 0, 0)
        assertEquals("80", afterPlateApply.currentSets[0].kg)
        assertTrue(afterPlateApply.currentSets[0].done)
        assertEquals("82.5", afterPlateApply.currentSets[1].kg)
        assertEquals("82.5", afterPlateApply.currentSets[2].kg)

        // 2. clearCurrentSets -> restoreCurrentSets
        val previousSets = repository.clearCurrentSets(0, 0, 0)
        assertEquals("80", previousSets[0].kg)
        assertTrue(repository.getSnapshot().recordFor(0, 0, 0).currentSets.all { it.kg.isEmpty() && !it.done })

        repository.restoreCurrentSets(0, 0, 0, previousSets)
        val restoredSets = repository.getSnapshot().recordFor(0, 0, 0).currentSets
        assertEquals(listOf(
            CurrentSetEntry("80", "8", true),
            CurrentSetEntry("82.5", "7", false),
            CurrentSetEntry("82.5", "8", false)
        ), restoredSets)

        // 3. deleteHistoryEntry -> insertHistoryEntry at exact index
        val removedHist = requireNotNull(repository.deleteHistoryEntry(0, 0, 0, 0))
        assertEquals("05/12/26", removedHist.date)
        assertEquals(1, repository.getSnapshot().recordFor(0, 0, 0).history.size)

        repository.insertHistoryEntry(0, 0, 0, 0, removedHist)
        val restoredHist = repository.getSnapshot().recordFor(0, 0, 0).history
        assertEquals(2, restoredHist.size)
        assertEquals("05/12/26", restoredHist[0].date)
        assertEquals(listOf(ArchivedSetEntry("77.5", "8")), restoredHist[0].sets)
        assertEquals("01/12/26", restoredHist[1].date)

        // 4. deleteSessionLog -> restoreSessionLog
        val log = repository.getSnapshot().sessionLogs.single()
        repository.deleteSessionLog(log.id)
        assertTrue(repository.getSnapshot().sessionLogs.isEmpty())

        repository.restoreSessionLog(log)
        val restoredLogs = repository.getSnapshot().sessionLogs
        assertEquals(1, restoredLogs.size)
        assertEquals(log.id, restoredLogs[0].id)
        assertEquals(6200.0, restoredLogs[0].totalVolumeKg, 0.01)
    }

    @Test
    fun coachingOperationsPersistFeelingAndDeloadArchive() = runTest {
        val seedJson = """
            {
              "version": 7,
              "updatedAt": 3000,
              "records": {
                "0_0_0": {
                  "lastSets": [
                    {"kg": "70", "reps": "8"},
                    {"kg": "70", "reps": "8"},
                    {"kg": "70", "reps": "8"}
                  ],
                  "lastDate": "01/12/26"
                }
              }
            }
        """.trimIndent()
        repository.importPreparedBackup(
            BackupMigrator.parseAndPrepareImport(seedJson).getOrThrow(),
            ImportMode.REPLACE
        )

        repository.setCurrentFeeling(0, 0, 0, EffortFeeling.TARGET)
        val deload = DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        val (applied, _) = repository.applyProgressionTarget(0, 0, 0, deload)
        assertTrue(applied)

        val midRec = repository.getSnapshot().recordFor(0, 0, 0)
        assertEquals(EffortFeeling.TARGET, midRec.currentFeeling)
        assertEquals("60", midRec.currentSets[0].kg)

        val archiveRes = repository.archiveWorkoutSession(0, deload)
        assertTrue(requireNotNull(archiveRes.createdLog).isDeload)
        val after = repository.getSnapshot().recordFor(0, 0, 0)
        assertEquals("01/12/26", after.lastDate)
        assertTrue(after.history.first().isDeload)
        assertEquals(EffortFeeling.TARGET, after.history.first().feeling)
    }

    @Test
    fun archiveWorkoutSessionUpdatesOnlyTargetWorkoutWithoutTouchingOtherWorkouts() = runTest {
        repository.importPreparedBackup(
            BackupMigrator.parseAndPrepareImport(multiWorkoutSeedJson).getOrThrow(),
            ImportMode.REPLACE
        )

        val configDao = db.workoutConfigDao()
        val sessionLogDao = db.sessionLogDao()
        val exerciseDao = db.exerciseDataDao()
        val beforeOtherPerf = requireNotNull(exerciseDao.getExercisePerformance("lat_pulldown_machine"))
        val beforeOtherHistory = exerciseDao.getHistoryForExercise("lat_pulldown_machine")
        val beforeOtherDraft = requireNotNull(exerciseDao.getSlotDraft(1, 0, 0))
        val beforeOtherSessionState = requireNotNull(sessionLogDao.getSessionState(1))
        val beforeOtherOrder = requireNotNull(configDao.getWorkoutOrder(1))
        val beforeUnselectedVariant = requireNotNull(exerciseDao.getExercisePerformance("flat_bench_db"))
        assertEquals(2, beforeOtherHistory.size)

        val archiveRes = repository.archiveWorkoutSession(0)
        assertEquals(1, archiveRes.archivedExercisesCount)
        val createdLog = requireNotNull(archiveRes.createdLog)

        // Target workout 0 is archived, its session_state & draft are cleared
        assertEquals(null, sessionLogDao.getSessionState(0))
        assertEquals(null, exerciseDao.getSlotDraft(0, 0, 0))
        assertEquals(1, exerciseDao.getHistoryForExercise("chest_press_machine").size)

        // Unrelated workout 1 rows (including SQLite auto-generated history IDs) & unselected 0_0_1 are untouched
        assertEquals(beforeOtherPerf, exerciseDao.getExercisePerformance("lat_pulldown_machine"))
        assertEquals(beforeOtherHistory, exerciseDao.getHistoryForExercise("lat_pulldown_machine"))
        assertEquals(beforeOtherDraft, exerciseDao.getSlotDraft(1, 0, 0))
        assertEquals(beforeOtherSessionState, sessionLogDao.getSessionState(1))
        assertEquals(beforeOtherOrder, configDao.getWorkoutOrder(1))
        assertEquals(beforeUnselectedVariant, exerciseDao.getExercisePerformance("flat_bench_db"))

        val logs = sessionLogDao.getSessionLogs()
        assertEquals(2, logs.size)
        assertTrue(logs.any { it.id == createdLog.id })
        assertTrue(logs.any { it.id == "1_3500000" })
    }

    @Test
    fun sharedExerciseSharesDurableStateAndKeepsDraftsAndPulleyConsistentAcrossWorkouts() = runTest {
        // Note edited in PUSH reflects immediately in UPPER (incline_press_db)
        repository.updateNote(0, 2, 1, "Banc cran 3")
        assertEquals("Banc cran 3", repository.getSnapshot().recordFor(3, 0, 0).note)

        // Drafts & feelings remain completely independent between PUSH and UPPER
        repository.updateSetMetric(0, 2, 1, 0, kg = "30", reps = "10")
        repository.setCurrentFeeling(0, 2, 1, EffortFeeling.EASY)
        repository.updateSetMetric(3, 0, 0, 0, kg = "34", reps = "8")
        repository.setCurrentFeeling(3, 0, 0, EffortFeeling.FAILURE)

        val beforeArchive = repository.getSnapshot()
        assertEquals("30", beforeArchive.recordFor(0, 2, 1).currentSets[0].kg)
        assertEquals(EffortFeeling.EASY, beforeArchive.recordFor(0, 2, 1).currentFeeling)
        assertEquals("34", beforeArchive.recordFor(3, 0, 0).currentSets[0].kg)
        assertEquals(EffortFeeling.FAILURE, beforeArchive.recordFor(3, 0, 0).currentFeeling)

        // Archiving PUSH updates UPPER lastSets/history without wiping UPPER draft
        repository.setVariant(0, 2, 1)
        repository.archiveWorkoutSession(0)
        val afterArchive = repository.getSnapshot()
        assertEquals("30", afterArchive.recordFor(3, 0, 0).lastSets[0].kg)
        assertEquals(1, afterArchive.recordFor(3, 0, 0).history.size)
        assertEquals("34", afterArchive.recordFor(3, 0, 0).currentSets[0].kg)
        assertEquals(EffortFeeling.FAILURE, afterArchive.recordFor(3, 0, 0).currentFeeling)

        // Shared pulley ratio change converts sibling draft weights too (lateral_raise_cable: 0_3_0 & 3_4_1)
        repository.updateSetMetric(0, 3, 0, 0, kg = "10", reps = "12")
        repository.updateSetMetric(3, 4, 1, 0, kg = "12", reps = "10")
        repository.setPulleyRatio(0, 3, 0, 2)
        val afterPulley = repository.getSnapshot()
        assertEquals(2, afterPulley.recordFor(0, 3, 0).pulleyRatio)
        assertEquals(2, afterPulley.recordFor(3, 4, 1).pulleyRatio)
        assertEquals("20", afterPulley.recordFor(0, 3, 0).currentSets[0].kg)
        assertEquals("24", afterPulley.recordFor(3, 4, 1).currentSets[0].kg)
    }

    private val multiWorkoutSeedJson = """
            {
              "version": 7,
              "updatedAt": 4000,
              "selectedVariants": {
                "0_0": 0,
                "1_0": 0
              },
              "sessionStartTimes": {
                "0": 4000000,
                "1": 3500000
              },
              "exerciseOrder": {
                "1": [1, 0, 2, 3, 4, 5]
              },
              "records": {
                "0_0_0": {
                  "currentSets": [
                    {"kg": "80", "reps": "8", "done": true},
                    {"kg": "80", "reps": "8", "done": true},
                    {"kg": "80", "reps": "8", "done": true}
                  ]
                },
                "0_0_1": {
                  "note": "Variante non sélectionnée",
                  "lastSets": [
                    {"kg": "60", "reps": "10"}
                  ],
                  "lastDate": "02/12/26"
                },
                "1_0_0": {
                  "currentSets": [
                    {"kg": "55", "reps": "10", "done": true}
                  ],
                  "lastSets": [
                    {"kg": "52.5", "reps": "10"}
                  ],
                  "lastDate": "03/12/26",
                  "note": "Prise neutre",
                  "history": [
                    {"date": "03/12/26", "sets": [{"kg": "52.5", "reps": "10"}]},
                    {"date": "28/11/26", "sets": [{"kg": "50", "reps": "10"}]}
                  ]
                }
              },
              "sessionLogs": [
                {
                  "id": "1_3500000",
                  "workoutIdx": 1,
                  "completedAtMs": 3500000,
                  "dateLabel": "03/12/26",
                  "durationMin": 40,
                  "completedSets": 15,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 5100.0,
                  "prCount": 1
                }
              ]
            }
        """.trimIndent()
}
