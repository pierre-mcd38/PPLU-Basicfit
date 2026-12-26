package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ImportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMigratorTest {

    @Test
    fun roundTripV8JsonMigratesToV9AndPreservesAllFieldsWithoutLoss() {
        val prepared = BackupMigrator.parseAndPrepareImport(sampleV8).getOrThrow()
        assertTrue(prepared.preview.migratedFromV5)
        assertEquals(8, prepared.preview.sourceVersion)
        assertEquals(9, prepared.snapshot.version)
        assertEquals(3, prepared.preview.totalHistoryEntries)
        assertTrue(prepared.snapshot.records.isEmpty())

        val reExported = BackupMigrator.encodeToJson(prepared.snapshot, prettyPrint = true)
        assertFalse(reExported.contains("\"records\""))
        val reParsed = BackupMigrator.parseAndPrepareImport(reExported).getOrThrow()
        assertFalse(reParsed.preview.migratedFromV5)
        assertEquals(9, reParsed.preview.sourceVersion)

        assertEquals(prepared.snapshot, reParsed.snapshot)
        assertEquals("Banc 2 crans", reParsed.snapshot.recordFor(0, 0, 1).note)
        assertEquals("32.5", reParsed.snapshot.recordFor(0, 0, 1).currentSets[0].kg)
        assertEquals("Siège cran 4", reParsed.snapshot.recordFor(1, 0, 0).note)
    }

    private val sampleV8 = """
            {
              "version": 8,
              "updatedAt": 1765280000123,
              "selectedVariants": {
                "0_0": 1,
                "1_0": 2,
                "3_2": 0
              },
              "sessionStartTimes": {
                "0": 1765279000000
              },
              "exerciseOrder": {
                "0": [0, 2, 1, 3, 4, 5],
                "1": [0, 1, 2, 3, 4, 5],
                "2": [0, 1, 2, 3, 4, 5, 6],
                "3": [0, 1, 2, 3, 4, 5, 6]
              },
              "records": {
                "0_0_1": {
                  "currentSets": [
                    {"kg": "32.5", "reps": "8", "done": true},
                    {"kg": "32.5", "reps": "7", "done": true},
                    {"kg": "", "reps": "", "done": false}
                  ],
                  "lastSets": [
                    {"kg": "30", "reps": "8"},
                    {"kg": "30", "reps": "8"},
                    {"kg": "30", "reps": "8"}
                  ],
                  "lastDate": "05/12/26",
                  "note": "Banc 2 crans",
                  "pulleyRatio": null,
                  "lastPulleyRatio": null,
                  "history": [
                    {
                      "date": "05/12/26",
                      "sets": [
                        {"kg": "30", "reps": "8"},
                        {"kg": "30", "reps": "8"},
                        {"kg": "30", "reps": "8"}
                      ],
                      "pulleyRatio": null
                    },
                    {
                      "date": "28/11/26",
                      "sets": [
                        {"kg": "27.5", "reps": "8"},
                        {"kg": "27.5", "reps": "8"},
                        {"kg": "27.5", "reps": "8"}
                      ],
                      "pulleyRatio": null
                    }
                  ]
                },
                "1_0_0": {
                  "currentSets": [
                    {"kg": "", "reps": "", "done": false},
                    {"kg": "", "reps": "", "done": false},
                    {"kg": "", "reps": "", "done": false}
                  ],
                  "lastSets": [
                    {"kg": "55", "reps": "10"},
                    {"kg": "55", "reps": "9"},
                    {"kg": "55", "reps": "8"}
                  ],
                  "lastDate": "06/12/26",
                  "note": "Siège cran 4",
                  "pulleyRatio": 2,
                  "lastPulleyRatio": 1,
                  "history": [
                    {
                      "date": "06/12/26",
                      "sets": [
                        {"kg": "55", "reps": "10"},
                        {"kg": "55", "reps": "9"},
                        {"kg": "55", "reps": "8"}
                      ],
                      "pulleyRatio": 1
                    }
                  ]
                }
              }
            }
        """.trimIndent()

    @Test
    fun migratesLegacyV5BackupThroughV6ToV7Correctly() {
        val sampleV5 = """
            {
              "version": 5,
              "updatedAt": 1700000000000,
              "selectedVariants": {
                "0_1": 1,
                "0_2": 0,
                "1_0": 1,
                "3_0": 0,
                "3_4": 2
              },
              "records": {
                "0_1_1": {
                  "currentSets": [{"kg": "20", "reps": "10", "done": true}],
                  "lastSets": [],
                  "note": "Écarté poulie"
                },
                "0_2_0": {
                  "currentSets": [{"kg": "45", "reps": "9", "done": false}],
                  "lastSets": [],
                  "note": "Shoulder press"
                },
                "1_0_1": {
                  "currentSets": [{"kg": "35", "reps": "10", "done": false}],
                  "lastSets": [],
                  "note": "Tirage unilatéral"
                },
                "3_0_0": {
                  "currentSets": [{"kg": "50", "reps": "8", "done": false}],
                  "lastSets": [],
                  "note": "Guidé incliné"
                },
                "3_4_2": {
                  "currentSets": [{"kg": "12", "reps": "12", "done": false}],
                  "lastSets": [],
                  "note": "EL poulie"
                }
              }
            }
        """.trimIndent()

        val prepared = BackupMigrator.parseAndPrepareImport(sampleV5).getOrThrow()
        assertTrue(prepared.preview.migratedFromV5)
        assertEquals(5, prepared.preview.sourceVersion)
        val snap = prepared.snapshot
        assertEquals(9, snap.version)

        // Remapping selectedVariants (v5 -> v6 -> v7)
        assertEquals(0, snap.selectedVariants["0_1"])
        assertEquals(0, snap.selectedVariants["0_2"])
        assertEquals(1, snap.selectedVariants["1_0"])
        assertEquals(2, snap.selectedVariants["3_0"])
        assertEquals(1, snap.selectedVariants["3_4"])

        // Remapping records (v5 -> v6 -> v7 -> v8 -> v9 canonical)
        assertEquals("Écarté poulie", snap.recordFor(0, 2, 0).note)
        assertEquals("Shoulder press", snap.recordFor(0, 1, 0).note)
        assertEquals("Tirage unilatéral", snap.recordFor(1, 0, 1).note)
        assertEquals("Guidé incliné", snap.recordFor(3, 0, 2).note)
        assertEquals("EL poulie", snap.recordFor(3, 4, 1).note)
    }

    @Test
    fun migratesV6BackupToV7Correctly() {
        val sampleV6 = """
            {
              "version": 6,
              "updatedAt": 1765280000000,
              "selectedVariants": {
                "0_4": 0,
                "0_5": 1,
                "1_0": 1,
                "1_3": 2,
                "2_1": 0,
                "2_4": 1,
                "3_5": 0
              },
              "exerciseOrder": {
                "2": [0, 1, 2, 3, 4]
              },
              "records": {
                "0_4_0": {"note": "Pushdown barre V"},
                "0_5_1": {"note": "Overhead corde"},
                "1_0_1": {"note": "Tirage unilatéral"},
                "1_3_2": {"note": "Oiseau croisé"},
                "2_1_0": {"note": "Leg Curl assis"},
                "2_2_0": {"note": "Leg Extension"},
                "2_3_0": {"note": "Mollets presse"},
                "2_4_1": {"note": "Crunch machine"},
                "3_5_0": {"note": "Curl face poulie"}
              }
            }
        """.trimIndent()

        val prepared = BackupMigrator.parseAndPrepareImport(sampleV6).getOrThrow()
        assertTrue(prepared.preview.migratedFromV5)
        assertEquals(6, prepared.preview.sourceVersion)
        val snap = prepared.snapshot
        assertEquals(9, snap.version)

        assertEquals(listOf(0, 1, 3, 2, 4, 5, 6), snap.exerciseOrder["2"])

        assertEquals(0, snap.selectedVariants["0_5"])
        assertEquals(0, snap.selectedVariants["0_4"])
        assertEquals(2, snap.selectedVariants["1_0"])
        assertEquals(1, snap.selectedVariants["1_3"])
        assertEquals(0, snap.selectedVariants["2_2"])
        assertEquals(2, snap.selectedVariants["2_6"])
        assertEquals(null, snap.selectedVariants["2_1"])
        assertEquals(null, snap.selectedVariants["2_4"])
        assertEquals(2, snap.selectedVariants["3_5"])

        assertEquals("Pushdown barre V", snap.recordFor(0, 5, 0).note)
        assertEquals("Overhead corde", snap.recordFor(0, 4, 0).note)
        assertEquals("Tirage unilatéral", snap.recordFor(1, 0, 2).note)
        assertEquals("Oiseau croisé", snap.recordFor(1, 3, 1).note)
        assertEquals("Leg Curl assis", snap.recordFor(2, 2, 0).note)
        assertEquals("Leg Extension", snap.recordFor(2, 3, 0).note)
        assertEquals("Mollets presse", snap.recordFor(2, 5, 0).note)
        assertEquals("Crunch machine", snap.recordFor(2, 6, 2).note)
        assertEquals("Curl face poulie", snap.recordFor(3, 5, 2).note)
        assertEquals("", snap.recordFor(3, 5, 0).note)
    }

    @Test
    fun migratesV7BackupToV8CorrectlyWithoutReRunningV6ToV7() {
        val sampleV7 = """
            {
              "version": 7,
              "updatedAt": 1765300000000,
              "selectedVariants": {
                "0_4": 0,
                "3_6": 0
              },
              "records": {
                "0_4_0": {"note": "Overhead Push inchangé"},
                "3_6_0": {"note": "Overhead unilatéral"},
                "3_6_1": {"note": "Overhead corde"},
                "3_6_2": {"note": "Pushdown barre V"}
              }
            }
        """.trimIndent()

        val prepared = BackupMigrator.parseAndPrepareImport(sampleV7).getOrThrow()
        assertTrue(prepared.preview.migratedFromV5)
        assertEquals(7, prepared.preview.sourceVersion)
        val snap = prepared.snapshot
        assertEquals(9, snap.version)

        // v6->v7 keys must not be remapped again
        assertEquals(0, snap.selectedVariants["0_4"])
        assertTrue(snap.recordFor(0, 4, 0).note.contains("Overhead Push inchangé"))

        // v7->v8 remapping on UPPER Ex 6 (3_6) merged with shared canonical PUSH entries
        assertEquals(1, snap.selectedVariants["3_6"])
        assertEquals("Overhead unilatéral", snap.recordFor(3, 6, 1).note)
        assertTrue(snap.recordFor(3, 6, 2).note.contains("Overhead corde"))
        assertEquals("Pushdown barre V", snap.recordFor(3, 6, 0).note)

        // Also test selectedVariants["3_6"] = 1 -> 2 and 2 -> 0
        val sv1 = BackupMigrator.parseAndPrepareImport(
            """{"version": 7, "selectedVariants": {"3_6": 1}, "records": {}}"""
        ).getOrThrow().snapshot
        assertEquals(2, sv1.selectedVariants["3_6"])

        val sv2 = BackupMigrator.parseAndPrepareImport(
            """{"version": 7, "selectedVariants": {"3_6": 2}, "records": {}}"""
        ).getOrThrow().snapshot
        assertEquals(0, sv2.selectedVariants["3_6"])
    }

    @Test
    fun extractsJsonFromLegacySelfContainedHtml() {
        val html = """
            <!DOCTYPE html>
            <html><body><script>
            window.__INITIAL_DB__ = {"version": 8, "updatedAt": 42, "selectedVariants": {"0_0": 2}, "records": {}};
            </script></body></html>
        """.trimIndent()

        val prepared = BackupMigrator.parseAndPrepareImport(html).getOrThrow()
        assertEquals(42L, prepared.snapshot.updatedAt)
        assertEquals(2, prepared.snapshot.selectedVariants["0_0"])
    }

    @Test
    fun repairsInvalidExerciseOrderPermutationsAndMergesSafely() {
        val brokenJson = """
            {
              "version": 8,
              "updatedAt": 100,
              "exerciseOrder": {
                "0": [0, 0, 1, 2, 3, 4]
              },
              "records": {
                "0_0_0": {
                  "lastSets": [{"kg": "70", "reps": "8"}],
                  "history": [{"date": "01/12/26", "sets": [{"kg": "70", "reps": "8"}]}]
                }
              }
            }
        """.trimIndent()

        val incoming = BackupMigrator.parseAndPrepareImport(brokenJson).getOrThrow().snapshot
        assertEquals(listOf(0, 1, 2, 3, 4, 5), incoming.exerciseOrder["0"])

        val local = BackupMigrator.parseAndPrepareImport(
            """
            {
              "version": 8,
              "updatedAt": 90,
              "records": {
                "0_0_0": {
                  "history": [
                    {"date": "01/12/26", "sets": [{"kg": "70", "reps": "8"}]},
                    {"date": "24/11/26", "sets": [{"kg": "67.5", "reps": "8"}]}
                  ]
                },
                "2_0_0": {
                  "note": "Hack Squat cran 3"
                }
              }
            }
            """.trimIndent()
        ).getOrThrow().snapshot

        val merged = BackupMigrator.mergeSnapshots(local, incoming)
        assertEquals("Hack Squat cran 3", merged.recordFor(2, 0, 0).note)
        assertEquals(2, merged.recordFor(0, 0, 0).history.size)
        assertEquals(100L, merged.updatedAt)
    }

    @Test
    fun repairsOrdersViolatingLocksOrOrderGroups() {
        val illegalOrderJson = """
            {
              "version": 8,
              "updatedAt": 500,
              "exerciseOrder": {
                "0": [0, 1, 3, 2, 4, 5],
                "1": [1, 0, 2, 3, 4, 5],
                "2": [0, 1, 4, 2, 3, 6, 5],
                "3": [1, 0, 3, 2, 6, 4, 5]
              },
              "records": {}
            }
        """.trimIndent()

        val snap = BackupMigrator.parseAndPrepareImport(illegalOrderJson).getOrThrow().snapshot
        // PUSH crossed push_secondary/push_isolations -> reset
        assertEquals(listOf(0, 1, 2, 3, 4, 5), snap.exerciseOrder["0"])
        // PULL moved locked #0 -> reset
        assertEquals(listOf(0, 1, 2, 3, 4, 5), snap.exerciseOrder["1"])
        // LEGS valid within legs_isolations & legs_finishers -> preserved
        assertEquals(listOf(0, 1, 4, 2, 3, 6, 5), snap.exerciseOrder["2"])
        // UPPER valid within each of the 3 blocks -> preserved
        assertEquals(listOf(1, 0, 3, 2, 6, 4, 5), snap.exerciseOrder["3"])
    }

    @Test
    fun normalizesAndDeduplicatesSessionLogsOnImportAndSafeMerge() {
        val localJson = """
            {
              "version": 8,
              "updatedAt": 100,
              "records": {},
              "sessionLogs": [
                {
                  "id": "0_1765200000000",
                  "workoutIdx": 0,
                  "completedAtMs": 1765200000000,
                  "dateLabel": "08/12/26",
                  "durationMin": 45,
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 5200.0,
                  "prCount": 1,
                  "setsByVolumeGroup": {"0": 6, "2": 6, "4": 6}
                }
              ]
            }
        """.trimIndent()

        val incomingJson = """
            {
              "version": 8,
              "updatedAt": 200,
              "records": {},
              "sessionLogs": [
                {
                  "id": "0_1765200000000",
                  "workoutIdx": 0,
                  "completedAtMs": 1765200000000,
                  "dateLabel": "08/12/26",
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6
                },
                {
                  "id": "1_1765286400000",
                  "workoutIdx": 1,
                  "completedAtMs": 1765286400000,
                  "dateLabel": "09/12/26",
                  "durationMin": 52,
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 6100.0,
                  "prCount": 2,
                  "setsByVolumeGroup": {"1": 9, "2": 3, "3": 6}
                }
              ]
            }
        """.trimIndent()

        val local = BackupMigrator.parseAndPrepareImport(localJson).getOrThrow()
        val incoming = BackupMigrator.parseAndPrepareImport(incomingJson).getOrThrow()
        assertEquals(1, local.preview.sessionLogsCount)
        assertEquals(2, incoming.preview.sessionLogsCount)

        val merged = BackupMigrator.mergeSnapshots(local.snapshot, incoming.snapshot)
        assertEquals(2, merged.sessionLogs.size)
        assertEquals(1, merged.sessionLogs[0].workoutIdx)
        assertEquals(0, merged.sessionLogs[1].workoutIdx)
    }

    @Test
    fun roundTripsSessionLogPrHighlightsAndKeepsLegacyCompat() {
        val withHighlightsJson = """
            {
              "version": 8,
              "updatedAt": 300,
              "records": {},
              "sessionLogs": [
                {
                  "id": "0_1765400000000",
                  "workoutIdx": 0,
                  "completedAtMs": 1765400000000,
                  "dateLabel": "11/12/26",
                  "durationMin": 48,
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 5400.0,
                  "prCount": 1,
                  "setsByVolumeGroup": {"0": 6},
                  "prHighlights": [
                    {"exerciseName": "Chest Press", "bestSetLabel": "90 kg × 8"}
                  ]
                },
                {
                  "id": "1_1765300000000",
                  "workoutIdx": 1,
                  "completedAtMs": 1765300000000,
                  "dateLabel": "10/12/26",
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6
                }
              ]
            }
        """.trimIndent()

        val parsed = BackupMigrator.parseAndPrepareImport(withHighlightsJson).getOrThrow()
        assertEquals(1, parsed.snapshot.sessionLogs[0].prHighlights.size)
        assertEquals("Chest Press", parsed.snapshot.sessionLogs[0].prHighlights[0].exerciseName)
        assertTrue(parsed.snapshot.sessionLogs[1].prHighlights.isEmpty())

        val reEncoded = BackupMigrator.encodeToJson(parsed.snapshot)
        val reparsed = BackupMigrator.parseAndPrepareImport(reEncoded).getOrThrow()
        assertEquals(parsed.snapshot, reparsed.snapshot)
    }

    @Test
    fun migratingV8BackupMergesSharedExercisesChronologicallyAndKeepsDraftsSeparate() {
        val v8WithShared = """
            {
              "version": 8,
              "updatedAt": 9000,
              "records": {
                "0_2_1": {
                  "currentSets": [{"kg": "32", "reps": "8", "done": true}],
                  "currentFeeling": "EASY",
                  "lastSets": [{"kg": "30", "reps": "10"}],
                  "lastDate": "08/12/26",
                  "note": "Banc incliné cran 2",
                  "lastFeeling": "TARGET",
                  "history": [
                    {"date": "08/12/26", "sets": [{"kg": "30", "reps": "10"}]},
                    {"date": "01/12/26", "sets": [{"kg": "28", "reps": "10"}]}
                  ]
                },
                "3_0_0": {
                  "currentSets": [{"kg": "34", "reps": "7", "done": false}],
                  "currentFeeling": "FAILURE",
                  "lastSets": [{"kg": "32", "reps": "9"}],
                  "lastDate": "12/12/26",
                  "note": "Prise semi-pronation",
                  "lastFeeling": "EASY",
                  "history": [
                    {"date": "12/12/26", "sets": [{"kg": "32", "reps": "9"}]},
                    {"date": "01/12/26", "sets": [{"kg": "28", "reps": "10"}]}
                  ]
                },
                "0_3_0": {
                  "lastSets": [{"kg": "10", "reps": "12"}],
                  "lastDate": "05/12/26",
                  "pulleyRatio": 1,
                  "lastPulleyRatio": 1,
                  "history": [{"date": "05/12/26", "sets": [{"kg": "10", "reps": "12"}], "pulleyRatio": 1}]
                },
                "3_4_1": {
                  "lastSets": [{"kg": "20", "reps": "12"}],
                  "lastDate": "14/12/26",
                  "pulleyRatio": 2,
                  "lastPulleyRatio": 2,
                  "history": [{"date": "14/12/26", "sets": [{"kg": "20", "reps": "12"}], "pulleyRatio": 2}]
                }
              }
            }
        """.trimIndent()

        val snap = BackupMigrator.parseAndPrepareImport(v8WithShared).getOrThrow().snapshot
        assertEquals(9, snap.version)
        assertEquals(2, snap.exercisePerformances.size)
        assertEquals(2, snap.sessionDrafts.size)

        // incline_press_db merged chronologically without duplicate 01/12/26
        val inclinePush = snap.recordFor(0, 2, 1)
        val inclineUpper = snap.recordFor(3, 0, 0)
        assertEquals("12/12/26", inclinePush.lastDate)
        assertEquals("32", inclinePush.lastSets[0].kg)
        assertEquals("12/12/26", inclineUpper.lastDate)
        assertEquals(listOf("12/12/26", "08/12/26", "01/12/26"), inclinePush.history.map { it.date })
        assertEquals(inclinePush.history, inclineUpper.history)
        assertTrue(inclinePush.note.contains("Prise semi-pronation"))
        assertTrue(inclinePush.note.contains("Banc incliné cran 2"))

        // Active drafts strictly isolated per slot
        assertEquals("32", inclinePush.currentSets[0].kg)
        assertTrue(inclinePush.currentSets[0].done)
        assertEquals(com.basicfit.pplu.domain.model.EffortFeeling.EASY, inclinePush.currentFeeling)
        assertEquals("34", inclineUpper.currentSets[0].kg)
        assertFalse(inclineUpper.currentSets[0].done)
        assertEquals(com.basicfit.pplu.domain.model.EffortFeeling.FAILURE, inclineUpper.currentFeeling)

        // Pulley ratio keeps most recent (14/12/26 -> 2:1)
        assertEquals(2, snap.recordFor(0, 3, 0).pulleyRatio)
        assertEquals(2, snap.recordFor(3, 4, 1).lastPulleyRatio)
        assertEquals(listOf("14/12/26", "05/12/26"), snap.recordFor(0, 3, 0).history.map { it.date })
    }

    @Test
    fun safeMergeV9MergesSharedExercisePerformancesAndKeepsDraftsIsolated() {
        val local = BackupMigrator.parseAndPrepareImport(
            """
            {
              "version": 9,
              "updatedAt": 100,
              "exercisePerformances": {
                "tbar_row_supported": {
                  "lastSets": [{"kg": "50", "reps": "10"}],
                  "lastDate": "04/12/26",
                  "note": "Sangles",
                  "history": [{"date": "04/12/26", "sets": [{"kg": "50", "reps": "10"}]}]
                }
              },
              "sessionDrafts": {
                "1_2_0": {
                  "currentSets": [{"kg": "52.5", "reps": "10", "done": true}]
                }
              }
            }
            """.trimIndent()
        ).getOrThrow().snapshot

        val incoming = BackupMigrator.parseAndPrepareImport(
            """
            {
              "version": 9,
              "updatedAt": 200,
              "exercisePerformances": {
                "tbar_row_supported": {
                  "lastSets": [{"kg": "55", "reps": "9"}],
                  "lastDate": "11/12/26",
                  "note": "Poignée large",
                  "history": [
                    {"date": "11/12/26", "sets": [{"kg": "55", "reps": "9"}]},
                    {"date": "04/12/26", "sets": [{"kg": "50", "reps": "10"}]}
                  ]
                }
              },
              "sessionDrafts": {
                "3_3_1": {
                  "currentSets": [{"kg": "57.5", "reps": "8", "done": false}]
                }
              }
            }
            """.trimIndent()
        ).getOrThrow().snapshot

        val merged = BackupMigrator.mergeSnapshots(local, incoming)
        assertEquals("11/12/26", merged.recordFor(1, 2, 0).lastDate)
        assertEquals(listOf("11/12/26", "04/12/26"), merged.recordFor(3, 3, 1).history.map { it.date })
        assertTrue(merged.recordFor(1, 2, 0).note.contains("Poignée large"))
        assertTrue(merged.recordFor(1, 2, 0).note.contains("Sangles"))
        assertEquals("52.5", merged.recordFor(1, 2, 0).currentSets[0].kg)
        assertEquals("57.5", merged.recordFor(3, 3, 1).currentSets[0].kg)
    }
}
