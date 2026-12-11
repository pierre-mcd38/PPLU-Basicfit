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
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.WorkoutSessionLog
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

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutViewModelTest {

    @get:Rule
    val timeoutRule: TestRule = Timeout.seconds(15)

    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var collectScope: CoroutineScope
    private lateinit var context: Context
    private lateinit var db: PpluDatabase
    private lateinit var repository: WorkoutRepository
    private lateinit var preferencesStore: UserPreferencesStore
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var viewModel: WorkoutViewModel
    private var widgetRefreshCount = 0

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        collectScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, PpluDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db.ppluDao())
        preferencesStore = UserPreferencesStore(context)
        runBlocking { preferencesStore.resetWorkoutPreferences() }
        widgetRefreshCount = 0

        viewModelStore = ViewModelStore()
        viewModel = ViewModelProvider(
            viewModelStore,
            WorkoutViewModel.Factory(
                repository = repository,
                preferencesStore = preferencesStore,
                timerController = RestTimerController(context),
                onWidgetRefresh = { widgetRefreshCount++ }
            )
        )[WorkoutViewModel::class.java]
        collectScope.launch { viewModel.uiState.collect() }
    }

    @After
    fun tearDown() {
        collectScope.cancel()
        viewModelStore.clear()
        runBlocking { preferencesStore.resetWorkoutPreferences() }
        db.close()
        Dispatchers.resetMain()
    }

    private fun awaitCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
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
        viewModel.updateSetMetric(0, 0, 0, 0, kg = "82.5", immediate = false)
        // Before 250ms debounce elapses, edit is pending
        assertEquals("", viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)?.kg.orEmpty())

        mainDispatcher.scheduler.advanceTimeBy(300L)
        mainDispatcher.scheduler.runCurrent()

        awaitCondition {
            viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)?.kg == "82.5"
        }

        // Immediate pending edit flushed before toggleSetDone
        viewModel.updateSetMetric(0, 0, 0, 0, reps = "9", immediate = false)
        viewModel.toggleSetDone(0, 0, 0, 0)

        awaitCondition {
            val set = viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)
            set?.reps == "9" && set.done
        }
    }

    @Test
    fun clearCurrentSetsUndoRestoresPreviousValues() {
        val messages = mutableListOf<UiSnackbarMessage>()
        val msgJob = collectScope.launch {
            viewModel.messages.collect { messages.add(it) }
        }
        try {
            viewModel.updateSetMetric(0, 0, 0, 0, kg = "75", immediate = true)
            viewModel.updateSetMetric(0, 0, 0, 0, reps = "8", immediate = true)
            awaitCondition {
                viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)?.kg == "75"
            }

            viewModel.clearCurrentSets(0, 0, 0)
            awaitCondition {
                val set = viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)
                set != null && set.kg.isEmpty() && messages.any { it.actionLabel == "Annuler" }
            }

            val undoAction = messages.last { it.actionLabel == "Annuler" }.onAction
            assertNotNull(undoAction)
            undoAction?.invoke()

            awaitCondition {
                val set = viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)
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

        val recaps = mutableListOf<WorkoutSessionLog>()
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
            viewModel.moveExercise(0, 1, +1)
            awaitCondition { viewModel.uiState.value.isCustomOrder }
            viewModel.resetOrder(0)
            awaitCondition { !viewModel.uiState.value.isCustomOrder }

            viewModel.applyProgressionTarget(0, 0, 0)
            awaitCondition {
                viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)?.kg?.isNotEmpty() == true
            }
            viewModel.toggleSetDone(0, 0, 0, 0)
            awaitCondition {
                viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)?.done == true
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
        val messages = mutableListOf<UiSnackbarMessage>()
        val msgJob = collectScope.launch {
            viewModel.messages.collect { messages.add(it) }
        }
        try {
            var previousCount = widgetRefreshCount

            // Edit metric
            viewModel.updateSetMetric(0, 0, 0, 0, kg = "80", immediate = true)
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            // Check set
            viewModel.toggleSetDone(0, 0, 0, 0)
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            // Uncheck set
            viewModel.toggleSetDone(0, 0, 0, 0)
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            // Change variant
            viewModel.setVariant(0, 0, 1)
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            // Switch back to variant 0, clear sets and undo
            viewModel.setVariant(0, 0, 0)
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            viewModel.clearCurrentSets(0, 0, 0)
            awaitCondition { widgetRefreshCount > previousCount && messages.any { it.actionLabel == "Annuler" } }
            previousCount = widgetRefreshCount

            messages.last { it.actionLabel == "Annuler" }.onAction?.invoke()
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            // Toggle deload
            viewModel.setDeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            // Archive session
            viewModel.toggleSetDone(0, 0, 0, 0)
            awaitCondition { widgetRefreshCount > previousCount }
            previousCount = widgetRefreshCount

            viewModel.archiveSession(0)
            awaitCondition { widgetRefreshCount > previousCount }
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

        val recaps = mutableListOf<WorkoutSessionLog>()
        val recapJob = collectScope.launch {
            viewModel.archivedSessionRecap.collect { recaps.add(it) }
        }
        try {
            viewModel.updateSetMetric(0, 0, 0, 0, kg = "80", reps = "8", immediate = true)
            awaitCondition {
                viewModel.uiState.value.snapshot.records["0_0_0"]?.currentSets?.get(0)?.kg == "80"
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
}
