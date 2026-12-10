package com.basicfit.pplu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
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
}
