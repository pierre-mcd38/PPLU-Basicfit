package com.basicfit.pplu.ui

import com.basicfit.pplu.data.prefs.AutoBackupSettings
import com.basicfit.pplu.data.prefs.HealthConnectSettings
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.ImportPreview
import com.basicfit.pplu.domain.model.PersonalRecordsSummary
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.VariantPersonalRecord
import com.basicfit.pplu.domain.model.WeeklyMuscleVolume
import com.basicfit.pplu.domain.model.WeeklyTrendBucket
import com.basicfit.pplu.domain.model.WorkoutPersonalRecordsGroup
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.health.HealthConnectAvailability
import com.basicfit.pplu.platform.health.HealthConnectStatus
import com.basicfit.pplu.platform.timer.NotificationPermissionStatus
import com.basicfit.pplu.ui.system.HealthConnectActionMode
import com.basicfit.pplu.ui.system.PasteJsonValidationState
import com.basicfit.pplu.ui.system.SystemUiState
import com.basicfit.pplu.ui.system.VolumeProgressTier
import com.basicfit.pplu.ui.system.WeeklyTrendMetric
import com.basicfit.pplu.ui.system.buildBackupStatusPresentation
import com.basicfit.pplu.ui.system.buildHealthConnectPresentation
import com.basicfit.pplu.ui.system.buildPersonalRecordCardUiModel
import com.basicfit.pplu.ui.system.buildTimerAlertPresentation
import com.basicfit.pplu.ui.system.buildWeeklyTrendUiModel
import com.basicfit.pplu.ui.system.buildWeeklyVolumeItems
import com.basicfit.pplu.ui.system.formatImportMigrationBanner
import com.basicfit.pplu.ui.system.formatImportPreviewDate
import com.basicfit.pplu.ui.system.formatProgramDaysBadge
import com.basicfit.pplu.ui.system.formatSessionLogMeta
import com.basicfit.pplu.ui.system.resolveFilteredPrGroups
import com.basicfit.pplu.ui.system.resolveWorkoutShortLabel
import com.basicfit.pplu.ui.system.selectDisplayedSessionLogs
import com.basicfit.pplu.ui.system.toggleSelectedEpochDay
import com.basicfit.pplu.ui.system.validatePastedBackupText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemPresentationTest {

    @Test
    fun weeklyTrendVolumeAndSessionLogHelpersCoverAllStates() {
        val emptyTrend = buildWeeklyTrendUiModel(
            listOf(WeeklyTrendBucket(1L, "S1", 0, 0.0, false)),
            WeeklyTrendMetric.SESSIONS
        )
        assertFalse(emptyTrend.hasAnyActivity)
        assertEquals("Séances / sem.", emptyTrend.badge)

        val buckets = listOf(
            WeeklyTrendBucket(1L, "S1", 0, 0.0, false),
            WeeklyTrendBucket(8L, "S2", 2, 850.0, false),
            WeeklyTrendBucket(15L, "S3", 4, 2400.0, true)
        )
        val sessionsModel = buildWeeklyTrendUiModel(buckets, WeeklyTrendMetric.SESSIONS)
        assertTrue(sessionsModel.hasAnyActivity)
        assertTrue(sessionsModel.totalLabel.contains("6 séances sur 3 sem."))
        assertEquals("0", sessionsModel.bars[0].valueText)
        assertEquals(4f, sessionsModel.bars[0].heightDp, 0.01f)
        assertEquals("4", sessionsModel.bars[2].valueText)
        assertTrue(sessionsModel.bars[2].isCurrentWeek)

        val volumeModel = buildWeeklyTrendUiModel(buckets, WeeklyTrendMetric.VOLUME)
        assertEquals("Tonnage / sem.", volumeModel.badge)
        assertEquals("850", volumeModel.bars[1].valueText)
        assertTrue(volumeModel.bars[2].valueText.endsWith("t"))

        val volumeItems = buildWeeklyVolumeItems(
            listOf(
                WeeklyMuscleVolume(0, "Pecs", actualSets = 12, targetSets = 12, targetLabel = "12-16"),
                WeeklyMuscleVolume(1, "Dos", actualSets = 6, targetSets = 12, targetLabel = "12-16"),
                WeeklyMuscleVolume(2, "Bras", actualSets = 0, targetSets = 0, targetLabel = "8-12")
            )
        )
        assertEquals(VolumeProgressTier.REACHED, volumeItems[0].tier)
        assertEquals(VolumeProgressTier.PARTIAL, volumeItems[1].tier)
        assertEquals(VolumeProgressTier.REACHED, volumeItems[2].tier)

        val emptyVolume = buildWeeklyVolumeItems(
            listOf(WeeklyMuscleVolume(3, "Mollets", actualSets = 0, targetSets = 6, targetLabel = "6-8"))
        )
        assertEquals(VolumeProgressTier.EMPTY, emptyVolume[0].tier)

        val log = WorkoutSessionLog("id", 0, 1_000L, "10/12/26", durationMin = 0, completedSets = 18, totalSets = 18, exercisesCount = 6, totalVolumeKg = 3200.0)
        assertEquals("PUSH", resolveWorkoutShortLabel(0))
        assertEquals("SÉANCE", resolveWorkoutShortLabel(99))
        assertTrue(formatSessionLogMeta(log, ignoreNonPositiveDuration = false).contains("0 min"))
        assertFalse(formatSessionLogMeta(log, ignoreNonPositiveDuration = true).contains("0 min"))

        val manyLogs = (1..10).map { log.copy(id = "id_$it") }
        assertEquals(8, selectDisplayedSessionLogs(manyLogs, showAll = false).size)
        assertEquals(10, selectDisplayedSessionLogs(manyLogs, showAll = true).size)

        assertEquals(100L, toggleSelectedEpochDay(null, 100L))
        assertNull(toggleSelectedEpochDay(100L, 100L))
        assertEquals(101L, toggleSelectedEpochDay(100L, 101L))
    }

    @Test
    fun timerAlertsBackupAndHealthConnectPresentationsCoverAllBranches() {
        val sdk35Ok = NotificationPermissionStatus(notificationsEnabled = true, sdkInt = 35)
        assertNull(buildTimerAlertPresentation(TimerAlertSettings(), sdk35Ok).summaryHint)
        assertTrue(buildTimerAlertPresentation(TimerAlertSettings(), sdk35Ok).liveBadgeOk)

        val noAlerts = buildTimerAlertPresentation(
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = false, doneNotificationEnabled = false),
            NotificationPermissionStatus(notificationsEnabled = false, sdkInt = 36, canPostPromoted = false)
        )
        assertTrue(noAlerts.summaryHint!!.contains("Aucune alerte"))
        assertTrue(noAlerts.showNotifPermissionCta)
        assertFalse(noAlerts.liveBadgeOk)
        assertTrue(noAlerts.liveBadgeText.contains("Now Bar à activer"))

        val silent = buildTimerAlertPresentation(
            TimerAlertSettings(soundEnabled = false, vibrationEnabled = false, doneNotificationEnabled = true),
            NotificationPermissionStatus(notificationsEnabled = true, sdkInt = 36, canPostPromoted = true)
        )
        assertTrue(silent.summaryHint!!.contains("Mode silencieux"))
        assertTrue(silent.liveBadgeOk)

        val noNotifs = buildTimerAlertPresentation(
            TimerAlertSettings(doneNotificationEnabled = false, liveNotificationEnabled = false),
            sdk35Ok
        )
        assertTrue(noNotifs.summaryHint!!.contains("Notifications coupées"))
        assertFalse(noNotifs.liveBadgeOk)

        val noLive = buildTimerAlertPresentation(
            TimerAlertSettings(liveNotificationEnabled = false),
            sdk35Ok
        )
        assertTrue(noLive.summaryHint!!.contains("Chrono en direct masqué"))

        val noDone = buildTimerAlertPresentation(
            TimerAlertSettings(doneNotificationEnabled = false),
            sdk35Ok
        )
        assertTrue(noDone.summaryHint!!.contains("Temps de repos terminé"))
    }

    @Test
    fun backupAndHealthConnectPresentationsCoverAllBranches() {
        val emptyBackup = buildBackupStatusPresentation(SystemUiState())
        assertEquals("Aucune modification enregistrée", emptyBackup.updatedLabel)
        assertEquals("Choisir dossier", emptyBackup.folderButtonLabel)
        assertFalse(emptyBackup.showTestButton)

        val configuredBackup = buildBackupStatusPresentation(
            SystemUiState(
                lastUpdatedAt = 1_700_000_000_000L,
                totalRecords = 12,
                totalHistoryEntries = 34,
                autoBackup = AutoBackupSettings(treeUri = "content://tree", folderLabel = "PPLU", lastSuccessAtMs = 0L)
            )
        )
        assertEquals("Changer dossier", configuredBackup.folderButtonLabel)
        assertTrue(configuredBackup.showTestButton)
        assertTrue(configuredBackup.autoBackupStatusText.contains("En attente"))

        val doneBackup = buildBackupStatusPresentation(
            SystemUiState(
                autoBackup = AutoBackupSettings(treeUri = "content://tree", folderLabel = "PPLU", lastSuccessAtMs = 1_700_000_000_000L)
            )
        )
        assertFalse(doneBackup.autoBackupStatusText.contains("En attente"))

        val hcUnavailable = buildHealthConnectPresentation(
            HealthConnectStatus(HealthConnectAvailability.UNAVAILABLE, false),
            HealthConnectSettings()
        )
        assertEquals(HealthConnectActionMode.NONE, hcUnavailable.actionMode)
        assertFalse(hcUnavailable.showWriteBadge)

        val hcUpdate = buildHealthConnectPresentation(
            HealthConnectStatus(HealthConnectAvailability.UPDATE_REQUIRED, false),
            HealthConnectSettings()
        )
        assertEquals(HealthConnectActionMode.INSTALL_OR_UPDATE, hcUpdate.actionMode)

        val hcConnect = buildHealthConnectPresentation(
            HealthConnectStatus(HealthConnectAvailability.AVAILABLE, false),
            HealthConnectSettings()
        )
        assertEquals(HealthConnectActionMode.CONNECT, hcConnect.actionMode)
        assertTrue(hcConnect.showWriteBadge)
        assertFalse(hcConnect.writeBadgeOk)

        val hcReady = buildHealthConnectPresentation(
            HealthConnectStatus(HealthConnectAvailability.AVAILABLE, true),
            HealthConnectSettings(lastExportAtMs = 1_700_000_000_000L)
        )
        assertEquals(HealthConnectActionMode.EXPORT_AND_SETTINGS, hcReady.actionMode)
        assertTrue(hcReady.showAutoExportToggle)
        assertNotNull(hcReady.lastExportLabel)
    }

    @Test
    fun prCardsFilteringProgramBadgesAndImportPreviewHelpersWork() {
        val bwRec = VariantPersonalRecord(
            exerciseId = "dips",
            workoutIdx = 0,
            exerciseOrigIdx = 2,
            variantIdx = 1,
            variantName = "Dips",
            muscle = "Pecs / Triceps",
            isPulley = false,
            pulleyRatio = null,
            isBodyweightMode = true,
            bestWeightKg = 0.0,
            bestReps = 15,
            bestEstimated1Rm = 0.0,
            bestWeightDate = "10/12/26",
            sessionsCount = 4
        )
        val bwModel = buildPersonalRecordCardUiModel(bwRec)
        assertEquals("PDC × 15 reps", bwModel.primaryRecord)
        assertEquals("Poids de corps", bwModel.secondaryRecord)
        assertEquals("V1", bwModel.variantBadge)
        assertNull(bwModel.pulleyBadge)
        assertTrue(bwModel.metaLine.contains("PR le 10/12/26"))

        val pulleyRec = bwRec.copy(
            workoutIdx = 1,
            variantIdx = 0,
            isPulley = true,
            pulleyRatio = 2,
            isBodyweightMode = false,
            bestWeightKg = 45.0,
            bestEstimated1Rm = 60.2,
            bestWeightDate = null
        )
        val pulleyModel = buildPersonalRecordCardUiModel(pulleyRec)
        assertEquals("45 kg", pulleyModel.primaryRecord)
        assertEquals("1RM ~60 kg", pulleyModel.secondaryRecord)
        assertNull(pulleyModel.variantBadge)
        assertEquals("2:1", pulleyModel.pulleyBadge)
        assertFalse(pulleyModel.metaLine.contains("PR le"))

        val summary = PersonalRecordsSummary(
            groups = listOf(
                WorkoutPersonalRecordsGroup(0, "PUSH", "Pecs / Épaules / Triceps", listOf(bwRec)),
                WorkoutPersonalRecordsGroup(1, "PULL", "Dos / Épaules / Biceps", listOf(pulleyRec))
            ),
            totalRecords = 2
        )
        assertEquals(2, resolveFilteredPrGroups(summary, null).second.size)
        assertEquals(1, resolveFilteredPrGroups(summary, 1).second.size)
        assertNull(resolveFilteredPrGroups(summary, 99).first)

        assertEquals("Actif • 4 j", formatProgramDaysBadge(4, isSelected = true))
        assertEquals("4 jours", formatProgramDaysBadge(4, isSelected = false))
        assertEquals("Non horodatée", formatImportPreviewDate(0L))
        assertTrue(formatImportPreviewDate(1_700_000_000_000L).isNotBlank())

        val noMig = ImportPreview(
            sourceVersion = 9,
            migratedFromV5 = false,
            updatedAt = 0L,
            recordCount = 0,
            activeRecordsCount = 0,
            totalHistoryEntries = 0,
            activeSessionsCount = 0,
            selectedVariantsCount = 0,
            activeProgram = TrainingProgram.PPL_U
        )
        val withMig = noMig.copy(sourceVersion = 5, migratedFromV5 = true)
        assertNull(formatImportMigrationBanner(noMig, 9))
        assertTrue(formatImportMigrationBanner(withMig, 9)!!.contains("v5 → v9"))
    }

    @Test
    fun validatePastedBackupTextCoversEmptyValidLegacyAndInvalidPayloads() {
        assertEquals(PasteJsonValidationState.Empty, validatePastedBackupText("   "))

        val validV9 = BackupMigrator.encodeToJson(BackupMigrator.createEmptySnapshot(), prettyPrint = false)
        val validResult = validatePastedBackupText(validV9)
        assertTrue(validResult is PasteJsonValidationState.Valid)
        val v9State = validResult as PasteJsonValidationState.Valid
        assertFalse(v9State.migratedFromLegacy)
        assertTrue(v9State.summaryText.contains("v9"))

        val legacyV5 = """{"version":5,"records":{}}"""
        val legacyResult = validatePastedBackupText(legacyV5)
        assertTrue(legacyResult is PasteJsonValidationState.Valid)
        assertTrue((legacyResult as PasteJsonValidationState.Valid).migratedFromLegacy)

        assertTrue(validatePastedBackupText("{not json") is PasteJsonValidationState.Invalid)
        assertTrue(validatePastedBackupText("""{"foo":"bar"}""") is PasteJsonValidationState.Invalid)
    }
}
