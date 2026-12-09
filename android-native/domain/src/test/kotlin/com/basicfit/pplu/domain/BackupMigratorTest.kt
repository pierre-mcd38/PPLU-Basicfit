package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ImportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMigratorTest {

    @Test
    fun roundTripV6JsonPreservesAllFieldsWithoutLoss() {
        val sampleV6 = """
            {
              "version": 6,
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
                "2": [0, 1, 2, 3, 4],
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

        val prepared = BackupMigrator.parseAndPrepareImport(sampleV6).getOrThrow()
        assertFalse(prepared.preview.migratedFromV5)
        assertEquals(6, prepared.preview.sourceVersion)
        assertEquals(3, prepared.preview.totalHistoryEntries)

        val reExported = BackupMigrator.encodeToJson(prepared.snapshot, prettyPrint = true)
        val reParsed = BackupMigrator.parseAndPrepareImport(reExported).getOrThrow()

        assertEquals(prepared.snapshot, reParsed.snapshot)
    }

    @Test
    fun migratesLegacyV5BackupToV6Correctly() {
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
        assertEquals(6, snap.version)

        // Remapping selectedVariants
        assertEquals(0, snap.selectedVariants["0_1"])
        assertEquals(0, snap.selectedVariants["0_2"])
        assertEquals(2, snap.selectedVariants["1_0"])
        assertEquals(2, snap.selectedVariants["3_0"])
        assertEquals(1, snap.selectedVariants["3_4"])

        // Remapping records
        assertEquals("Écarté poulie", snap.records["0_2_0"]?.note)
        assertEquals("Shoulder press", snap.records["0_1_0"]?.note)
        assertEquals("Tirage unilatéral", snap.records["1_0_2"]?.note)
        assertEquals("Guidé incliné", snap.records["3_0_2"]?.note)
        assertEquals("EL poulie", snap.records["3_4_1"]?.note)
    }

    @Test
    fun extractsJsonFromLegacySelfContainedHtml() {
        val html = """
            <!DOCTYPE html>
            <html><body><script>
            window.__INITIAL_DB__ = {"version": 6, "updatedAt": 42, "selectedVariants": {"0_0": 2}, "records": {}};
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
              "version": 6,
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
              "version": 6,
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
        assertEquals("Hack Squat cran 3", merged.records["2_0_0"]?.note)
        assertEquals(2, merged.records["0_0_0"]?.history?.size)
        assertEquals(100L, merged.updatedAt)
    }
}
