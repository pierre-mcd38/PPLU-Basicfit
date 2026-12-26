package com.basicfit.pplu.ui

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerService
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import com.basicfit.pplu.ui.system.SystemViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemViewModelTest {

    @get:Rule
    val timeoutRule: TestRule = Timeout.seconds(30)

    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var collectScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var db: PpluDatabase
    private lateinit var repository: WorkoutRepository
    private lateinit var preferencesStore: UserPreferencesStore
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: SystemViewModel
    private val widgetRefreshCount = AtomicInteger(0)
    private val syncedShortcutsPrograms = CopyOnWriteArrayList<TrainingProgram>()

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        collectScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PpluDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db)
        preferencesStore = UserPreferencesStore(context)
        runBlocking {
            (context.applicationContext as? PpluApplication)?.awaitStartupSyncForTest()
            preferencesStore.clearAllForTest()
        }
        widgetRefreshCount.set(0)
        syncedShortcutsPrograms.clear()

        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            SystemViewModel.Factory(
                repository = repository,
                preferencesStore = preferencesStore,
                timerController = RestTimerController(context),
                onWidgetRefresh = { widgetRefreshCount.incrementAndGet() },
                onShortcutsSync = { syncedShortcutsPrograms.add(it) }
            )
        )[SystemViewModel::class.java]
        collectScope.launch { viewModel.uiState.collect() }
    }

    @After
    fun tearDown() {
        collectScope.cancel()
        viewModelStore.clear()
        runBlocking { preferencesStore.clearAllForTest() }
        db.close()
        Dispatchers.resetMain()
    }

    private fun awaitCondition(timeoutMs: Long = 10_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            mainDispatcher.scheduler.runCurrent()
            if (predicate()) return
            Thread.sleep(20)
        }
        mainDispatcher.scheduler.runCurrent()
        assertTrue("Condition non atteinte dans le délai imparti", predicate())
    }

    @Test
    fun prepareAndConfirmImportHandlesValidAndInvalidJson() {
        val messages = CopyOnWriteArrayList<UiSnackbarMessage>()
        val msgJob = collectScope.launch {
            viewModel.messages.collect { messages.add(it) }
        }
        try {
            viewModel.prepareImportFromRawText("{invalid json")
            assertNull(viewModel.uiState.value.pendingImport)
            assertTrue(messages.isNotEmpty())

            val validJson = """
                {
                  "version": 7,
                  "updatedAt": 5000,
                  "records": {
                    "0_0_0": {
                      "lastSets": [{"kg": "80", "reps": "8"}],
                      "lastDate": "10/12/26",
                      "history": [{"date": "10/12/26", "sets": [{"kg": "80", "reps": "8"}]}]
                    }
                  },
                  "sessionLogs": [
                    {
                      "id": "0_5000",
                      "workoutIdx": 0,
                      "completedAtMs": 5000,
                      "dateLabel": "10/12/26",
                      "durationMin": 42,
                      "completedSets": 18,
                      "totalSets": 18,
                      "exercisesCount": 6,
                      "totalVolumeKg": 5000.0,
                      "prCount": 1
                    }
                  ]
                }
            """.trimIndent()

            viewModel.prepareImportFromRawText(validJson)
            awaitCondition { viewModel.uiState.value.pendingImport != null }

            viewModel.confirmPendingImport(ImportMode.REPLACE)
            awaitCondition {
                val state = viewModel.uiState.value
                state.pendingImport == null &&
                    state.totalRecords == 1 &&
                    state.totalHistoryEntries == 1 &&
                    state.personalRecords.totalRecords == 1 &&
                    state.analytics.recentLogs.size == 1 &&
                    widgetRefreshCount.get() == 1
            }
            val importedState = viewModel.uiState.value
            val importedLog = importedState.analytics.recentLogs.single()
            val sessionDetail = WorkoutAnalyticsEngine.buildSessionDetail(
                importedState.snapshot,
                importedLog
            )
            assertEquals(1, sessionDetail.exercises.size)
            assertEquals(1, widgetRefreshCount.get())
        } finally {
            msgJob.cancel()
        }
    }

    @Test
    fun deleteSessionLogSupportsUndoAndPreferencesUpdate() {
        val validJson = """
            {
              "version": 7,
              "updatedAt": 5000,
              "records": {},
              "sessionLogs": [
                {
                  "id": "0_5000",
                  "workoutIdx": 0,
                  "completedAtMs": 5000,
                  "dateLabel": "10/12/26",
                  "durationMin": 40,
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 4200.0,
                  "prCount": 0
                }
              ]
            }
        """.trimIndent()
        viewModel.prepareImportFromRawText(validJson)
        awaitCondition { viewModel.uiState.value.pendingImport != null }
        viewModel.confirmPendingImport(ImportMode.REPLACE)
        awaitCondition { viewModel.uiState.value.analytics.recentLogs.size == 1 }

        val messages = CopyOnWriteArrayList<UiSnackbarMessage>()
        val msgJob = collectScope.launch {
            viewModel.messages.collect { messages.add(it) }
        }
        try {
            val targetLog = viewModel.uiState.value.analytics.recentLogs.single()
            viewModel.deleteSessionLog(targetLog)
            awaitCondition {
                viewModel.uiState.value.analytics.recentLogs.isEmpty() &&
                    messages.any { it.actionLabel == "Annuler" }
            }

            messages.last { it.actionLabel == "Annuler" }.onAction?.invoke()
            awaitCondition { viewModel.uiState.value.analytics.recentLogs.size == 1 }
        } finally {
            msgJob.cancel()
        }
    }

    @Test
    fun resetAllWorkoutDataClearsRoomAndWorkoutPrefsButPreservesAutoBackupAndHealthConnect() = runBlocking {
        val validJson = """
            {
              "version": 7,
              "updatedAt": 8000,
              "records": {
                "0_0_0": {
                  "currentSets": [{"kg": "90", "reps": "8", "done": true}],
                  "lastSets": [{"kg": "87.5", "reps": "8"}],
                  "lastDate": "10/12/26",
                  "history": [{"date": "10/12/26", "sets": [{"kg": "87.5", "reps": "8"}]}]
                }
              },
              "sessionLogs": [
                {
                  "id": "0_8000",
                  "workoutIdx": 0,
                  "completedAtMs": 8000,
                  "dateLabel": "10/12/26",
                  "durationMin": 45,
                  "completedSets": 18,
                  "totalSets": 18,
                  "exercisesCount": 6,
                  "totalVolumeKg": 6500.0,
                  "prCount": 1
                }
              ]
            }
        """.trimIndent()
        viewModel.prepareImportFromRawText(validJson)
        awaitCondition { viewModel.uiState.value.pendingImport != null }
        viewModel.confirmPendingImport(ImportMode.REPLACE)

        viewModel.setKeepScreenOn(true)
        viewModel.setDeloadConfig(true, DeloadMode.SETS_MINUS_1)
        preferencesStore.setLastTabIndex(2)
        preferencesStore.setPlateBarWeight(EquipmentBarCategory.BARBELL, 15.0)
        preferencesStore.setAutoBackupFolder("content://tree/pplu-backup", "Documents/PPLU")
        preferencesStore.setHealthConnectAutoExportEnabled(true)

        awaitCondition {
            viewModel.uiState.value.totalRecords == 1 &&
                viewModel.uiState.value.keepScreenOn &&
                viewModel.uiState.value.deloadConfig.enabled &&
                viewModel.uiState.value.autoBackup.enabled &&
                viewModel.uiState.value.healthConnectSettings.autoExportEnabled
        }

        val refreshesBefore = widgetRefreshCount.get()
        viewModel.resetAllWorkoutData()

        awaitCondition {
            val s = viewModel.uiState.value
            s.totalRecords == 0 &&
                s.totalHistoryEntries == 0 &&
                s.personalRecords.totalRecords == 0 &&
                s.analytics.recentLogs.isEmpty() &&
                !s.keepScreenOn &&
                !s.deloadConfig.enabled &&
                s.deloadConfig.mode == DeloadMode.LOAD_MINUS_15 &&
                widgetRefreshCount.get() > refreshesBefore
        }

        val finalSnap = repository.getSnapshot()
        assertTrue(finalSnap.exercisePerformances.isEmpty())
        assertTrue(finalSnap.sessionDrafts.isEmpty())
        assertTrue(finalSnap.sessionLogs.isEmpty())
        assertEquals(0L, finalSnap.updatedAt)

        assertEquals(0, preferencesStore.lastTabIndex.first())
        assertEquals(
            EquipmentBarCategory.BARBELL.defaultBarKg,
            preferencesStore.plateBarWeights.first()[EquipmentBarCategory.BARBELL] ?: 0.0,
            0.01
        )

        val autoBackup = preferencesStore.autoBackupSettings.first()
        assertTrue(autoBackup.enabled)
        assertEquals("content://tree/pplu-backup", autoBackup.treeUri)
        assertEquals("Documents/PPLU", autoBackup.folderLabel)
        assertTrue(preferencesStore.healthConnectSettings.first().autoExportEnabled)
        assertFalse(widgetRefreshCount.get() <= refreshesBefore)
        assertEquals(TrainingProgram.PPL_U, syncedShortcutsPrograms.lastOrNull())
    }

    @Test
    fun setDeloadConfigTriggersWidgetRefresh() {
        val before = widgetRefreshCount.get()
        viewModel.setDeloadConfig(true, DeloadMode.LOAD_MINUS_15)
        awaitCondition {
            viewModel.uiState.value.deloadConfig.enabled && widgetRefreshCount.get() > before
        }
    }

    @Test
    fun timerAlertSettingsUpdateStateDataStoreAndServiceMirrorIndependently() {
        val initial = viewModel.uiState.value.timerAlerts
        assertTrue(initial.soundEnabled)
        assertTrue(initial.vibrationEnabled)
        assertFalse(initial.preAlertEnabled)
        assertTrue(initial.doneNotificationEnabled)
        assertTrue(initial.liveNotificationEnabled)

        viewModel.setTimerSoundEnabled(false)
        awaitCondition { !viewModel.uiState.value.timerAlerts.soundEnabled }
        assertTrue(viewModel.uiState.value.timerAlerts.vibrationEnabled)
        assertFalse(RestTimerService.readAlertSettings(context).soundEnabled)
        assertTrue(RestTimerService.readAlertSettings(context).vibrationEnabled)

        viewModel.setTimerVibrationEnabled(false)
        awaitCondition { !viewModel.uiState.value.timerAlerts.vibrationEnabled }
        assertFalse(RestTimerService.readAlertSettings(context).soundEnabled)
        assertFalse(RestTimerService.readAlertSettings(context).vibrationEnabled)

        viewModel.setTimerPreAlertEnabled(true)
        awaitCondition { viewModel.uiState.value.timerAlerts.preAlertEnabled }
        assertTrue(RestTimerService.readAlertSettings(context).preAlertEnabled)

        viewModel.setTimerSoundEnabled(true)
        awaitCondition { viewModel.uiState.value.timerAlerts.soundEnabled }
        assertTrue(RestTimerService.readAlertSettings(context).soundEnabled)
        assertFalse(RestTimerService.readAlertSettings(context).vibrationEnabled)

        // Seed lingering done & ongoing notifications and verify disabling each clears immediately
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val dummyNotif = NotificationCompat.Builder(context, RestTimerService.CHANNEL_DONE_SILENT)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Test")
            .build()
        nm.notify(RestTimerService.DONE_NOTIF_ID, dummyNotif)
        nm.notify(RestTimerService.ONGOING_NOTIF_ID, dummyNotif)

        viewModel.setTimerDoneNotificationEnabled(false)
        awaitCondition {
            !viewModel.uiState.value.timerAlerts.doneNotificationEnabled &&
                org.robolectric.Shadows.shadowOf(nm).getNotification(RestTimerService.DONE_NOTIF_ID) == null
        }
        assertFalse(RestTimerService.readAlertSettings(context).doneNotificationEnabled)
        assertTrue(RestTimerService.readAlertSettings(context).liveNotificationEnabled)
        assertNull(org.robolectric.Shadows.shadowOf(nm).getNotification(RestTimerService.DONE_NOTIF_ID))

        viewModel.setTimerLiveNotificationEnabled(false)
        awaitCondition {
            !viewModel.uiState.value.timerAlerts.liveNotificationEnabled &&
                org.robolectric.Shadows.shadowOf(nm).getNotification(RestTimerService.ONGOING_NOTIF_ID) == null
        }
        assertFalse(RestTimerService.readAlertSettings(context).doneNotificationEnabled)
        assertFalse(RestTimerService.readAlertSettings(context).liveNotificationEnabled)
        assertNull(org.robolectric.Shadows.shadowOf(nm).getNotification(RestTimerService.ONGOING_NOTIF_ID))

        viewModel.setTimerDoneNotificationEnabled(true)
        awaitCondition { viewModel.uiState.value.timerAlerts.doneNotificationEnabled }
        assertTrue(RestTimerService.readAlertSettings(context).doneNotificationEnabled)
        assertFalse(RestTimerService.readAlertSettings(context).liveNotificationEnabled)
    }

    @Test
    fun setActiveProgramPersistsRefreshesWidgetsAndImportRestoresProgram() = runBlocking {
        assertEquals(TrainingProgram.PPL_U, viewModel.uiState.value.activeProgram)
        val beforeRefresh = widgetRefreshCount.get()

        viewModel.setActiveProgram(TrainingProgram.UL_UL)
        awaitCondition {
            viewModel.uiState.value.activeProgram == TrainingProgram.UL_UL &&
                widgetRefreshCount.get() > beforeRefresh
        }
        assertEquals(TrainingProgram.UL_UL, preferencesStore.activeProgram.first())
        assertEquals(75, viewModel.uiState.value.analytics.weeklyVolume.sumOf { it.targetSets })
        assertEquals(listOf(TrainingProgram.UL_UL), syncedShortcutsPrograms)

        // Import REPLACE with explicit ppl_u switches active program back
        val legacyBackup = """
            {
              "version": 8,
              "updatedAt": 9000,
              "records": {}
            }
        """.trimIndent()
        viewModel.prepareImportFromRawText(legacyBackup)
        awaitCondition { viewModel.uiState.value.pendingImport != null }
        viewModel.confirmPendingImport(ImportMode.REPLACE)
        awaitCondition { viewModel.uiState.value.activeProgram == TrainingProgram.PPL_U }
        assertEquals(TrainingProgram.PPL_U, preferencesStore.activeProgram.first())
        assertEquals(listOf(TrainingProgram.UL_UL, TrainingProgram.PPL_U), syncedShortcutsPrograms)
    }

    @Test
    fun programSwitchPreservesStreakLogsAverageDurationTonnageAndConsolidatedPrs() = runBlocking {
        val raw = BackupMigrator.encodeToJson(buildMixedProgramSnapshot(System.currentTimeMillis()))
        viewModel.prepareImportFromRawText(raw)
        awaitCondition { viewModel.uiState.value.pendingImport != null }
        viewModel.confirmPendingImport(ImportMode.REPLACE)
        awaitCondition {
            viewModel.uiState.value.analytics.recentLogs.size == 2 &&
                viewModel.uiState.value.personalRecords.totalRecords == 2
        }

        val ppluState = viewModel.uiState.value
        assertEquals(TrainingProgram.PPL_U, ppluState.activeProgram)
        assertEquals(78, ppluState.analytics.weeklyVolume.sumOf { it.targetSets })
        assertEquals(45, ppluState.analytics.averageDurationMin)
        assertEquals(2, ppluState.analytics.streakWeeks)

        // Switch PPL+U -> UL+UL
        viewModel.setActiveProgram(TrainingProgram.UL_UL)
        awaitCondition { viewModel.uiState.value.activeProgram == TrainingProgram.UL_UL }
        val ululState = viewModel.uiState.value
        assertEquals(75, ululState.analytics.weeklyVolume.sumOf { it.targetSets })
        assertEquals(ppluState.analytics.streakWeeks, ululState.analytics.streakWeeks)
        assertEquals(ppluState.analytics.sessionsThisWeek, ululState.analytics.sessionsThisWeek)
        assertEquals(ppluState.analytics.volume7DaysKg, ululState.analytics.volume7DaysKg, 0.01)
        assertEquals(ppluState.analytics.averageDurationMin, ululState.analytics.averageDurationMin)
        assertEquals(ppluState.analytics.recentLogs, ululState.analytics.recentLogs)
        assertEquals(2, ululState.personalRecords.totalRecords)

        // Switch back UL+UL -> PPL+U
        viewModel.setActiveProgram(TrainingProgram.PPL_U)
        awaitCondition { viewModel.uiState.value.activeProgram == TrainingProgram.PPL_U }
        val backState = viewModel.uiState.value
        assertEquals(ppluState.analytics.streakWeeks, backState.analytics.streakWeeks)
        assertEquals(2, backState.personalRecords.totalRecords)
        assertEquals(78, backState.analytics.weeklyVolume.sumOf { it.targetSets })
    }

    private fun buildMixedProgramSnapshot(now: Long) = BackupMigrator.createEmptySnapshot().copy(
        updatedAt = now,
        exercisePerformances = mapOf(
            "chest_press_machine" to ExercisePerformance(
                lastSets = listOf(ArchivedSetEntry("90", "8")),
                lastDate = "20/12/26",
                note = "Siège 2",
                history = listOf(
                    HistoryEntry(date = "20/12/26", sets = listOf(ArchivedSetEntry("90", "8")), workoutIdx = 4),
                    HistoryEntry(date = "13/12/26", sets = listOf(ArchivedSetEntry("85", "8")), workoutIdx = 0)
                )
            ),
            "pec_deck" to ExercisePerformance(
                lastSets = listOf(ArchivedSetEntry("50", "12")),
                lastDate = "13/12/26",
                history = listOf(
                    HistoryEntry(date = "13/12/26", sets = listOf(ArchivedSetEntry("50", "12")), workoutIdx = 3)
                )
            )
        ),
        sessionLogs = listOf(
            WorkoutSessionLog(
                id = "4_now",
                workoutIdx = 4,
                completedAtMs = now - 3_600_000L,
                dateLabel = "20/12/26",
                durationMin = 50,
                completedSets = 21,
                totalSets = 21,
                exercisesCount = 7,
                totalVolumeKg = 5000.0,
                setsByVolumeGroup = mapOf(0 to 6, 1 to 6)
            ),
            WorkoutSessionLog(
                id = "0_prev",
                workoutIdx = 0,
                completedAtMs = now - 7L * 24L * 60L * 60L * 1000L,
                dateLabel = "13/12/26",
                durationMin = 40,
                completedSets = 18,
                totalSets = 18,
                exercisesCount = 6,
                totalVolumeKg = 4000.0,
                setsByVolumeGroup = mapOf(0 to 6, 2 to 6)
            )
        )
    )

    @Test
    fun systemActionsCoverDismissSafeMergeNoOpProgramBackupExportImportAndStatus() = runBlocking {
        val messages = CopyOnWriteArrayList<UiSnackbarMessage>()
        val msgJob = collectScope.launch { viewModel.messages.collect { messages.add(it) } }
        try {
            viewModel.refreshNotificationStatus(context)
            assertEquals(35, viewModel.uiState.value.notifStatus.sdkInt)
            viewModel.refreshHealthConnectStatus()
            viewModel.exportLatestSessionToHealthConnect() // no manager -> no-op
            viewModel.setHealthConnectAutoExportEnabled(true)
            awaitCondition { viewModel.uiState.value.healthConnectSettings.autoExportEnabled }
            viewModel.onHealthConnectPermissionsResult(emptySet())
            awaitCondition { messages.any { it.message.contains("refusée") } }

            // No-op when selecting already active program
            viewModel.setActiveProgram(TrainingProgram.PPL_U)
            mainDispatcher.scheduler.runCurrent()
            assertTrue(syncedShortcutsPrograms.isEmpty())

            // Confirm import with no pending import -> no-op
            viewModel.confirmPendingImport(ImportMode.REPLACE)

            // Prepare & dismiss import
            val json = """{"version": 9, "updatedAt": 2000, "exercisePerformances": {}, "sessionDrafts": {}}"""
            viewModel.prepareImportFromRawText(json)
            awaitCondition { viewModel.uiState.value.pendingImport != null }
            viewModel.dismissPendingImport()
            assertNull(viewModel.uiState.value.pendingImport)

            // Prepare & confirm SAFE_MERGE
            viewModel.prepareImportFromRawText(json)
            awaitCondition { viewModel.uiState.value.pendingImport != null }
            viewModel.confirmPendingImport(ImportMode.SAFE_MERGE)
            awaitCondition {
                viewModel.uiState.value.pendingImport == null &&
                    messages.any { it.message.contains("fusionnée") }
            }

            // Export & import via temp file URI
            val tempFile = java.io.File(context.cacheDir, "sysvm_roundtrip.json")
            val uri = android.net.Uri.fromFile(tempFile)
            val exportOk = AtomicInteger(0)
            viewModel.exportJsonToUri(context, uri) { exportOk.incrementAndGet() }
            awaitCondition { exportOk.get() == 1 }
            assertTrue(tempFile.exists())

            viewModel.prepareImportFromUri(context, uri)
            awaitCondition { viewModel.uiState.value.pendingImport != null }
            viewModel.dismissPendingImport()
            tempFile.delete()

            // Failing import URI
            val missingUri = android.net.Uri.fromFile(java.io.File(context.cacheDir, "does_not_exist.json"))
            viewModel.prepareImportFromUri(context, missingUri)
            awaitCondition { messages.any { it.message.contains("Impossible de lire") } }

            // Auto backup toggles
            viewModel.setAutoBackupEnabled(false)
            awaitCondition { messages.any { it.message.contains("mise en pause") } }
            viewModel.setAutoBackupEnabled(true)
            awaitCondition { messages.any { it.message.contains("activée après chaque séance") } }
            viewModel.triggerAutoBackupNow()
        } finally {
            msgJob.cancel()
        }
    }
}
