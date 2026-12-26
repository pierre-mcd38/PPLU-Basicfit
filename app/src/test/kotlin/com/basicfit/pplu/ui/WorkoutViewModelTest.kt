package com.basicfit.pplu.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.EffortFeeling
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import kotlinx.coroutines.flow.first
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerService
import com.basicfit.pplu.ui.components.UiSnackbarMessage
import com.basicfit.pplu.ui.workout.WorkoutViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutViewModelTest {

    @get:Rule
    val timeoutRule: TestRule = Timeout.seconds(30)

    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var collectScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var db: PpluDatabase
    private lateinit var repository: WorkoutRepository
    private lateinit var preferencesStore: UserPreferencesStore
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: WorkoutViewModel
    private val widgetRefreshCount = AtomicInteger(0)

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
        runBlocking { preferencesStore.clearAllForTest() }
        widgetRefreshCount.set(0)

        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            WorkoutViewModel.Factory(
                repository = repository,
                preferencesStore = preferencesStore,
                timerController = RestTimerController(context),
                onWidgetRefresh = { widgetRefreshCount.incrementAndGet() }
            )
        )[WorkoutViewModel::class.java]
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
    fun debouncedEditAndToggleSetDoneFlushAndUpdateState() {
        viewModel.selectWorkout(0)
        viewModel.exerciseEditor.updateSetMetric(0, 0, 0, 0, kg = "82.5", immediate = false)
        // Before 250ms debounce elapses, edit is pending
        assertEquals("", viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.kg.orEmpty())

        mainDispatcher.scheduler.advanceTimeBy(300L)
        mainDispatcher.scheduler.runCurrent()

        awaitCondition {
            viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.kg == "82.5"
        }

        // Immediate pending edit flushed before toggleSetDone
        viewModel.exerciseEditor.updateSetMetric(0, 0, 0, 0, reps = "9", immediate = false)
        viewModel.exerciseEditor.toggleSetDone(0, 0, 0, 0)

        awaitCondition {
            val set = viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)
            set?.reps == "9" && set.done
        }
    }

    @Test
    fun clearCurrentSetsUndoRestoresPreviousValues() {
        val messages = CopyOnWriteArrayList<UiSnackbarMessage>()
        val msgJob = collectScope.launch {
            viewModel.messages.collect { messages.add(it) }
        }
        try {
            viewModel.exerciseEditor.updateSetMetric(0, 0, 0, 0, kg = "75", immediate = true)
            viewModel.exerciseEditor.updateSetMetric(0, 0, 0, 0, reps = "8", immediate = true)
            awaitCondition {
                viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.kg == "75"
            }

            viewModel.exerciseEditor.clearCurrentSets(0, 0, 0)
            awaitCondition {
                val set = viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)
                (set == null || set.kg.isEmpty()) && messages.any { it.actionLabel == "Annuler" }
            }

            val undoAction = messages.last { it.actionLabel == "Annuler" }.onAction
            assertNotNull(undoAction)
            undoAction?.invoke()

            awaitCondition {
                val set = viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)
                set?.kg == "75" && set.reps == "8"
            }
        } finally {
            msgJob.cancel()
        }
    }

    @Test
    fun togglesOrderProgressionAndArchiveEmitExpectedRecap() = runBlocking {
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

        val recaps = CopyOnWriteArrayList<WorkoutSessionLog>()
        val recapJob = collectScope.launch {
            viewModel.archivedSessionRecap.collect { recaps.add(it) }
        }
        try {
            viewModel.toggleScreenMode()
            awaitCondition { viewModel.uiState.value.isScreenMode }
            viewModel.toggleKeepScreenOn()
            awaitCondition { viewModel.uiState.value.keepScreenOn }

            viewModel.setDeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1)
            awaitCondition {
                viewModel.uiState.value.deloadConfig.enabled &&
                    viewModel.uiState.value.deloadConfig.mode == DeloadMode.SETS_MINUS_1
            }

            // Reorder exercises in PUSH within same orderGroup (positions 1 and 2)
            viewModel.exerciseEditor.moveExercise(0, 1, +1)
            awaitCondition { viewModel.uiState.value.isCustomOrder }
            viewModel.exerciseEditor.resetOrder(0)
            awaitCondition { !viewModel.uiState.value.isCustomOrder }

            viewModel.exerciseEditor.applyProgressionTarget(0, 0, 0)
            awaitCondition {
                viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.kg?.isNotEmpty() == true
            }
            viewModel.exerciseEditor.toggleSetDone(0, 0, 0, 0)
            awaitCondition {
                viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.done == true
            }

            viewModel.archiveSession(0)
            awaitCondition { recaps.size == 1 }
            assertEquals(0, recaps[0].workoutIdx)
            assertTrue(recaps[0].isDeload)
            assertFalse(viewModel.resolveInitialTab() < 0)
        } finally {
            recapJob.cancel()
        }
    }

    @Test
    fun widgetRefreshTriggeredOnCheckUncheckEditVariantClearUndoDeloadAndArchive() {
        val messages = CopyOnWriteArrayList<UiSnackbarMessage>()
        val msgJob = collectScope.launch {
            viewModel.messages.collect { messages.add(it) }
        }
        try {
            var previousCount = widgetRefreshCount.get()

            // Edit metric
            viewModel.exerciseEditor.updateSetMetric(0, 0, 0, 0, kg = "80", immediate = true)
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            // Check set
            viewModel.exerciseEditor.toggleSetDone(0, 0, 0, 0)
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            // Uncheck set
            viewModel.exerciseEditor.toggleSetDone(0, 0, 0, 0)
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            // Change variant
            viewModel.exerciseEditor.setVariant(0, 0, 1)
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            // Switch back to variant 0, clear sets and undo
            viewModel.exerciseEditor.setVariant(0, 0, 0)
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            viewModel.exerciseEditor.clearCurrentSets(0, 0, 0)
            awaitCondition { widgetRefreshCount.get() > previousCount && messages.any { it.actionLabel == "Annuler" } }
            previousCount = widgetRefreshCount.get()

            messages.last { it.actionLabel == "Annuler" }.onAction?.invoke()
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            // Toggle deload
            viewModel.setDeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            // Archive session
            viewModel.exerciseEditor.toggleSetDone(0, 0, 0, 0)
            awaitCondition { widgetRefreshCount.get() > previousCount }
            previousCount = widgetRefreshCount.get()

            viewModel.archiveSession(0)
            awaitCondition { widgetRefreshCount.get() > previousCount }
        } finally {
            msgJob.cancel()
        }
    }

    @Test
    fun archiveSessionStopsRunningRestTimer() {
        RestTimerService.seedRunningStateForTest(90)
        assertTrue(RestTimerService.state.value.isRunning)

        val shadowApp = shadowOf(context as Application)
        shadowApp.clearStartedServices()

        val recaps = CopyOnWriteArrayList<WorkoutSessionLog>()
        val recapJob = collectScope.launch {
            viewModel.archivedSessionRecap.collect { recaps.add(it) }
        }
        try {
            viewModel.exerciseEditor.updateSetMetric(0, 0, 0, 0, kg = "80", reps = "8", immediate = true)
            awaitCondition {
                viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.kg == "80"
            }

            viewModel.archiveSession(0)
            awaitCondition { recaps.size == 1 }

            val stoppedIntent = shadowApp.nextStartedService
            assertEquals(RestTimerService.ACTION_STOP, stoppedIntent?.action)
        } finally {
            recapJob.cancel()
            RestTimerService.resetStateForTest()
        }
    }

    @Test
    fun deloadCompletionTracksActivationPreservesTimestampOnModeSwitchAndSuggestsSoftExit() = runBlocking {
        // 1. Activate Deload -> records activatedAtMs, not yet complete
        viewModel.setDeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        awaitCondition {
            viewModel.uiState.value.deloadConfig.enabled &&
                viewModel.uiState.value.deloadConfig.activatedAtMs != null
        }
        val initialActivatedAt = viewModel.uiState.value.deloadConfig.activatedAtMs
        assertFalse(viewModel.uiState.value.deloadCompletion.shouldSuggestExit)

        // 2. Switching mode preserves activatedAtMs
        viewModel.setDeloadConfig(enabled = true, mode = DeloadMode.SETS_MINUS_1)
        awaitCondition { viewModel.uiState.value.deloadConfig.mode == DeloadMode.SETS_MINUS_1 }
        assertEquals(initialActivatedAt, viewModel.uiState.value.deloadConfig.activatedAtMs)

        // 3. Simulate 4 archived Deload sessions since activation -> soft exit suggestion appears WITHOUT disabling Deload
        val oldActivationMs = System.currentTimeMillis() - 8L * 24L * 60L * 60L * 1000L
        preferencesStore.setDeloadConfig(enabled = false, mode = DeloadMode.LOAD_MINUS_15)
        preferencesStore.setDeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15, nowMs = oldActivationMs)
        awaitCondition {
            viewModel.uiState.value.deloadConfig.activatedAtMs == oldActivationMs &&
                viewModel.uiState.value.deloadCompletion.shouldSuggestExit
        }
        assertTrue(viewModel.uiState.value.deloadConfig.enabled)

        // 4. User taps "Terminer" -> disables Deload and clears activatedAtMs
        viewModel.setDeloadConfig(enabled = false, mode = DeloadMode.LOAD_MINUS_15)
        awaitCondition {
            !viewModel.uiState.value.deloadConfig.enabled &&
                viewModel.uiState.value.deloadConfig.activatedAtMs == null &&
                !viewModel.uiState.value.deloadCompletion.shouldSuggestExit
        }
    }

    @Test
    fun notificationPermissionRequestedOnlyWhenAtLeastOneNotificationTypeIsEnabled() = runBlocking {
        val requests = AtomicInteger(0)
        val reqJob = collectScope.launch {
            viewModel.requestNotificationPermission.collect { requests.incrementAndGet() }
        }
        try {
            // Default: both enabled -> emits permission request
            awaitCondition {
                viewModel.uiState.value.timerAlerts.doneNotificationEnabled &&
                    viewModel.uiState.value.timerAlerts.liveNotificationEnabled
            }
            viewModel.startRestTimer(60)
            awaitCondition { requests.get() == 1 }
            viewModel.stopRestTimer()

            // Only done notification disabled (live still enabled) -> still emits
            preferencesStore.setTimerDoneNotificationEnabled(false)
            awaitCondition { !viewModel.uiState.value.timerAlerts.doneNotificationEnabled }
            viewModel.startRestTimer(60)
            awaitCondition { requests.get() == 2 }
            viewModel.stopRestTimer()

            // Both disabled -> does NOT emit
            preferencesStore.setTimerLiveNotificationEnabled(false)
            awaitCondition {
                !viewModel.uiState.value.timerAlerts.doneNotificationEnabled &&
                    !viewModel.uiState.value.timerAlerts.liveNotificationEnabled
            }
            val before = requests.get()
            viewModel.startRestTimer(60)
            viewModel.toggleTimerPlayPause()
            viewModel.adjustRestTimer(15)
            mainDispatcher.scheduler.runCurrent()
            assertEquals(before, requests.get())
            viewModel.stopRestTimer()
        } finally {
            reqJob.cancel()
            RestTimerService.resetStateForTest()
        }
    }

    @Test
    fun switchingActiveProgramUpdatesWorkoutStateAndResolveInitialTab() = runBlocking {
        assertEquals(TrainingProgram.PPL_U, viewModel.uiState.value.activeProgram)
        assertEquals(0, viewModel.uiState.value.activeWorkoutIdx)

        preferencesStore.setActiveProgram(TrainingProgram.UL_UL)
        awaitCondition {
            viewModel.uiState.value.activeProgram == TrainingProgram.UL_UL &&
                viewModel.uiState.value.activeWorkoutIdx == 4
        }
        viewModel.selectWorkout(6)
        awaitCondition { viewModel.uiState.value.activeWorkoutIdx == 6 }
        assertEquals(0, viewModel.resolveInitialTab())

        preferencesStore.setActiveProgram(TrainingProgram.PPL_U)
        awaitCondition {
            viewModel.uiState.value.activeProgram == TrainingProgram.PPL_U &&
                viewModel.uiState.value.activeWorkoutIdx == 0
        }
    }

    @Test
    fun deloadCyclePersistsAndCountsSessionsAcrossPplUAndUlUlSwitch() = runBlocking {
        viewModel.setDeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
        awaitCondition {
            viewModel.uiState.value.deloadConfig.enabled &&
                viewModel.uiState.value.deloadConfig.activatedAtMs != null
        }
        val initialActivatedAt = viewModel.uiState.value.deloadConfig.activatedAtMs

        // Archive 2 Deload sessions in PPL+U (PUSH = 0, PULL = 1)
        viewModel.exerciseEditor.updateSetMetric(0, 0, 0, 0, kg = "70", reps = "8", immediate = true)
        awaitCondition {
            viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.kg == "70"
        }
        viewModel.archiveSession(0)
        awaitCondition { viewModel.uiState.value.deloadCompletion.deloadSessionsCount == 1 }

        viewModel.exerciseEditor.updateSetMetric(1, 0, 0, 0, kg = "60", reps = "10", immediate = true)
        awaitCondition {
            viewModel.uiState.value.snapshot.recordFor(1, 0, 0).currentSets.getOrNull(0)?.kg == "60"
        }
        viewModel.archiveSession(1)
        awaitCondition {
            viewModel.uiState.value.deloadCompletion.deloadSessionsCount == 2 &&
                !viewModel.uiState.value.deloadCompletion.shouldSuggestExit
        }

        // Switch active program PPL+U -> UL+UL mid-deload
        preferencesStore.setActiveProgram(TrainingProgram.UL_UL)
        awaitCondition {
            viewModel.uiState.value.activeProgram == TrainingProgram.UL_UL &&
                viewModel.uiState.value.deloadConfig.enabled &&
                viewModel.uiState.value.deloadConfig.activatedAtMs == initialActivatedAt &&
                viewModel.uiState.value.deloadCompletion.deloadSessionsCount == 2
        }

        // Archive 2 Deload sessions in UL+UL (UPPER A = 4, LOWER A = 5)
        viewModel.exerciseEditor.updateSetMetric(4, 0, 0, 0, kg = "70", reps = "8", immediate = true)
        awaitCondition {
            viewModel.uiState.value.snapshot.recordFor(4, 0, 0).currentSets.getOrNull(0)?.kg == "70"
        }
        viewModel.archiveSession(4)
        awaitCondition {
            viewModel.uiState.value.deloadCompletion.deloadSessionsCount == 3 &&
                !viewModel.uiState.value.deloadCompletion.shouldSuggestExit
        }

        viewModel.exerciseEditor.updateSetMetric(5, 0, 0, 0, kg = "90", reps = "8", immediate = true)
        awaitCondition {
            viewModel.uiState.value.snapshot.recordFor(5, 0, 0).currentSets.getOrNull(0)?.kg == "90"
        }
        viewModel.archiveSession(5)
        awaitCondition {
            val status = viewModel.uiState.value.deloadCompletion
            viewModel.uiState.value.deloadConfig.enabled &&
                viewModel.uiState.value.deloadConfig.activatedAtMs == initialActivatedAt &&
                status.deloadSessionsCount == 4 &&
                status.cycleSessionsThreshold == 4 &&
                status.shouldSuggestExit
        }
    }

    @Test
    fun workoutEditorActionsCoverPlateBarPrefillHistoryFeelingResetTimerAndEmptyArchive() = runBlocking {
        val messages = CopyOnWriteArrayList<UiSnackbarMessage>()
        val historyMessages = CopyOnWriteArrayList<UiSnackbarMessage>()
        val msgJob = collectScope.launch { viewModel.messages.collect { messages.add(it) } }
        val histJob = collectScope.launch { viewModel.historySheetMessages.collect { historyMessages.add(it) } }
        try {
            // Persist tab & empty archive warning
            viewModel.persistSelectedTab(2)
            awaitCondition { runBlocking { preferencesStore.lastTabIndex.first() } == 2 }
            assertEquals(0, viewModel.getArchivePreview(0).filledExercises)
            viewModel.archiveSession(0)
            awaitCondition { messages.any { it.message.contains("Saisissez au moins une série") } }

            // Plate bar weight preference
            viewModel.exerciseEditor.setPlateBarWeight(EquipmentBarCategory.BARBELL, 15.0)
            awaitCondition { viewModel.uiState.value.plateBarWeights[EquipmentBarCategory.BARBELL] == 15.0 }

            // Apply weight to open sets
            viewModel.exerciseEditor.applyWeightToOpenSets(0, 0, 0, "65")
            awaitCondition { viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)?.kg == "65" }

            // Feeling update
            viewModel.exerciseEditor.setCurrentFeeling(0, 0, 0, EffortFeeling.TARGET)
            awaitCondition { viewModel.uiState.value.snapshot.recordFor(0, 0, 0).currentFeeling == EffortFeeling.TARGET }

            // Prefill when no previous data exists
            viewModel.exerciseEditor.prefillFromLastSession(0, 1, 0)
            awaitCondition { messages.any { it.message.contains("Aucune séance précédente") } }

            // Reset session timer
            viewModel.resetSessionTimer(0)
            awaitCondition { messages.any { it.message.contains("Durée de séance réinitialisée") } }

            // Seed history on pulley exercise (0, 3, 0) with 1:1 then switch to 2:1
            val seedJson = """
                {
                  "version": 8,
                  "updatedAt": 1000,
                  "records": {
                    "0_3_0": {
                      "lastSets": [{"kg": "10", "reps": "12"}, {"kg": "10", "reps": "12"}, {"kg": "10", "reps": "12"}],
                      "lastDate": "01/12/26",
                      "pulleyRatio": 1,
                      "lastPulleyRatio": 1,
                      "history": [{"date": "01/12/26", "sets": [{"kg": "10", "reps": "12"}], "pulleyRatio": 1}]
                    }
                  }
                }
            """.trimIndent()
            repository.importPreparedBackup(BackupMigrator.parseAndPrepareImport(seedJson).getOrThrow(), ImportMode.REPLACE)
            awaitCondition { viewModel.uiState.value.snapshot.recordFor(0, 3, 0).history.size == 1 }

            viewModel.exerciseEditor.setPulleyRatio(0, 3, 0, 2)
            awaitCondition { viewModel.uiState.value.snapshot.recordFor(0, 3, 0).pulleyRatio == 2 }

            // Prefill converts 1:1 -> 2:1
            viewModel.exerciseEditor.prefillFromLastSession(0, 3, 0)
            awaitCondition {
                viewModel.uiState.value.snapshot.recordFor(0, 3, 0).currentSets.getOrNull(0)?.kg == "20" &&
                    messages.any { it.message.contains("converties") }
            }

            // Restore history entry converts 1:1 -> 2:1
            viewModel.exerciseEditor.restoreHistoryEntry(0, 3, 0, 0)
            awaitCondition { messages.any { it.message.contains("Séance du 01/12/26 copiée") } }

            // Delete history entry + Undo
            viewModel.exerciseEditor.deleteHistoryEntry(0, 3, 0, 0)
            awaitCondition {
                viewModel.uiState.value.snapshot.recordFor(0, 3, 0).history.isEmpty() &&
                    historyMessages.any { it.actionLabel == "Annuler" }
            }
            historyMessages.last { it.actionLabel == "Annuler" }.onAction?.invoke()
            awaitCondition { viewModel.uiState.value.snapshot.recordFor(0, 3, 0).history.size == 1 }

            // Complete all sets then try applyWeightToOpenSets & applyProgressionTarget -> no-op feedback
            for (i in 0 until 3) {
                viewModel.exerciseEditor.toggleSetDone(0, 3, 0, i)
            }
            awaitCondition {
                viewModel.uiState.value.snapshot.recordFor(0, 3, 0).currentSets.take(3).all { it.done }
            }
            viewModel.exerciseEditor.applyWeightToOpenSets(0, 3, 0, "30")
            awaitCondition { messages.any { it.message.contains("déjà validées") } }
            viewModel.exerciseEditor.applyProgressionTarget(0, 3, 0)
            awaitCondition { messages.any { it.message.contains("objectif indisponible") } }

            // Leave a pending debounced edit to exercise flushOnCleared in tearDown
            viewModel.exerciseEditor.updateNote(0, 3, 0, "Note pending")
        } finally {
            msgJob.cancel()
            histJob.cancel()
        }
    }

    @Test
    fun onboardingCompletedPreferenceDefaultsFalseAndSurvivesWorkoutReset() = runBlocking {
        assertFalse(preferencesStore.onboardingCompleted.first())
        preferencesStore.setOnboardingCompleted(true)
        assertTrue(preferencesStore.onboardingCompleted.first())
        preferencesStore.resetWorkoutPreferences()
        assertTrue(preferencesStore.onboardingCompleted.first())
    }
}
