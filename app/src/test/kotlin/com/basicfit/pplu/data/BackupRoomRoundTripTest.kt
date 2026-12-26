package com.basicfit.pplu.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.local.entities.BackupMetadataEntity
import com.basicfit.pplu.data.local.entities.ExercisePerformanceEntity
import com.basicfit.pplu.data.local.entities.SelectedVariantEntity
import com.basicfit.pplu.data.mapper.BackupRoomMapper
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.TrainingProgram
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRoomRoundTripTest {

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
    fun v8BackupRoundTripsThroughRoomAsV9WithoutAnyLoss() = runTest {
        val prepared = BackupMigrator.parseAndPrepareImport(sampleV8).getOrThrow()
        repository.importPreparedBackup(prepared, ImportMode.REPLACE)

        val exportedJson = repository.exportJsonSnapshot(prettyPrint = true)
        val reParsed = BackupMigrator.parseAndPrepareImport(exportedJson).getOrThrow()

        assertEquals(9, reParsed.snapshot.version)
        assertEquals(prepared.snapshot, reParsed.snapshot)
        assertEquals(1, reParsed.snapshot.sessionLogs.size)
        assertEquals(48, reParsed.snapshot.sessionLogs[0].durationMin)
        assertEquals(
            listOf("03/12/26", "26/11/26"),
            reParsed.snapshot.recordFor(0, 0, 2).history.map { it.date }
        )
    }

    private val sampleV8 = """
            {
              "version": 8,
              "updatedAt": 1765280000123,
              "selectedVariants": {
                "0_0": 2,
                "1_0": 1,
                "3_5": 0
              },
              "sessionStartTimes": {
                "1": 1765279500000
              },
              "exerciseOrder": {
                "0": [0, 1, 2, 3, 4, 5],
                "1": [0, 2, 1, 3, 4, 5],
                "2": [0, 1, 2, 3, 4, 5, 6],
                "3": [0, 1, 2, 3, 4, 5, 6]
              },
              "records": {
                "0_0_2": {
                  "currentSets": [
                    {"kg": "75", "reps": "8", "done": true},
                    {"kg": "75", "reps": "7", "done": true},
                    {"kg": "", "reps": "", "done": false}
                  ],
                  "lastSets": [
                    {"kg": "72.5", "reps": "8"},
                    {"kg": "72.5", "reps": "8"},
                    {"kg": "72.5", "reps": "8"}
                  ],
                  "lastDate": "03/12/26",
                  "note": "Butées cran 5",
                  "pulleyRatio": null,
                  "lastPulleyRatio": null,
                  "currentFeeling": "TARGET",
                  "lastFeeling": "EASY",
                  "history": [
                    {
                      "date": "03/12/26",
                      "sets": [
                        {"kg": "72.5", "reps": "8"},
                        {"kg": "72.5", "reps": "8"},
                        {"kg": "72.5", "reps": "8"}
                      ],
                      "pulleyRatio": null,
                      "feeling": "EASY",
                      "isDeload": false
                    },
                    {
                      "date": "26/11/26",
                      "sets": [
                        {"kg": "70", "reps": "8"},
                        {"kg": "70", "reps": "8"},
                        {"kg": "70", "reps": "7"}
                      ],
                      "pulleyRatio": null,
                      "feeling": null,
                      "isDeload": true
                    }
                  ]
                },
                "1_0_1": {
                  "currentSets": [
                    {"kg": "", "reps": "", "done": false},
                    {"kg": "", "reps": "", "done": false},
                    {"kg": "", "reps": "", "done": false}
                  ],
                  "lastSets": [
                    {"kg": "50", "reps": "10"},
                    {"kg": "50", "reps": "9"},
                    {"kg": "50", "reps": "9"}
                  ],
                  "lastDate": "04/12/26",
                  "note": "Poulie droite Matrix",
                  "pulleyRatio": 2,
                  "lastPulleyRatio": 1,
                  "history": [
                    {
                      "date": "04/12/26",
                      "sets": [
                        {"kg": "50", "reps": "10"},
                        {"kg": "50", "reps": "9"},
                        {"kg": "50", "reps": "9"}
                      ],
                      "pulleyRatio": 1
                    }
                  ]
                }
              },
              "sessionLogs": [
                {
                  "id": "0_1765270000000",
                  "workoutIdx": 0,
                  "completedAtMs": 1765270000000,
                  "dateLabel": "03/12/26",
                  "durationMin": 48,
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 5400.0,
                  "prCount": 1,
                  "setsByVolumeGroup": {"0": 6, "2": 6, "4": 6}
                }
              ]
            }
        """.trimIndent()

    @Test
    fun v5BackupImportsIntoRoomAndExportsAsV9() = runTest {
        val rawV5 = """
            {
              "version": 5,
              "updatedAt": 1700000000999,
              "selectedVariants": {
                "0_1": 1,
                "1_0": 2
              },
              "records": {
                "0_1_1": {
                  "lastSets": [{"kg": "24", "reps": "10"}],
                  "lastDate": "10/11/25",
                  "note": "Banc 30°",
                  "history": [{"date": "10/11/25", "sets": [{"kg": "24", "reps": "10"}]}]
                }
              }
            }
        """.trimIndent()

        val prepared = BackupMigrator.parseAndPrepareImport(rawV5).getOrThrow()
        assertTrue(prepared.preview.migratedFromV5)
        repository.importPreparedBackup(prepared, ImportMode.REPLACE)

        val exportedJson = repository.exportJsonSnapshot(prettyPrint = false)
        val reParsed = BackupMigrator.parseAndPrepareImport(exportedJson).getOrThrow()

        assertEquals(9, reParsed.snapshot.version)
        assertEquals(0, reParsed.snapshot.selectedVariants["0_2"])
        assertEquals(2, reParsed.snapshot.selectedVariants["1_0"])
        assertEquals("Banc 30°", reParsed.snapshot.recordFor(0, 2, 0).note)
        assertEquals(1, reParsed.snapshot.recordFor(0, 2, 0).history.size)
    }

    @Test
    fun v7BackupImportsIntoRoomAndMigratesUpperTricepsToV9() = runTest {
        val rawV7 = """
            {
              "version": 7,
              "updatedAt": 1765300000000,
              "selectedVariants": {
                "3_6": 0
              },
              "records": {
                "3_6_0": {"note": "Overhead unilatéral"},
                "3_6_2": {"note": "Pushdown corde"}
              }
            }
        """.trimIndent()

        val prepared = BackupMigrator.parseAndPrepareImport(rawV7).getOrThrow()
        assertTrue(prepared.preview.migratedFromV5)
        repository.importPreparedBackup(prepared, ImportMode.REPLACE)

        val snapshot = repository.getSnapshot()
        assertEquals(9, snapshot.version)
        assertEquals(1, snapshot.selectedVariants["3_6"])
        assertEquals("Overhead unilatéral", snapshot.recordFor(3, 6, 1).note)
        assertEquals("Pushdown corde", snapshot.recordFor(3, 6, 0).note)
        assertEquals("Pushdown corde", snapshot.recordFor(0, 5, 0).note)
    }

    @Test
    fun outdatedRoomMetadataVersionTriggersNormalizationBeforeTargetedWrite() = runTest {
        val dao = db.ppluDao()
        dao.upsertMetadata(BackupMetadataEntity(id = 1, schemaVersion = 8, updatedAt = 1000L))
        dao.upsertSelectedVariant(SelectedVariantEntity(workoutIdx = 0, exerciseOrigIdx = 2, variantIdx = 1))
        dao.upsertExercisePerformance(
            ExercisePerformanceEntity(
                exerciseId = "incline_press_db",
                lastSetsJson = BackupRoomMapper.encodeArchivedSets(emptyList()),
                lastDate = null,
                note = "Partagé PUSH/UPPER",
                pulleyRatio = null,
                lastPulleyRatio = null
            )
        )

        repository.updateSetMetric(0, 0, 0, 0, kg = "50")

        assertEquals(9, dao.getMetadata()?.schemaVersion)
        val snap = repository.getSnapshot()
        assertEquals("Partagé PUSH/UPPER", snap.recordFor(0, 2, 1).note)
        assertEquals("Partagé PUSH/UPPER", snap.recordFor(3, 0, 0).note)
        assertEquals("50", snap.recordFor(0, 0, 0).currentSets[0].kg)
    }

    @Test
    fun safeMergeKeepsLocalDataAndDeduplicatesHistory() = runTest {
        val localJson = """
            {
              "version": 8,
              "updatedAt": 100,
              "records": {
                "2_0_0": {
                  "note": "Hack Squat cran 2",
                  "history": [{"date": "01/12/26", "sets": [{"kg": "120", "reps": "8"}]}]
                },
                "0_0_0": {
                  "history": [{"date": "01/12/26", "sets": [{"kg": "60", "reps": "8"}]}]
                }
              }
            }
        """.trimIndent()

        val incomingJson = """
            {
              "version": 8,
              "updatedAt": 200,
              "records": {
                "0_0_0": {
                  "history": [
                    {"date": "08/12/26", "sets": [{"kg": "62.5", "reps": "8"}]},
                    {"date": "01/12/26", "sets": [{"kg": "60", "reps": "8"}]}
                  ]
                }
              }
            }
        """.trimIndent()

        repository.importPreparedBackup(
            BackupMigrator.parseAndPrepareImport(localJson).getOrThrow(),
            ImportMode.REPLACE
        )
        repository.importPreparedBackup(
            BackupMigrator.parseAndPrepareImport(incomingJson).getOrThrow(),
            ImportMode.SAFE_MERGE
        )

        val snapshot = repository.getSnapshot()
        assertEquals("Hack Squat cran 2", snapshot.recordFor(2, 0, 0).note)
        assertEquals(2, snapshot.recordFor(0, 0, 0).history.size)
        assertEquals(200L, snapshot.updatedAt)
    }

    @Test
    fun ululDataRoundTripsThroughRoomAndSharesCanonicalPerformanceWithPplU() = runTest {
        // Edit durable note & archive in PUSH (0_0_0), verify instant sharing in UPPER A (4_0_0)
        repository.updateNote(0, 0, 0, "Poignées hautes")
        repository.updateSetMetric(0, 0, 0, 0, kg = "80", reps = "8")
        repository.updateSetMetric(4, 0, 0, 0, kg = "82.5", reps = "6")
        repository.archiveWorkoutSession(0)

        val afterPush = repository.getSnapshot()
        assertEquals("Poignées hautes", afterPush.recordFor(4, 0, 0).note)
        assertEquals("80", afterPush.recordFor(4, 0, 0).lastSets[0].kg)
        assertEquals("82.5", afterPush.recordFor(4, 0, 0).currentSets[0].kg)

        val exportedUlUl = repository.exportJsonSnapshot(
            prettyPrint = true,
            activeProgram = TrainingProgram.UL_UL
        )
        val reParsed = BackupMigrator.parseAndPrepareImport(exportedUlUl).getOrThrow()
        assertEquals(TrainingProgram.UL_UL, reParsed.preview.activeProgram)
        assertEquals("Poignées hautes", reParsed.snapshot.recordFor(4, 0, 0).note)
        assertEquals("82.5", reParsed.snapshot.recordFor(4, 0, 0).currentSets[0].kg)
    }
}
