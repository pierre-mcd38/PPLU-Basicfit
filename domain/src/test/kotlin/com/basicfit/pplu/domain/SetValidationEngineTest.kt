package com.basicfit.pplu.domain

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.logic.SetValidationEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.program.PpluProgram
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetValidationEngineTest {

    @Test
    fun toggleSetDoneAutoFillsFromPreviousOrLastAndRequestsTimer() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 x 6-8, rest 180
        val v = ex.variants[0]
        val rec = ExerciseRecord(
            currentSets = listOf(
                CurrentSetEntry("80", "8", true),
                CurrentSetEntry("", "", false),
                CurrentSetEntry("", "", false)
            ),
            lastSets = listOf(
                ArchivedSetEntry("77.5", "8"),
                ArchivedSetEntry("77.5", "7"),
                ArchivedSetEntry("77.5", "6")
            )
        )

        val res = SetValidationEngine.toggleSetDone(ex, v, rec, 1)
        assertTrue(res.nowDone)
        assertTrue(res.shouldStartRestTimer)
        assertEquals(180, res.restSec)
        // S2 takes S1's kg ("80") and reps ("8") to match the grey placeholders
        assertEquals("80", res.updatedRecord.currentSets[1].kg)
        assertEquals("8", res.updatedRecord.currentSets[1].reps)
        assertTrue(res.updatedRecord.currentSets[1].done)

        // When no previous current set is filled, S2 falls back to lastSets[1]
        val recNoPrev = rec.copy(
            currentSets = listOf(
                CurrentSetEntry("", "", false),
                CurrentSetEntry("", "", false),
                CurrentSetEntry("", "", false)
            )
        )
        val fallbackRes = SetValidationEngine.toggleSetDone(ex, v, recNoPrev, 1)
        assertEquals("77.5", fallbackRes.updatedRecord.currentSets[1].kg)
        assertEquals("7", fallbackRes.updatedRecord.currentSets[1].reps)

        // Toggling again unchecks without timer
        val unchecked = SetValidationEngine.toggleSetDone(ex, v, res.updatedRecord, 1)
        assertFalse(unchecked.nowDone)
        assertFalse(unchecked.shouldStartRestTimer)
        assertFalse(unchecked.updatedRecord.currentSets[1].done)
    }

    @Test
    fun resolveSetPlaceholdersPropagatesKgAndRepsFromNearestPreviousSet() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 x 6-8
        val v = ex.variants[0]

        // 1. S1 filled -> S2 and S3 both inherit S1 kg & reps even if lastSets differs
        val recS1 = ExerciseRecord(
            currentSets = listOf(
                CurrentSetEntry("66", "10", false),
                CurrentSetEntry("", "", false),
                CurrentSetEntry("", "", false)
            ),
            lastSets = listOf(
                ArchivedSetEntry("60", "8"),
                ArchivedSetEntry("60", "7"),
                ArchivedSetEntry("60", "6")
            )
        )
        assertEquals("66", SetValidationEngine.resolveSetPlaceholders(v, recS1, 1).kg)
        assertEquals("10", SetValidationEngine.resolveSetPlaceholders(v, recS1, 1).reps)
        assertEquals("66", SetValidationEngine.resolveSetPlaceholders(v, recS1, 2).kg)
        assertEquals("10", SetValidationEngine.resolveSetPlaceholders(v, recS1, 2).reps)

        // Checking S3 directly while S2 is empty fills S3 from S1 ("66", "10")
        val doneS3 = SetValidationEngine.toggleSetDone(ex, v, recS1, 2)
        assertEquals("66", doneS3.updatedRecord.currentSets[2].kg)
        assertEquals("10", doneS3.updatedRecord.currentSets[2].reps)

        // 2. S2 overrides S1 -> S3 inherits nearest previous (S2)
        val recS2 = recS1.copy(
            currentSets = listOf(
                CurrentSetEntry("66", "10", true),
                CurrentSetEntry("68", "9", false),
                CurrentSetEntry("", "", false)
            )
        )
        val s3FromS2 = SetValidationEngine.resolveSetPlaceholders(v, recS2, 2)
        assertEquals("68", s3FromS2.kg)
        assertEquals("9", s3FromS2.reps)

        // 3. Only kg filled in S1 -> S2 inherits kg from S1 and reps from lastSets[1]
        val recKgOnly = ExerciseRecord(
            currentSets = listOf(
                CurrentSetEntry("66", "", false),
                CurrentSetEntry("", "", false),
                CurrentSetEntry("", "", false)
            ),
            lastSets = listOf(
                ArchivedSetEntry("60", "10"),
                ArchivedSetEntry("60", "9"),
                ArchivedSetEntry("60", "8")
            )
        )
        val s2Mixed = SetValidationEngine.resolveSetPlaceholders(v, recKgOnly, 1)
        assertEquals("66", s2Mixed.kg)
        assertEquals("9", s2Mixed.reps)

        // 4. Empty current sets on pulley 1:1 -> 2:1 -> converted lastSets kg & lastSets[sIdx] reps
        val pulleyV = PpluProgram.variantAt(1, 0, 2)
        val recPulley = ExerciseRecord(
            pulleyRatio = 2,
            lastPulleyRatio = 1,
            currentSets = List(3) { CurrentSetEntry() },
            lastSets = listOf(
                ArchivedSetEntry("25", "10"),
                ArchivedSetEntry("27.5", "9"),
                ArchivedSetEntry("25", "8")
            )
        )
        assertEquals("50", SetValidationEngine.resolveSetPlaceholders(pulleyV, recPulley, 0).kg)
        assertEquals("10", SetValidationEngine.resolveSetPlaceholders(pulleyV, recPulley, 0).reps)
        assertEquals("55", SetValidationEngine.resolveSetPlaceholders(pulleyV, recPulley, 1).kg)
        assertEquals("9", SetValidationEngine.resolveSetPlaceholders(pulleyV, recPulley, 1).reps)
        assertEquals("50", SetValidationEngine.resolveSetPlaceholders(pulleyV, recPulley, 2).kg)
        assertEquals("8", SetValidationEngine.resolveSetPlaceholders(pulleyV, recPulley, 2).reps)

        // 5. Bodyweight exercise (kg empty, reps filled on S1) -> S2/S3 inherit ("", "12")
        val pullupV = PpluProgram.variantAt(1, 0, 1)
        val recBw = ExerciseRecord(
            currentSets = listOf(
                CurrentSetEntry("", "12", false),
                CurrentSetEntry("", "", false),
                CurrentSetEntry("", "", false)
            )
        )
        assertEquals("", SetValidationEngine.resolveSetPlaceholders(pullupV, recBw, 1).kg)
        assertEquals("12", SetValidationEngine.resolveSetPlaceholders(pullupV, recBw, 1).reps)
        assertEquals("", SetValidationEngine.resolveSetPlaceholders(pullupV, recBw, 2).kg)
        assertEquals("12", SetValidationEngine.resolveSetPlaceholders(pullupV, recBw, 2).reps)
    }

    @Test
    fun archiveWorkoutSessionMovesCurrentToLastAndHistory() {
        val empty = BackupMigrator.createEmptySnapshot()
        val withData = empty.copy(
            selectedVariants = mapOf("1_0" to 2),
            sessionStartTimes = mapOf("1" to 1000L),
            records = mapOf(
                "1_0_2" to ExerciseRecord(
                    currentSets = listOf(
                        CurrentSetEntry("60", "10", true),
                        CurrentSetEntry("60", "9", true),
                        CurrentSetEntry("60", "8", true)
                    ),
                    pulleyRatio = 2
                )
            )
        )

        val result = SetValidationEngine.archiveWorkoutSession(
            snapshot = withData,
            workoutIdx = 1,
            todayDateLabel = "09/12/26",
            nowMs = 180_000L + 1000L // 3 min elapsed
        )
        assertEquals(1, result.archivedExercisesCount)
        assertNull(result.updatedSnapshot.sessionStartTimes["1"])
        val rec = result.updatedSnapshot.recordFor(1, 0, 2)
        assertEquals("09/12/26", rec.lastDate)
        assertEquals(2, rec.lastPulleyRatio)
        assertEquals(1, rec.history.size)
        assertEquals("60", rec.lastSets[0].kg)
        assertTrue(rec.currentSets.all { it.kg.isEmpty() && it.reps.isEmpty() && !it.done })

        val log = requireNotNull(result.createdLog)
        assertEquals(1, log.workoutIdx)
        assertEquals("09/12/26", log.dateLabel)
        assertEquals(3, log.durationMin)
        assertEquals(3, log.completedSets)
        assertEquals(18, log.totalSets)
        assertEquals(1, log.exercisesCount)
        // Pulley 2:1 -> effective kg = 30 -> 30*(10+9+8) = 810 kg
        assertEquals(810.0, log.totalVolumeKg, 0.01)
        assertEquals(3, log.setsByVolumeGroup[1])
        assertEquals(1, result.updatedSnapshot.sessionLogs.size)
    }

    @Test
    fun applyProgressionTargetHandlesUpWeightUpRepsAndPreservesDoneSets() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 x 6-8
        val v = ex.variants[0]

        // Case 1: UpWeight -> fill non-done sets with nextKg and repMin, preserve S1 done
        val recUpWeight = ExerciseRecord(
            currentSets = listOf(
                CurrentSetEntry("72.5", "6", done = true),
                CurrentSetEntry("", "", done = false),
                CurrentSetEntry("", "", done = false)
            ),
            lastSets = listOf(
                ArchivedSetEntry("70", "8"),
                ArchivedSetEntry("70", "8"),
                ArchivedSetEntry("70", "8")
            )
        )
        val adviceWeight = requireNotNull(ProgressionEngine.getAdvice(ex, v, recUpWeight))
        val (updatedW, convertedW) = SetValidationEngine.applyProgressionTarget(ex, v, recUpWeight, adviceWeight)
        assertFalse(convertedW)
        assertEquals("72.5", updatedW.currentSets[0].kg)
        assertTrue(updatedW.currentSets[0].done)
        assertEquals("72.5", updatedW.currentSets[1].kg)
        assertEquals("6", updatedW.currentSets[1].reps)
        assertFalse(updatedW.currentSets[1].done)
        assertEquals("72.5", updatedW.currentSets[2].kg)
        assertEquals("6", updatedW.currentSets[2].reps)

        // Case 2: UpReps with pulley conversion (1:1 -> 2:1)
        val pulleyEx = PpluProgram.exerciseAt(1, 0)!! // 3 x 8-10
        val pulleyV = pulleyEx.variants[2]
        val recUpReps = ExerciseRecord(
            pulleyRatio = 2,
            lastPulleyRatio = 1,
            lastSets = listOf(
                ArchivedSetEntry("25", "10"),
                ArchivedSetEntry("25", "9"),
                ArchivedSetEntry("25", "8")
            )
        )
        val adviceReps = requireNotNull(ProgressionEngine.getAdvice(pulleyEx, pulleyV, recUpReps))
        val (updatedR, convertedR) = SetValidationEngine.applyProgressionTarget(pulleyEx, pulleyV, recUpReps, adviceReps)
        assertTrue(convertedR)
        assertEquals("50", updatedR.currentSets[0].kg)
        assertEquals("10", updatedR.currentSets[0].reps) // capped at repMax=10
        assertEquals("50", updatedR.currentSets[1].kg)
        assertEquals("10", updatedR.currentSets[1].reps) // 9 + 1
        assertEquals("50", updatedR.currentSets[2].kg)
        assertEquals("9", updatedR.currentSets[2].reps)  // 8 + 1
    }

    @Test
    fun computesPrAndChronologicalHistoryPoints() {
        val v = PpluProgram.variantAt(1, 0, 2) // pulley
        val rec = ExerciseRecord(
            pulleyRatio = 2,
            history = listOf(
                HistoryEntry("08/12/26", listOf(ArchivedSetEntry("50", "8")), pulleyRatio = 2),
                HistoryEntry("01/12/26", listOf(ArchivedSetEntry("22.5", "8")), pulleyRatio = 1)
            ),
            currentSets = listOf(CurrentSetEntry("55", "8", true))
        )
        val (pr, points) = SetValidationEngine.computePrAndHistoryPoints(v, rec)
        assertEquals(2, points.size)
        // Chronological order: 01/12/26 (22.5 * 2 = 45kg) -> 08/12/26 (50kg)
        assertEquals("01/12/26", points[0].dateLabel)
        assertEquals(45.0, points[0].maxKgNormalized, 0.001)
        assertEquals("08/12/26", points[1].dateLabel)
        assertEquals(50.0, points[1].maxKgNormalized, 0.001)
        assertTrue(pr.currentBeatsPr)
    }

    @Test
    fun stepWeightAndRepsHelpersHandlePlaceholdersDecimalsAndZeroClamp() {
        // Weight step ±1.0 / ±2.5 / ±5
        assertEquals("61", SetValidationEngine.stepWeightValue("60", "55", 1.0))
        assertEquals("76.3", SetValidationEngine.stepWeightValue("75.3", "73", 1.0))
        assertEquals("74.3", SetValidationEngine.stepWeightValue("75.3", "73", -1.0))
        assertEquals("62.5", SetValidationEngine.stepWeightValue("60", "55", 2.5))
        assertEquals("57.5", SetValidationEngine.stepWeightValue("60,0", "55", -2.5))
        assertEquals("65", SetValidationEngine.stepWeightValue("", "60", 5.0))
        assertEquals("0", SetValidationEngine.stepWeightValue("1.5", "", -2.5))
        assertEquals("2.5", SetValidationEngine.stepWeightValue("", "kg", 2.5))

        // Reps step ±1
        assertEquals("11", SetValidationEngine.stepRepsValue("10", "8", 1))
        assertEquals("9", SetValidationEngine.stepRepsValue("", "10", -1))
        assertEquals("0", SetValidationEngine.stepRepsValue("0", "10", -1))
        assertEquals("1", SetValidationEngine.stepRepsValue("", "reps", 1))
    }

    @Test
    fun deloadArchivePreservesReferenceLastSetsAndSavesIsDeloadFlag() {
        val ex = PpluProgram.exerciseAt(0, 0)!! // 3 sets
        val refLast = listOf(
            ArchivedSetEntry("80", "8"),
            ArchivedSetEntry("80", "7"),
            ArchivedSetEntry("80", "7")
        )
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            records = mapOf(
                "0_0_0" to ExerciseRecord(
                    currentSets = listOf(
                        CurrentSetEntry("67.5", "8", true),
                        CurrentSetEntry("67.5", "8", true),
                        CurrentSetEntry("80", "8", false) // ignored when SETS_MINUS_1
                    ),
                    lastSets = refLast,
                    lastDate = "01/12/26",
                    currentFeeling = EffortFeeling.EASY,
                    lastFeeling = EffortFeeling.TARGET
                )
            )
        )

        val deload = DeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1)
        assertEquals(2, SetValidationEngine.effectiveNumSets(ex, deload))

        val res = SetValidationEngine.archiveWorkoutSession(
            snapshot = snapshot,
            workoutIdx = 0,
            todayDateLabel = "10/12/26",
            nowMs = 1765300000000L,
            deload = deload
        )
        val rec = res.updatedSnapshot.recordFor(0, 0, 0)
        // Reference lastSets/lastDate/lastFeeling kept intact during Deload
        assertEquals(refLast, rec.lastSets)
        assertEquals("01/12/26", rec.lastDate)
        assertEquals(EffortFeeling.TARGET, rec.lastFeeling)
        assertNull(rec.currentFeeling)

        // History & log record Deload = true and only 2 active sets
        assertTrue(rec.history.first().isDeload)
        assertEquals(EffortFeeling.EASY, rec.history.first().feeling)
        assertEquals(2, rec.history.first().sets.size)
        assertTrue(requireNotNull(res.createdLog).isDeload)
    }

    @Test
    fun normalArchiveStoresFeelingAndAppliesEasyPlus2Reps() {
        val ex = PpluProgram.exerciseAt(0, 0)!!
        val v = ex.variants[0]
        val rec = ExerciseRecord(
            lastFeeling = EffortFeeling.EASY,
            lastSets = listOf(
                ArchivedSetEntry("70", "6"),
                ArchivedSetEntry("70", "6"),
                ArchivedSetEntry("70", "6")
            )
        )
        val advice = requireNotNull(ProgressionEngine.getAdvice(ex, v, rec))
        val (applied, _) = SetValidationEngine.applyProgressionTarget(ex, v, rec, advice)
        assertEquals("8", applied.currentSets[0].reps)
        assertEquals("8", applied.currentSets[1].reps)
        assertEquals("8", applied.currentSets[2].reps)
    }

    @Test
    fun archiveWorkoutSessionPopulatesPrHighlightsWhenPrIsBeaten() {
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            records = mapOf(
                "0_0_0" to ExerciseRecord(
                    currentSets = listOf(
                        CurrentSetEntry("85", "8", true),
                        CurrentSetEntry("90", "8", true),
                        CurrentSetEntry("85", "8", true)
                    ),
                    lastSets = listOf(
                        ArchivedSetEntry("80", "8"),
                        ArchivedSetEntry("80", "8"),
                        ArchivedSetEntry("80", "8")
                    ),
                    history = listOf(
                        HistoryEntry(
                            date = "01/12/26",
                            sets = listOf(
                                ArchivedSetEntry("80", "8"),
                                ArchivedSetEntry("80", "8"),
                                ArchivedSetEntry("80", "8")
                            )
                        )
                    )
                )
            )
        )

        val res = SetValidationEngine.archiveWorkoutSession(
            snapshot = snapshot,
            workoutIdx = 0,
            todayDateLabel = "11/12/26",
            nowMs = 1765450000000L
        )
        val log = requireNotNull(res.createdLog)
        assertEquals(1, log.prCount)
        assertEquals(1, log.prHighlights.size)
        assertEquals("Chest Press convergente / assise", log.prHighlights.first().exerciseName)
        assertEquals("90 kg × 8", log.prHighlights.first().bestSetLabel)
    }

    @Test
    fun computesBodyweightPrHistoryPointsAndSessionHighlight() {
        val pullupVariant = PpluProgram.variantAt(1, 0, 1)!! // Tractions lestées / poids de corps
        val rec = ExerciseRecord(
            history = listOf(
                HistoryEntry(
                    "08/12/26",
                    listOf(ArchivedSetEntry("", "12"), ArchivedSetEntry("0", "11"), ArchivedSetEntry("", "10"))
                ),
                HistoryEntry(
                    "01/12/26",
                    listOf(ArchivedSetEntry("0", "10"), ArchivedSetEntry("0", "10"), ArchivedSetEntry("", "9"))
                )
            ),
            currentSets = listOf(
                CurrentSetEntry("", "13", true),
                CurrentSetEntry("0", "11", true),
                CurrentSetEntry("", "10", true)
            )
        )
        val (pr, points) = SetValidationEngine.computePrAndHistoryPoints(pullupVariant, rec)
        assertTrue(pr.isBodyweightMode)
        assertEquals(12, pr.bestReps)
        assertEquals(0.0, pr.bestWeightKg, 0.001)
        assertTrue(pr.currentBeatsPr)
        assertEquals(2, points.size)
        assertEquals(listOf(10, 12), points.map { it.maxReps })

        val notBeating = rec.copy(
            currentSets = listOf(CurrentSetEntry("", "12", true), CurrentSetEntry("", "11", true))
        )
        assertFalse(SetValidationEngine.computePrAndHistoryPoints(pullupVariant, notBeating).first.currentBeatsPr)

        // Archive session with bodyweight PR creates "PDC × 14 reps" highlight
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            selectedVariants = mapOf("1_0" to 1),
            records = mapOf(
                "1_0_1" to rec.copy(
                    currentSets = listOf(
                        CurrentSetEntry("", "14", true),
                        CurrentSetEntry("0", "12", true),
                        CurrentSetEntry("", "11", true)
                    )
                )
            )
        )
        val archived = SetValidationEngine.archiveWorkoutSession(
            snapshot = snapshot,
            workoutIdx = 1,
            todayDateLabel = "11/12/26",
            nowMs = 1765460000000L
        )
        val log = requireNotNull(archived.createdLog)
        assertEquals(1, log.prCount)
        assertEquals("PDC × 14 reps", log.prHighlights.first().bestSetLabel)
    }

    @Test
    fun applyProgressionTargetAdvancesRepsOnBodyweightAllHitMax() {
        val pullupEx = PpluProgram.exerciseAt(1, 0)!! // 3 x 8-10
        val pullupV = pullupEx.variants[1]
        val rec = ExerciseRecord(
            lastSets = listOf(
                ArchivedSetEntry("", "10"),
                ArchivedSetEntry("", "10"),
                ArchivedSetEntry("", "10")
            )
        )
        val advice = requireNotNull(ProgressionEngine.getAdvice(pullupEx, pullupV, rec))
        val (applied, _) = SetValidationEngine.applyProgressionTarget(pullupEx, pullupV, rec, advice)
        assertEquals("", applied.currentSets[0].kg)
        assertEquals("11", applied.currentSets[0].reps)
        assertEquals("11", applied.currentSets[1].reps)
        assertEquals("11", applied.currentSets[2].reps)
    }

    @Test
    fun toggleSetDoneUsesVariantRestOverrideWhenPresent() {
        val pushIncline = PpluProgram.exerciseAt(0, 2)!!
        val resCable = SetValidationEngine.toggleSetDone(
            pushIncline,
            pushIncline.variants[0],
            ExerciseRecord(),
            0
        )
        assertEquals(120, resCable.restSec)

        val resDb = SetValidationEngine.toggleSetDone(
            pushIncline,
            pushIncline.variants[1],
            ExerciseRecord(),
            0
        )
        assertEquals(150, resDb.restSec)

        val legsRf = PpluProgram.exerciseAt(2, 3)!!
        val resBulgarian = SetValidationEngine.toggleSetDone(
            legsRf,
            legsRf.variants[2],
            ExerciseRecord(),
            0
        )
        assertEquals(180, resBulgarian.restSec)
    }

    @Test
    fun archivingPushSharedExerciseUpdatesUpperPerformanceWithoutTouchingUpperDraft() {
        val snapshot = BackupMigrator.normalize(
            BackupMigrator.createEmptySnapshot().copy(
                selectedVariants = mapOf("0_2" to 1, "3_0" to 0),
                records = mapOf(
                    "0_2_1" to ExerciseRecord(
                        currentSets = listOf(
                            CurrentSetEntry("32", "10", true),
                            CurrentSetEntry("32", "10", true),
                            CurrentSetEntry("32", "10", true)
                        ),
                        currentFeeling = EffortFeeling.EASY,
                        note = "Banc 30°"
                    ),
                    "3_0_0" to ExerciseRecord(
                        currentSets = listOf(
                            CurrentSetEntry("34", "8", false),
                            CurrentSetEntry("", "", false),
                            CurrentSetEntry("", "", false)
                        ),
                        currentFeeling = EffortFeeling.TARGET
                    )
                )
            )
        )

        val archived = SetValidationEngine.archiveWorkoutSession(
            snapshot = snapshot,
            workoutIdx = 0,
            todayDateLabel = "15/12/26",
            nowMs = 1765800000000L
        )
        val updated = archived.updatedSnapshot

        // PUSH slot draft is cleared, durable performance updated
        val pushAfter = updated.recordFor(0, 2, 1)
        assertTrue(pushAfter.currentSets.all { it.kg.isEmpty() && !it.done })
        assertEquals("15/12/26", pushAfter.lastDate)
        assertEquals("32", pushAfter.lastSets[0].kg)
        assertEquals(0, pushAfter.history.single().workoutIdx)

        // UPPER slot immediately sees PUSH performance, history, PR & advice, while keeping its own draft!
        val upperAfter = updated.recordFor(3, 0, 0)
        assertEquals("15/12/26", upperAfter.lastDate)
        assertEquals("32", upperAfter.lastSets[0].kg)
        assertEquals(1, upperAfter.history.size)
        assertEquals("Banc 30°", upperAfter.note)
        assertEquals("34", upperAfter.currentSets[0].kg)
        assertEquals(EffortFeeling.TARGET, upperAfter.currentFeeling)

        val advice = requireNotNull(
            ProgressionEngine.getAdvice(
                PpluProgram.exerciseAt(3, 0)!!,
                PpluProgram.variantAt(3, 0, 0),
                upperAfter
            )
        )
        assertTrue(advice is ProgressionAdvice.UpWeight)
        assertTrue((advice as ProgressionAdvice.UpWeight).text.contains("34.5"))
    }

    @Test
    fun applyProgressionTargetHandlesMaintainDeloadAndOutOfRangeSetIndex() {
        val ex = PpluProgram.exerciseAt(0, 0)!!
        val v = ex.variants[0]
        val rec = ExerciseRecord(
            lastSets = listOf(
                ArchivedSetEntry("80", "8"),
                ArchivedSetEntry("80", "7"),
                ArchivedSetEntry("80", "6")
            )
        )

        val invalidToggle = SetValidationEngine.toggleSetDone(ex, v, rec, 99)
        assertFalse(invalidToggle.nowDone)
        assertFalse(invalidToggle.shouldStartRestTimer)

        val (maintainRec, _) = SetValidationEngine.applyProgressionTarget(
            ex,
            v,
            rec,
            ProgressionAdvice.Maintain(text = "Maintenir", targetKg = 80.0, targetReps = 8)
        )
        assertEquals("80", maintainRec.currentSets[0].kg)
        assertEquals("8", maintainRec.currentSets[0].reps)

        val (maintainFallback, _) = SetValidationEngine.applyProgressionTarget(
            ex,
            v,
            ExerciseRecord(),
            ProgressionAdvice.Maintain(targetKg = null, targetReps = null, text = "Maintenir")
        )
        assertEquals(ex.repMin.toString(), maintainFallback.currentSets[0].reps)

        val (deloadRec, _) = SetValidationEngine.applyProgressionTarget(
            ex,
            v,
            rec,
            ProgressionAdvice.Deload(targetKg = 67.5, reducedSets = null, mode = DeloadMode.LOAD_MINUS_15, text = "Deload")
        )
        assertEquals("67.5", deloadRec.currentSets[0].kg)
        assertEquals("8", deloadRec.currentSets[0].reps)

        val noHistoryPrefill = SetValidationEngine.prefillFromLastSession(ex, v, ExerciseRecord())
        assertFalse(noHistoryPrefill.second)
        assertTrue(noHistoryPrefill.first.currentSets.all { it.kg.isEmpty() })

        val badHistoryRestore = SetValidationEngine.restoreHistoryEntry(ex, v, rec, 99)
        assertFalse(badHistoryRestore.second)

        val pulleyEx = PpluProgram.exerciseAt(1, 0)!!
        val pulleyV = pulleyEx.variants[2]
        val recWithHist = ExerciseRecord(
            pulleyRatio = 2,
            history = listOf(
                HistoryEntry("01/12/26", listOf(ArchivedSetEntry("25", "10")), pulleyRatio = 1)
            )
        )
        val (restored, converted) = SetValidationEngine.restoreHistoryEntry(pulleyEx, pulleyV, recWithHist, 0)
        assertTrue(converted)
        assertEquals("50", restored.currentSets[0].kg)
        assertEquals("10", restored.currentSets[0].reps)
    }
}
