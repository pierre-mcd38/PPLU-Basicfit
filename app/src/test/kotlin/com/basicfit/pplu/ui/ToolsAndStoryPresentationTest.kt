package com.basicfit.pplu.ui

import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.HistoryPoint
import com.basicfit.pplu.domain.model.PrSummary
import com.basicfit.pplu.domain.model.SessionPrHighlight
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.ui.components.SparklineMetric
import com.basicfit.pplu.ui.components.buildHistoryEntryPresentation
import com.basicfit.pplu.ui.components.buildHistoryPrBannerUiModel
import com.basicfit.pplu.ui.components.clampPlateBarWeight
import com.basicfit.pplu.ui.components.extractSparklineValues
import com.basicfit.pplu.ui.components.formatHistoryDeleteMessage
import com.basicfit.pplu.ui.components.formatPlateRemainderWarning
import com.basicfit.pplu.ui.components.formatSparklinePointLabel
import com.basicfit.pplu.ui.components.isBarPresetSelected
import com.basicfit.pplu.ui.components.resolvePlateVisualStyle
import com.basicfit.pplu.ui.components.stepPlateTargetWeight
import com.basicfit.pplu.ui.story.buildRecapSheetUiModel
import com.basicfit.pplu.ui.story.buildRecapVictoryUiModel
import com.basicfit.pplu.ui.story.buildStoryPreviewUiModel
import com.basicfit.pplu.ui.theme.PlateColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolsAndStoryPresentationTest {

    @Test
    fun historyBannerSparklineEntryAndDeleteMessageCoverAllModes() {
        val emptyBanner = buildHistoryPrBannerUiModel(
            PrSummary(bestWeightKg = 0.0, bestEstimated1Rm = 0.0, currentBeatsPr = false),
            pointsCount = 0
        )
        assertFalse(emptyBanner.visible)
        assertFalse(emptyBanner.showSparkline)

        val weightPr = PrSummary(bestWeightKg = 100.0, bestEstimated1Rm = 125.4, currentBeatsPr = false)
        val singlePtBanner = buildHistoryPrBannerUiModel(weightPr, pointsCount = 1)
        assertTrue(singlePtBanner.visible)
        assertFalse(singlePtBanner.showSparkline)
        assertTrue(singlePtBanner.recordLabel.contains("100"))
        assertTrue(singlePtBanner.secondaryLabel.contains("125"))

        val multiPtBanner = buildHistoryPrBannerUiModel(weightPr, pointsCount = 3)
        assertTrue(multiPtBanner.showSparkline)
        assertTrue(multiPtBanner.showMetricToggle)

        val bwPr = PrSummary(bestWeightKg = 0.0, bestEstimated1Rm = 0.0, currentBeatsPr = false, bestReps = 14, isBodyweightMode = true)
        val bwBanner = buildHistoryPrBannerUiModel(bwPr, pointsCount = 2)
        assertTrue(bwBanner.visible)
        assertTrue(bwBanner.recordLabel.contains("PDC × 14"))
        assertEquals("Poids de corps", bwBanner.secondaryLabel)
        assertTrue(bwBanner.showSparkline)
        assertFalse(bwBanner.showMetricToggle)

        val points = listOf(
            HistoryPoint(dateLabel = "01/12/26", maxKgNormalized = 80.0, bestEstimated1Rm = 101.0, maxReps = 8),
            HistoryPoint(dateLabel = "10/12/26", maxKgNormalized = 85.0, bestEstimated1Rm = 108.0, maxReps = 10)
        )
        assertEquals(listOf(80.0, 85.0), extractSparklineValues(points, false, SparklineMetric.MAX_WEIGHT))
        assertEquals(listOf(101.0, 108.0), extractSparklineValues(points, false, SparklineMetric.ESTIMATED_1RM))
        assertEquals(listOf(8.0, 10.0), extractSparklineValues(points, true, SparklineMetric.MAX_WEIGHT))

        assertTrue(formatSparklinePointLabel(points[0], true, SparklineMetric.MAX_WEIGHT).contains("8 reps"))
        assertTrue(formatSparklinePointLabel(points[0], false, SparklineMetric.ESTIMATED_1RM).contains("101 kg 1RM"))
        assertTrue(formatSparklinePointLabel(points[0], false, SparklineMetric.MAX_WEIGHT).contains("80 kg"))

        assertTrue(formatHistoryDeleteMessage("10/12/26").contains("10/12/26"))
        assertFalse(formatHistoryDeleteMessage(null).contains("null"))

        val entry = HistoryEntry(
            date = "10/12/26",
            sets = listOf(ArchivedSetEntry("20", "12")),
            pulleyRatio = 2,
            workoutIdx = 4
        )
        val pulleyPres = buildHistoryEntryPresentation(entry, isPulley = true)
        assertEquals("UPPER A", pulleyPres.originShortTab)
        assertEquals("2:1", pulleyPres.pulleyRatioLabel)
        assertTrue(pulleyPres.setsSummary.contains("20"))

        val standardPres = buildHistoryEntryPresentation(entry.copy(workoutIdx = null), isPulley = false)
        assertNull(standardPres.originShortTab)
        assertNull(standardPres.pulleyRatioLabel)
    }

    @Test
    fun plateCalculatorPresentationHelpersCoverAllPlateSizesAndBounds() {
        assertEquals(PlateColors.Plate25, resolvePlateVisualStyle(25.0).color)
        assertEquals(PlateColors.Plate20, resolvePlateVisualStyle(20.0).color)
        assertEquals(PlateColors.Plate15, resolvePlateVisualStyle(15.0).color)
        assertEquals(PlateColors.Plate10, resolvePlateVisualStyle(10.0).color)
        assertEquals(PlateColors.Plate5, resolvePlateVisualStyle(5.0).color)
        assertEquals(PlateColors.Plate2_5, resolvePlateVisualStyle(2.5).color)
        assertEquals(PlateColors.Plate1_25, resolvePlateVisualStyle(1.25).color)

        assertEquals("62.5", stepPlateTargetWeight("60", 2.5))
        assertEquals("0", stepPlateTargetWeight("1", -2.5))
        assertEquals("2.5", stepPlateTargetWeight("invalid", 2.5))

        assertEquals(0.0, clampPlateBarWeight(-5.0), 0.001)
        assertEquals(20.0, clampPlateBarWeight(20.0), 0.001)
        assertEquals(100.0, clampPlateBarWeight(150.0), 0.001)

        assertTrue(isBarPresetSelected(20.02, 20.0))
        assertFalse(isBarPresetSelected(19.5, 20.0))

        assertNull(formatPlateRemainderWarning(0.0))
        assertNotNull(formatPlateRemainderWarning(1.0))
    }

    @Test
    fun recapAndStoryPreviewModelsCoverMultiProgramEmptyAndSharingStates() {
        val log = WorkoutSessionLog(
            id = "4_1000",
            workoutIdx = 4,
            completedAtMs = 1000L,
            dateLabel = "10/12/26",
            durationMin = 50,
            completedSets = 21,
            totalSets = 21,
            exercisesCount = 7,
            totalVolumeKg = 4500.0,
            prCount = 2
        )
        val justArchived = buildRecapSheetUiModel(log, isJustArchived = true)
        assertEquals("Séance UPPER A archivée !", justArchived.title)
        assertTrue(justArchived.subtitle.contains("UL + UL"))
        assertTrue(justArchived.subtitle.contains("50 min"))
        assertTrue(justArchived.subtitle.contains("21/21 séries"))
        assertTrue(justArchived.subtitle.contains("2 PR"))

        val historyRecap = buildRecapSheetUiModel(log.copy(workoutIdx = 99, durationMin = 0, totalVolumeKg = 0.0, prCount = 0), false)
        assertEquals("Recap SÉANCE • 10/12/26", historyRecap.title)
        assertFalse(historyRecap.subtitle.contains("min"))
        assertFalse(historyRecap.subtitle.contains("PR"))

        val snapshot = BackupMigrator.createEmptySnapshot().copy(sessionLogs = listOf(log))
        val sheetMode = buildStoryPreviewUiModel(snapshot, TrainingProgram.UL_UL, selectedWorkoutIdx = 0, isRecapMode = false, isSharing = false)
        assertEquals(4, sheetMode.resolvedWorkoutIdx)
        assertEquals("Partager PNG", sheetMode.primaryShareLabel)
        assertEquals("Pack 4 PNG", sheetMode.packShareLabel)
        assertTrue(sheetMode.canSharePrimary)
        assertFalse(sheetMode.useScrollableTabs)

        val recapWithLog = buildStoryPreviewUiModel(snapshot, TrainingProgram.UL_UL, selectedWorkoutIdx = 4, isRecapMode = true, isSharing = false)
        assertTrue(recapWithLog.sheetTitle.startsWith("Recap"))
        assertEquals("Partager Recap", recapWithLog.primaryShareLabel)
        assertTrue(recapWithLog.canSharePrimary)

        val recapWithoutLog = buildStoryPreviewUiModel(snapshot, TrainingProgram.UL_UL, selectedWorkoutIdx = 5, isRecapMode = true, isSharing = false)
        assertFalse(recapWithoutLog.canSharePrimary)
        assertTrue(recapWithoutLog.emptyRecapMessage.contains("LOWER A"))

        val sharingModel = buildStoryPreviewUiModel(
            snapshot,
            TrainingProgram.PPL_U,
            selectedWorkoutIdx = 0,
            isRecapMode = false,
            isSharing = true,
            programIndicesOverride = listOf(0, 1, 2, 3, 4)
        )
        assertTrue(sharingModel.useScrollableTabs)
        assertFalse(sharingModel.canSharePrimary)
        assertEquals("Pack 5 PNG", sharingModel.packShareLabel)
    }

    @Test
    fun recapVictoryUiModelCoversPrDeloadStreakAndZeroVolumeStates() {
        val prLog = WorkoutSessionLog(
            id = "0_1000",
            workoutIdx = 0,
            completedAtMs = 1000L,
            dateLabel = "12/12/26",
            durationMin = 55,
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6,
            totalVolumeKg = 5200.0,
            prCount = 2,
            prHighlights = listOf(
                SessionPrHighlight("Développé couché", "90×8"),
                SessionPrHighlight("Écartés poulie", "15×15")
            )
        )
        val victoryPr = buildRecapVictoryUiModel(prLog, streakWeeks = 4, isJustArchived = true)
        assertEquals("2 RECORDS BATTUS", victoryPr.badgeLabel)
        assertEquals("Bravo, PUSH validée !", victoryPr.headline)
        assertTrue(victoryPr.showCelebration)
        assertEquals(2, victoryPr.prHighlights.size)
        assertEquals("Tonnage", victoryPr.stats[0].label)
        assertEquals("Durée", victoryPr.stats[1].label)
        assertEquals("55 min", victoryPr.stats[1].value)
        assertEquals("Flamme", victoryPr.stats[2].label)
        assertEquals("4 sem.", victoryPr.stats[2].value)

        val deloadLog = prLog.copy(
            prCount = 0,
            prHighlights = emptyList(),
            isDeload = true,
            totalVolumeKg = 0.0,
            durationMin = null
        )
        val victoryDeload = buildRecapVictoryUiModel(deloadLog, streakWeeks = 0, isJustArchived = false)
        assertEquals("DELOAD TERMINÉ", victoryDeload.badgeLabel)
        assertEquals("Recap PUSH • 12/12/26", victoryDeload.headline)
        assertFalse(victoryDeload.showCelebration)
        assertEquals("Séries", victoryDeload.stats[0].label)
        assertEquals("Exercices", victoryDeload.stats[1].label)
        assertEquals("Exercices", victoryDeload.stats[2].label)

        val singlePrLog = prLog.copy(prCount = 1, prHighlights = listOf(SessionPrHighlight("Curl", "16×10")))
        val victorySinglePr = buildRecapVictoryUiModel(singlePrLog, streakWeeks = 0, isJustArchived = true)
        assertEquals("1 RECORD BATTU", victorySinglePr.badgeLabel)
        assertEquals("Records", victorySinglePr.stats[2].label)
        assertEquals("1 PR", victorySinglePr.stats[2].value)

        val standardLog = prLog.copy(prCount = 0, prHighlights = emptyList(), isDeload = false)
        val victoryStandard = buildRecapVictoryUiModel(standardLog, streakWeeks = 0, isJustArchived = true)
        assertEquals("SÉANCE TERMINÉE", victoryStandard.badgeLabel)
        assertEquals("Séries", victoryStandard.stats[2].label)
    }
}
