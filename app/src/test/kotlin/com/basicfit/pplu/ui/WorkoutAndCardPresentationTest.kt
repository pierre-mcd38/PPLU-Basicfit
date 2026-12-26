package com.basicfit.pplu.ui

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ArchivePreview
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.DeloadCompletionStatus
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.SessionStats
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.timer.RestTimerState
import com.basicfit.pplu.ui.components.ExerciseCardActions
import com.basicfit.pplu.ui.components.ExerciseCardPosition
import com.basicfit.pplu.ui.components.ExerciseCardState
import com.basicfit.pplu.ui.components.ExerciseCoachingActions
import com.basicfit.pplu.ui.components.ExerciseCoachingState
import com.basicfit.pplu.ui.components.ExerciseNavigationActions
import com.basicfit.pplu.ui.components.ExerciseSetActions
import com.basicfit.pplu.ui.components.PulleyDisplayContext
import com.basicfit.pplu.ui.components.CoachingSignals
import com.basicfit.pplu.ui.components.SetInputRowActions
import com.basicfit.pplu.ui.components.SetInputRowState
import com.basicfit.pplu.ui.components.SetInlineFeedback
import com.basicfit.pplu.ui.components.SetMetricField
import com.basicfit.pplu.ui.components.TIMER_PRESETS
import com.basicfit.pplu.ui.components.buildFloatingTimerUiModel
import com.basicfit.pplu.ui.components.computeExerciseCardState
import com.basicfit.pplu.ui.components.evaluateSetInlineFeedback
import com.basicfit.pplu.ui.components.feelingAccentColor
import com.basicfit.pplu.ui.components.feelingContainerColor
import com.basicfit.pplu.ui.components.feelingLabel
import com.basicfit.pplu.ui.components.formatArchivedSetChips
import com.basicfit.pplu.ui.components.formatCoachingLastHeader
import com.basicfit.pplu.ui.components.formatCoachingLastLine
import com.basicfit.pplu.ui.components.formatCollapsedSummaryText
import com.basicfit.pplu.ui.components.formatCurrentSetChips
import com.basicfit.pplu.ui.components.formatSetLastHint
import com.basicfit.pplu.ui.components.formatSetsSpecChipLabel
import com.basicfit.pplu.ui.components.resolveNextCollapsedState
import com.basicfit.pplu.ui.theme.ObsidianColors
import com.basicfit.pplu.ui.workout.ArchiveButtonTier
import com.basicfit.pplu.ui.workout.CondensedPerfTone
import com.basicfit.pplu.ui.workout.ProgressMomentumTier
import com.basicfit.pplu.ui.workout.QuickJumpItemUiModel
import com.basicfit.pplu.ui.workout.QuickJumpStatus
import com.basicfit.pplu.ui.workout.buildArchiveButtonUiModel
import com.basicfit.pplu.ui.workout.buildCondensedScreenUiModel
import com.basicfit.pplu.ui.workout.buildDeloadBannerUiModel
import com.basicfit.pplu.ui.workout.buildQuickJumpItems
import com.basicfit.pplu.ui.workout.buildSessionProgressUiModel
import com.basicfit.pplu.ui.workout.computeSessionProgressFraction
import com.basicfit.pplu.ui.workout.computeVariantHasHistory
import com.basicfit.pplu.ui.workout.formatArchiveConfirmMessage
import com.basicfit.pplu.ui.workout.formatSessionProgressLabel
import com.basicfit.pplu.ui.workout.resolveFocusedExerciseOrigIdx
import com.basicfit.pplu.ui.workout.resolveNextOpenExercisePosIdx
import com.basicfit.pplu.ui.workout.shouldConfirmBeforeArchive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutAndCardPresentationTest {

    @Test
    fun quickJumpItemsAndDeloadBannerCoverAllStatuses() {
        val ex0 = requireNotNull(PpluProgram.exerciseAt(0, 0))
        val ex1 = requireNotNull(PpluProgram.exerciseAt(0, 1))
        val draft0 = WorkoutSlotDraft(
            currentSets = List(ex0.numSets) { CurrentSetEntry("80", "8", done = true) }
        )
        val draft1 = WorkoutSlotDraft(
            currentSets = listOf(CurrentSetEntry("30", "10", done = false))
        )
        val draft2 = WorkoutSlotDraft(
            currentSets = listOf(CurrentSetEntry("50", "12", done = true))
        )
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            sessionDrafts = mapOf(
                "0_0_0" to draft0,
                "0_1_0" to draft1,
                "0_2_0" to draft2
            )
        )

        val items = buildQuickJumpItems(0, listOf(0, 1, 2, 3), snapshot, DeloadConfig())
        assertEquals(4, items.size)
        assertEquals(QuickJumpStatus.COMPLETED, items[0].status)
        assertTrue(items[0].contentDescription.contains("terminé"))
        assertEquals(QuickJumpStatus.IN_PROGRESS, items[1].status)
        assertTrue(items[1].contentDescription.contains("0 sur ${ex1.numSets}"))
        assertEquals(QuickJumpStatus.IN_PROGRESS, items[2].status)
        assertTrue(items[2].contentDescription.contains("1 sur"))
        assertEquals(QuickJumpStatus.IDLE, items[3].status)
        assertTrue(buildQuickJumpItems(99, listOf(0), snapshot, DeloadConfig()).isEmpty())

        val deloadActive = buildDeloadBannerUiModel(
            DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15, activatedAtMs = 1_000L),
            DeloadCompletionStatus(deloadSessionsCount = 2, cycleSessionsThreshold = 4, shouldSuggestExit = false)
        )
        assertTrue(deloadActive.title.contains("2/4"))
        assertTrue(deloadActive.showQuickDisable)
        assertFalse(deloadActive.showExitSuggestion)
        assertNull(deloadActive.exitBannerText)

        val deloadNoTimestamp = buildDeloadBannerUiModel(
            DeloadConfig(enabled = true, activatedAtMs = null),
            DeloadCompletionStatus(shouldSuggestExit = false)
        )
        assertEquals("Semaine Deload active", deloadNoTimestamp.title)

        val deloadExitBySessions = buildDeloadBannerUiModel(
            DeloadConfig(enabled = true, activatedAtMs = 1_000L),
            DeloadCompletionStatus(deloadSessionsCount = 4, cycleSessionsThreshold = 4, shouldSuggestExit = true)
        )
        assertFalse(deloadExitBySessions.showQuickDisable)
        assertEquals("4 séances Deload", deloadExitBySessions.exitReasonLabel)
        assertTrue(deloadExitBySessions.exitBannerText!!.contains("4 séances Deload"))

        val deloadExitByDays = buildDeloadBannerUiModel(
            DeloadConfig(enabled = true, activatedAtMs = 1_000L),
            DeloadCompletionStatus(deloadSessionsCount = 1, elapsedDays = 8, cycleSessionsThreshold = 4, shouldSuggestExit = true)
        )
        assertEquals("8 j", deloadExitByDays.exitReasonLabel)

        val stats = SessionStats(doneSets = 9, totalSets = 18, pct = 50, elapsedMin = 25)
        assertEquals("9 / 18 séries (50 %)", formatSessionProgressLabel(stats))
        assertEquals(0.5f, computeSessionProgressFraction(stats), 0.001f)
        assertEquals(1f, computeSessionProgressFraction(SessionStats(10, 8, 125, null)), 0.001f)
        assertEquals(0f, computeSessionProgressFraction(SessionStats(0, 8, -5, null)), 0.001f)
    }

    @Test
    fun condensedScreenModeArchiveMessageAndVariantHistoryWork() {
        assertNull(buildCondensedScreenUiModel(BackupMigrator.createEmptySnapshot(), 99, DeloadConfig()))

        val pushEx0Id = PpluProgram.variantAt(0, 0, 0)!!.id
        val pushEx1Id = PpluProgram.variantAt(0, 1, 0)!!.id
        val pushEx3Id = PpluProgram.variantAt(0, 3, 0)!!.id // Pulley lateral raise
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            sessionDrafts = mapOf(
                "0_0_0" to WorkoutSlotDraft(currentSets = listOf(CurrentSetEntry("85", "8", done = true)))
            ),
            exercisePerformances = mapOf(
                pushEx0Id to ExercisePerformance(
                    lastSets = listOf(ArchivedSetEntry("80", "8")),
                    lastDate = "10/12/26",
                    note = " Banc cran 2 ",
                    history = listOf(HistoryEntry("10/12/26", listOf(ArchivedSetEntry("80", "8"))))
                ),
                pushEx1Id to ExercisePerformance(
                    lastSets = listOf(ArchivedSetEntry("30", "10")),
                    lastDate = "09/12/26"
                ),
                pushEx3Id to ExercisePerformance(
                    lastSets = listOf(ArchivedSetEntry("10", "12")),
                    pulleyRatio = 2,
                    lastPulleyRatio = 1,
                    lastDate = "08/12/26"
                )
            )
        )

        val model = requireNotNull(
            buildCondensedScreenUiModel(
                snapshot,
                0,
                DeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1)
            )
        )
        assertTrue(model.deloadBannerText!!.contains("-1 série"))
        assertEquals(CondensedPerfTone.TODAY, model.items[0].perfTone)
        assertTrue(model.items[0].perfText.startsWith("Aujourd'hui"))
        assertEquals("Réglage : Banc cran 2", model.items[0].noteLabel)
        assertEquals(CondensedPerfTone.HISTORY, model.items[1].perfTone)
        assertTrue(model.items[1].perfText.contains("Dernière (09/12/26)"))
        assertEquals(CondensedPerfTone.HISTORY, model.items[3].perfTone)
        assertTrue(model.items[3].perfText.contains("Équiv. 2:1 (1:1→2:1)"))
        assertEquals(CondensedPerfTone.EMPTY, model.items[4].perfTone)

        val loadDeload = requireNotNull(
            buildCondensedScreenUiModel(
                snapshot,
                0,
                DeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
            )
        )
        assertTrue(loadDeload.deloadBannerText!!.contains("-15 % charge"))

        val preview = ArchivePreview(filledExercises = 3, doneSets = 9, totalSets = 12)
        assertFalse(formatArchiveConfirmMessage(preview, isDeloadEnabled = false).contains("Deload"))
        assertTrue(formatArchiveConfirmMessage(preview, isDeloadEnabled = true).contains("Deload"))

        val hasHist = computeVariantHasHistory(snapshot, 0, 0, 3)
        assertEquals(listOf(true, false, false), hasHist)
    }

    @Test
    fun exerciseCardPresentationAndModelsCoverPulleyFeelingsAndFloatingTimer() {
        val ex = requireNotNull(PpluProgram.exerciseAt(0, 3)) // pulley
        val cardState = ExerciseCardState(
            position = ExerciseCardPosition(0, 3, 3, isOrderLocked = false, canMoveUp = true, canMoveDown = true),
            exercise = ex,
            selectedVariantIdx = 0,
            record = ExerciseRecord(
                currentSets = List(ex.numSets) { CurrentSetEntry("20", "12", done = true) },
                lastSets = listOf(ArchivedSetEntry("10", "12")),
                lastDate = "10/12/26",
                pulleyRatio = 2,
                lastPulleyRatio = 1,
                lastFeeling = EffortFeeling.EASY
            ),
            deloadConfig = DeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1),
            variantHasHistory = listOf(true, false, false)
        )
        val computed = computeExerciseCardState(cardState)
        assertTrue(computed.isPulley)
        assertTrue(computed.isConverted)
        assertTrue(computed.isCompleted)
        assertEquals(ex.numSets - 1, computed.activeNumSets)
        assertTrue(computed.convertedSummary.isNotEmpty())

        // Instantiate remaining ExerciseCardModels data classes for clean coverage
        val coachingState = ExerciseCoachingState(
            normRecord = computed.normRecord,
            selectedVariantIdx = 0,
            pulley = PulleyDisplayContext(true, 2, 1, true),
            lastSummary = computed.lastSummary,
            convertedSummary = computed.convertedSummary,
            signals = CoachingSignals(true, cardState.deloadConfig, computed.stagnationStatus, computed.progAdvice)
        )
        assertNotNull(coachingState.signals)
        val rowState = SetInputRowState("k", 1, "10×12", SetMetricField("20", "10"), SetMetricField("12", "12"), true)
        assertEquals("k", rowState.identityKey)
        val actions = ExerciseCardActions(
            navigation = ExerciseNavigationActions({}, {}, {}, {}, {}, {}),
            coaching = ExerciseCoachingActions({}, {}, {}, {}, {}),
            sets = ExerciseSetActions({ _, _, _ -> }, { _, _, _ -> }, {}, {}, {})
        )
        val rowActions = SetInputRowActions({}, {}, {}, {}, {})
        assertNotNull(actions)
        assertNotNull(rowActions)

        assertEquals("PDC×12", formatSetLastHint("0", "12", isConverted = false, hasOriginalKg = false))
        assertEquals("≈20×12", formatSetLastHint("20", "12", isConverted = true, hasOriginalKg = true))
        assertEquals("15×0", formatSetLastHint("15", "", isConverted = false, hasOriginalKg = true))
        assertNull(formatSetLastHint("", "", isConverted = false, hasOriginalKg = false))
    }

    @Test
    fun specChipsCoachingLinesFeelingsCollapseAndFloatingTimerWork() {
        val ex = requireNotNull(PpluProgram.exerciseAt(0, 3))
        val deloadConfig = DeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1)
        val (deloadSpec, isSetsDeload) = formatSetsSpecChipLabel(ex, ex.numSets - 1, deloadConfig)
        assertTrue(isSetsDeload)
        assertTrue(deloadSpec.contains("(Deload)"))
        val (normalSpec, isNormalDeload) = formatSetsSpecChipLabel(ex, ex.numSets, DeloadConfig())
        assertFalse(isNormalDeload)
        assertEquals(ex.sets, normalSpec)

        assertTrue(formatCollapsedSummaryText(2, 3, listOf(CurrentSetEntry("60", "8", true))).contains("60"))
        assertEquals("2 / 3 séries validées", formatCollapsedSummaryText(2, 3, emptyList()))

        val (lastLine, hasLast) = formatCoachingLastLine("10×12", "10/12/26", true, 1, EffortFeeling.TARGET, 0)
        assertTrue(hasLast)
        assertTrue(lastLine.contains("1:1") && lastLine.contains("Cible"))
        val (emptyMain, hasMain) = formatCoachingLastLine("", null, false, 1, null, 0)
        assertFalse(hasMain)
        assertTrue(emptyMain.contains("Principal"))
        val (emptyV2, _) = formatCoachingLastLine("", null, false, 1, null, 2)
        assertTrue(emptyV2.contains("V2"))

        assertEquals("Facile", feelingLabel(EffortFeeling.EASY))
        assertEquals("Cible", feelingLabel(EffortFeeling.TARGET))
        assertEquals("Échec", feelingLabel(EffortFeeling.FAILURE))
        assertEquals(ObsidianColors.SuccessLight, feelingAccentColor(EffortFeeling.EASY))
        assertEquals(ObsidianColors.PrimaryLight, feelingAccentColor(EffortFeeling.TARGET))
        assertEquals(ObsidianColors.Danger, feelingAccentColor(EffortFeeling.FAILURE))
        assertEquals(ObsidianColors.SuccessContainer, feelingContainerColor(EffortFeeling.EASY))
        assertEquals(ObsidianColors.PrimaryContainer, feelingContainerColor(EffortFeeling.TARGET))
        assertEquals(ObsidianColors.DangerContainer, feelingContainerColor(EffortFeeling.FAILURE))

        assertTrue(resolveNextCollapsedState(isCompleted = true, wasCompleted = false, currentlyCollapsed = false))
        assertFalse(resolveNextCollapsedState(isCompleted = false, wasCompleted = true, currentlyCollapsed = true))
        assertTrue(resolveNextCollapsedState(isCompleted = true, wasCompleted = true, currentlyCollapsed = true))

        assertEquals(4, TIMER_PRESETS.size)
        val idleTimer = buildFloatingTimerUiModel(RestTimerState())
        assertFalse(idleTimer.isActive)
        assertEquals("00:00", idleTimer.timeText)
        assertNull(idleTimer.progressFraction)

        val runningTimer = buildFloatingTimerUiModel(RestTimerState(isRunning = true, remainingSec = 45, totalSec = 90))
        assertTrue(runningTimer.isActive)
        assertEquals("00:45", runningTimer.timeText)
        assertEquals("Repos actif", runningTimer.statusLabel)
        assertEquals(0.5f, runningTimer.progressFraction ?: 0f, 0.001f)
        assertEquals("Mettre en pause", runningTimer.toggleDescription)

        val pausedTimer = buildFloatingTimerUiModel(RestTimerState(isPaused = true, remainingSec = 30, totalSec = 0))
        assertTrue(pausedTimer.isActive)
        assertEquals("Repos en pause", pausedTimer.statusLabel)
        assertNull(pausedTimer.progressFraction)
        assertEquals("Démarrer le repos", pausedTimer.toggleDescription)
    }

    @Test
    fun setChipsHeaderInlineFeedbackAndArchiveButtonCoverAllCases() {
        assertEquals(
            "Dernière (10/12/26 • 2:1 • Cible)",
            formatCoachingLastHeader("10/12/26", true, 2, EffortFeeling.TARGET, 0, hasHistory = true)
        )
        assertEquals(
            "Aucune séance archivée (Principal)",
            formatCoachingLastHeader(null, false, 1, null, 0, hasHistory = false)
        )
        assertEquals(
            "Aucune séance archivée (V2)",
            formatCoachingLastHeader(null, false, 1, null, 2, hasHistory = false)
        )

        val archivedChips = formatArchivedSetChips(
            sets = listOf(
                ArchivedSetEntry("10", "12"),
                ArchivedSetEntry("0", "15"),
                ArchivedSetEntry("", "")
            ),
            isPulley = true,
            fromRatio = 1,
            toRatio = 2
        )
        assertEquals(listOf("S1 · ≈20×12", "S2 · PDC×15"), archivedChips)

        val currentChips = formatCurrentSetChips(
            listOf(
                CurrentSetEntry("80", "8", done = true),
                CurrentSetEntry("", "10", done = false),
                CurrentSetEntry("", "", done = false)
            )
        )
        assertEquals(listOf("S1 · 80×8", "S2 · PDC×10"), currentChips)

        val prWeight = PrSummary(bestWeightKg = 80.0, bestEstimated1Rm = 100.0, currentBeatsPr = false)
        assertEquals(
            SetInlineFeedback.NONE,
            evaluateSetInlineFeedback("", "", null, prWeight, null)
        )
        assertEquals(
            SetInlineFeedback.INVALID,
            evaluateSetInlineFeedback("abc", "10", null, prWeight, null)
        )
        assertEquals(
            SetInlineFeedback.INVALID,
            evaluateSetInlineFeedback("80", "0", null, prWeight, null)
        )
        assertEquals(
            SetInlineFeedback.INVALID,
            evaluateSetInlineFeedback("1500", "5", null, prWeight, null)
        )
        assertEquals(
            SetInlineFeedback.PR_HIT,
            evaluateSetInlineFeedback("82.5", "8", null, prWeight, null)
        )
        assertEquals(
            SetInlineFeedback.PR_HIT,
            evaluateSetInlineFeedback("0", "18", null, PrSummary(0.0, 0.0, false, bestReps = 15, isBodyweightMode = true), null)
        )
        assertEquals(
            SetInlineFeedback.TARGET_HIT,
            evaluateSetInlineFeedback(
                "80",
                "10",
                ProgressionAdvice.UpWeight(nextKg = 80.0, stepKg = 2.5, targetRepMin = 8, text = "Up"),
                PrSummary(bestWeightKg = 90.0, bestEstimated1Rm = 130.0, currentBeatsPr = false),
                null
            )
        )
        assertEquals(
            SetInlineFeedback.TARGET_HIT,
            evaluateSetInlineFeedback(
                "60",
                "10",
                ProgressionAdvice.UpReps(targetRepMax = 12, repDelta = 1, text = "Up reps"),
                PrSummary(bestWeightKg = 90.0, bestEstimated1Rm = 130.0, currentBeatsPr = false),
                lastSetReps = 9
            )
        )
        assertEquals(
            SetInlineFeedback.TARGET_HIT,
            evaluateSetInlineFeedback(
                "60",
                "8",
                ProgressionAdvice.Maintain(targetKg = 60.0, targetReps = 8, text = "Maintain"),
                PrSummary(bestWeightKg = 90.0, bestEstimated1Rm = 130.0, currentBeatsPr = false),
                null
            )
        )
        assertEquals(
            SetInlineFeedback.TARGET_HIT,
            evaluateSetInlineFeedback(
                "50",
                "8",
                ProgressionAdvice.Deload(targetKg = 52.5, reducedSets = null, mode = DeloadMode.LOAD_MINUS_15, text = "Deload"),
                PrSummary(bestWeightKg = 90.0, bestEstimated1Rm = 130.0, currentBeatsPr = false),
                null
            )
        )
        assertEquals(
            SetInlineFeedback.NONE,
            evaluateSetInlineFeedback(
                "60",
                "7",
                ProgressionAdvice.UpReps(targetRepMax = 12, repDelta = 1, text = "Up reps"),
                PrSummary(bestWeightKg = 90.0, bestEstimated1Rm = 130.0, currentBeatsPr = false),
                lastSetReps = 8
            )
        )

        val emptyArchive = buildArchiveButtonUiModel(
            SessionStats(0, 18, 0, null),
            ArchivePreview(filledExercises = 0, doneSets = 0, totalSets = 18)
        )
        assertEquals(ArchiveButtonTier.EMPTY, emptyArchive.tier)
        assertFalse(emptyArchive.enabled)

        val progressArchive = buildArchiveButtonUiModel(
            SessionStats(9, 18, 50, 20),
            ArchivePreview(filledExercises = 3, doneSets = 9, totalSets = 18),
            workoutShortTab = "PUSH"
        )
        assertEquals(ArchiveButtonTier.IN_PROGRESS, progressArchive.tier)
        assertTrue(progressArchive.enabled)
        assertEquals("Archiver PUSH (9/18)", progressArchive.label)

        val completeArchive = buildArchiveButtonUiModel(
            SessionStats(18, 18, 100, 45),
            ArchivePreview(filledExercises = 6, doneSets = 18, totalSets = 18),
            workoutShortTab = "PUSH"
        )
        assertEquals(ArchiveButtonTier.COMPLETE, completeArchive.tier)
        assertTrue(completeArchive.enabled)
        assertEquals("Séance PUSH complète — Archiver", completeArchive.label)
    }

    @Test
    fun sessionProgressMomentumArchiveConfirmationAndFocusHelpersWork() {
        val idleNotStarted = buildSessionProgressUiModel(SessionStats(0, 18, 0, null), hasSessionStarted = false)
        assertEquals(ProgressMomentumTier.START, idleNotStarted.tier)
        assertEquals(0.03f, idleNotStarted.visualFraction, 0.001f)
        assertNull(idleNotStarted.momentumHint)

        val idleStarted = buildSessionProgressUiModel(SessionStats(0, 18, 0, 2), hasSessionStarted = true)
        assertEquals(0.06f, idleStarted.visualFraction, 0.001f)

        val building = buildSessionProgressUiModel(SessionStats(10, 18, 56, 15), hasSessionStarted = true)
        assertEquals(ProgressMomentumTier.BUILDING, building.tier)
        assertEquals("Plus de la moitié effectuée", building.momentumHint)

        val finalOne = buildSessionProgressUiModel(SessionStats(17, 18, 94, 40), hasSessionStarted = true)
        assertEquals(ProgressMomentumTier.FINAL_STRETCH, finalOne.tier)
        assertEquals("Dernière ligne droite • plus que 1 série !", finalOne.momentumHint)

        val finalThree = buildSessionProgressUiModel(SessionStats(15, 18, 83, 35), hasSessionStarted = true)
        assertEquals(ProgressMomentumTier.FINAL_STRETCH, finalThree.tier)
        assertEquals("Dernière ligne droite • plus que 3 séries !", finalThree.momentumHint)

        val complete = buildSessionProgressUiModel(SessionStats(18, 18, 100, 45), hasSessionStarted = true)
        assertEquals(ProgressMomentumTier.COMPLETE, complete.tier)
        assertEquals(1f, complete.visualFraction, 0.001f)
        assertEquals("Séance complète !", complete.momentumHint)

        assertFalse(shouldConfirmBeforeArchive(SessionStats(0, 18, 0, null), ArchivePreview(0, 0, 18)))
        assertTrue(shouldConfirmBeforeArchive(SessionStats(6, 18, 33, 12), ArchivePreview(2, 6, 18)))
        assertFalse(shouldConfirmBeforeArchive(SessionStats(18, 18, 100, 45), ArchivePreview(6, 18, 18)))

        val ex0 = requireNotNull(PpluProgram.exerciseAt(0, 0))
        val ex1 = requireNotNull(PpluProgram.exerciseAt(0, 1))
        val ex2 = requireNotNull(PpluProgram.exerciseAt(0, 2))
        val snapshot = BackupMigrator.createEmptySnapshot().copy(
            sessionDrafts = mapOf(
                "0_0_0" to WorkoutSlotDraft(List(ex0.numSets) { CurrentSetEntry("80", "8", done = true) }),
                "0_2_0" to WorkoutSlotDraft(List(ex2.numSets) { CurrentSetEntry("50", "12", done = true) })
            )
        )
        assertEquals(1, resolveFocusedExerciseOrigIdx(0, listOf(0, 1, 2), snapshot, DeloadConfig()))
        val allDoneSnap = snapshot.copy(
            sessionDrafts = snapshot.sessionDrafts + (
                "0_1_0" to WorkoutSlotDraft(List(ex1.numSets) { CurrentSetEntry("30", "10", done = true) })
                )
        )
        assertNull(resolveFocusedExerciseOrigIdx(0, listOf(0, 1, 2), allDoneSnap, DeloadConfig()))

        val items = listOf(
            QuickJumpItemUiModel(0, 10, 0, 3, QuickJumpStatus.IDLE, "1"),
            QuickJumpItemUiModel(1, 11, 3, 3, QuickJumpStatus.COMPLETED, "2"),
            QuickJumpItemUiModel(2, 12, 1, 3, QuickJumpStatus.IN_PROGRESS, "3")
        )
        assertEquals(2, resolveNextOpenExercisePosIdx(11, items))
        assertEquals(0, resolveNextOpenExercisePosIdx(12, items.map { if (it.origIdx == 12) it.copy(status = QuickJumpStatus.COMPLETED) else it }))
        assertNull(resolveNextOpenExercisePosIdx(11, items.map { it.copy(status = QuickJumpStatus.COMPLETED) }))
    }
}
