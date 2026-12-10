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
        repository = WorkoutRepository(db.ppluDao())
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
        val toggleRes = repository.toggleSetDone(0, 0, 0, 0)
        assertNotNull(toggleRes)
        assertTrue(toggleRes!!.nowDone)

        val midSnap = repository.getSnapshot()
        val rec = midSnap.records["0_0_0"]!!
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
        assertEquals(1, afterDelete.records["0_0_0"]?.history?.size)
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
        val afterPlateApply = repository.getSnapshot().records["0_0_0"]!!
        assertEquals("80", afterPlateApply.currentSets[0].kg)
        assertTrue(afterPlateApply.currentSets[0].done)
        assertEquals("82.5", afterPlateApply.currentSets[1].kg)
        assertEquals("82.5", afterPlateApply.currentSets[2].kg)

        // 2. clearCurrentSets -> restoreCurrentSets
        val previousSets = repository.clearCurrentSets(0, 0, 0)
        assertEquals("80", previousSets[0].kg)
        assertTrue(repository.getSnapshot().records["0_0_0"]!!.currentSets.all { it.kg.isEmpty() && !it.done })

        repository.restoreCurrentSets(0, 0, 0, previousSets)
        val restoredSets = repository.getSnapshot().records["0_0_0"]!!.currentSets
        assertEquals(listOf(
            CurrentSetEntry("80", "8", true),
            CurrentSetEntry("82.5", "7", false),
            CurrentSetEntry("82.5", "8", false)
        ), restoredSets)

        // 3. deleteHistoryEntry -> insertHistoryEntry at exact index
        val removedHist = requireNotNull(repository.deleteHistoryEntry(0, 0, 0, 0))
        assertEquals("05/12/26", removedHist.date)
        assertEquals(1, repository.getSnapshot().records["0_0_0"]!!.history.size)

        repository.insertHistoryEntry(0, 0, 0, 0, removedHist)
        val restoredHist = repository.getSnapshot().records["0_0_0"]!!.history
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
    fun coachingOperationsPersistIncrementFeelingAndDeloadArchive() = runTest {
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

        repository.setWeightIncrement(0, 0, 0, 7.0)
        repository.setCurrentFeeling(0, 0, 0, EffortFeeling.TARGET)
        val deload = DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        val (applied, _) = repository.applyProgressionTarget(0, 0, 0, deload)
        assertTrue(applied)

        val midRec = repository.getSnapshot().records["0_0_0"]!!
        assertEquals(7.0, midRec.weightIncrementKg!!, 0.001)
        assertEquals(EffortFeeling.TARGET, midRec.currentFeeling)
        assertEquals("56", midRec.currentSets[0].kg)

        val archiveRes = repository.archiveWorkoutSession(0, deload)
        assertTrue(requireNotNull(archiveRes.createdLog).isDeload)
        val after = repository.getSnapshot().records["0_0_0"]!!
        assertEquals("01/12/26", after.lastDate)
        assertTrue(after.history.first().isDeload)
        assertEquals(EffortFeeling.TARGET, after.history.first().feeling)
    }
}
