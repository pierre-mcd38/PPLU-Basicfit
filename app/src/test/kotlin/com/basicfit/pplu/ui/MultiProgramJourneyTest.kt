package com.basicfit.pplu.ui

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.logic.ProgressionEngine
import com.basicfit.pplu.domain.model.ArchivedSetEntry
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.HistoryEntry
import com.basicfit.pplu.domain.model.ImportMode
import com.basicfit.pplu.domain.model.ProgressionAdvice
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.ui.system.SystemViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.rules.Timeout
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MultiProgramJourneyTest {

    @get:Rule
    val timeoutRule: TestRule = Timeout.seconds(30)

    private val mainDispatcher = UnconfinedTestDispatcher()
    private val zone = ZoneId.systemDefault()
    private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yy")

    private lateinit var collectScope: CoroutineScope
    private lateinit var db: PpluDatabase
    private lateinit var repository: WorkoutRepository
    private lateinit var preferencesStore: UserPreferencesStore
    private lateinit var viewModelStore: ViewModelStore
    private lateinit var workoutVm: WorkoutViewModel
    private lateinit var systemVm: SystemViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        collectScope = CoroutineScope(SupervisorJob() + mainDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PpluDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorkoutRepository(db)
        preferencesStore = UserPreferencesStore(context)
        runBlocking {
            (context.applicationContext as? PpluApplication)?.awaitStartupSyncForTest()
            preferencesStore.clearAllForTest()
        }

        val timerController = RestTimerController(context)
        viewModelStore = ViewModelStore()
        workoutVm = ViewModelProvider(
            viewModelStore,
            WorkoutViewModel.Factory(
                repository = repository,
                preferencesStore = preferencesStore,
                timerController = timerController
            )
        )[WorkoutViewModel::class.java]
        systemVm = ViewModelProvider(
            viewModelStore,
            SystemViewModel.Factory(
                repository = repository,
                preferencesStore = preferencesStore,
                timerController = timerController
            )
        )[SystemViewModel::class.java]

        collectScope.launch { workoutVm.uiState.collect() }
        collectScope.launch { systemVm.uiState.collect() }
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

    private fun fillAndCompleteSets(
        workoutIdx: Int,
        origIdx: Int,
        variantIdx: Int,
        kg: String,
        reps: String,
        setsCount: Int = 3
    ) {
        for (setIdx in 0 until setsCount) {
            workoutVm.exerciseEditor.updateSetMetric(workoutIdx, origIdx, variantIdx, setIdx, kg = kg, immediate = true)
            workoutVm.exerciseEditor.updateSetMetric(workoutIdx, origIdx, variantIdx, setIdx, reps = reps, immediate = true)
            workoutVm.exerciseEditor.toggleSetDone(workoutIdx, origIdx, variantIdx, setIdx)
        }
        awaitCondition {
            val cur = workoutVm.uiState.value.snapshot.recordFor(workoutIdx, origIdx, variantIdx).currentSets
            cur.size >= setsCount && (0 until setsCount).all { idx ->
                cur[idx].kg == kg && cur[idx].reps == reps && cur[idx].done
            }
        }
    }

    private fun updateNoteAndAwait(workoutIdx: Int, origIdx: Int, variantIdx: Int, note: String) {
        workoutVm.exerciseEditor.updateNote(workoutIdx, origIdx, variantIdx, note)
        mainDispatcher.scheduler.advanceTimeBy(300L)
        mainDispatcher.scheduler.runCurrent()
        awaitCondition {
            workoutVm.uiState.value.snapshot.recordFor(workoutIdx, origIdx, variantIdx).note == note
        }
    }

    private fun archiveAndAwaitRecap(
        workoutIdx: Int,
        recaps: CopyOnWriteArrayList<WorkoutSessionLog>
    ): WorkoutSessionLog {
        val expectedSize = recaps.size + 1
        workoutVm.archiveSession(workoutIdx)
        awaitCondition { recaps.size == expectedSize }
        val expectedSnapshot = runBlocking { repository.getSnapshot() }
        awaitCondition { workoutVm.uiState.value.snapshot == expectedSnapshot }
        return recaps.last()
    }

    @Test
    fun pplUArchiveToUlUlAndBackUpdatesSharedDataAndCoachRecommendation() {
        val recaps = CopyOnWriteArrayList<WorkoutSessionLog>()
        val recapJob = collectScope.launch { workoutVm.archivedSessionRecap.collect { recaps.add(it) } }
        try {
            // 1. Archive PUSH (0) in PPL + U with chest_press_machine & lateral_raise_cable (2:1)
            fillAndCompleteSets(0, 0, 0, kg = "80", reps = "8")
            updateNoteAndAwait(0, 0, 0, "Siège cran 3")

            workoutVm.exerciseEditor.setPulleyRatio(0, 3, 0, 2)
            awaitCondition { workoutVm.uiState.value.snapshot.recordFor(0, 3, 0).pulleyRatio == 2 }
            fillAndCompleteSets(0, 3, 0, kg = "20", reps = "12")
            updateNoteAndAwait(0, 3, 0, "Poulie droite Matrix")

            val pushLog = archiveAndAwaitRecap(0, recaps)
            assertEquals(0, pushLog.workoutIdx)
            assertEquals(2, pushLog.exercisesCount)

            // 2. Switch PPL + U -> UL + UL and verify instant sharing on UPPER A (4)
            systemVm.setActiveProgram(TrainingProgram.UL_UL)
            awaitCondition {
                workoutVm.uiState.value.activeProgram == TrainingProgram.UL_UL &&
                    systemVm.uiState.value.activeProgram == TrainingProgram.UL_UL
            }
            verifyUpperASharedStateAndAdvice()

            // 3. Progress in UL + UL (UPPER A) and archive
            workoutVm.exerciseEditor.applyProgressionTarget(4, 0, 0)
            awaitCondition {
                val s0 = workoutVm.uiState.value.snapshot.recordFor(4, 0, 0).currentSets.getOrNull(0)
                s0?.kg == "82.5" && s0.reps == "6"
            }
            fillAndCompleteSets(4, 0, 0, kg = "82.5", reps = "8")
            updateNoteAndAwait(4, 0, 0, "Siège cran 3 • Top UL")
            fillAndCompleteSets(4, 4, 0, kg = "25", reps = "10")

            val upperALog = archiveAndAwaitRecap(4, recaps)
            assertEquals(4, upperALog.workoutIdx)
            assertEquals(2, upperALog.prCount)

            // 4. Switch back UL + UL -> PPL + U and verify coach uses newest UL + UL perf
            systemVm.setActiveProgram(TrainingProgram.PPL_U)
            awaitCondition {
                workoutVm.uiState.value.activeProgram == TrainingProgram.PPL_U &&
                    systemVm.uiState.value.activeProgram == TrainingProgram.PPL_U
            }
            verifyPushBackStateAndAdvice()
        } finally {
            recapJob.cancel()
        }
    }

    private fun verifyUpperASharedStateAndAdvice() {
        val ululSnap = workoutVm.uiState.value.snapshot
        val upperAChest = ululSnap.recordFor(4, 0, 0)
        assertEquals(List(3) { ArchivedSetEntry("80", "8") }, upperAChest.lastSets)
        assertEquals(1, upperAChest.history.size)
        assertEquals(0, upperAChest.history.single().workoutIdx)
        assertEquals("Siège cran 3", upperAChest.note)

        val upperALat = ululSnap.recordFor(4, 4, 0)
        assertEquals(2, upperALat.pulleyRatio)
        assertEquals(2, upperALat.lastPulleyRatio)
        assertEquals(List(3) { ArchivedSetEntry("20", "12") }, upperALat.lastSets)
        assertEquals(1, upperALat.history.size)
        assertEquals("Poulie droite Matrix", upperALat.note)

        val ululChestAdvice = ProgressionEngine.getAdvice(
            requireNotNull(PpluProgram.exerciseAt(4, 0)),
            PpluProgram.variantAt(4, 0, 0),
            upperAChest
        ) as ProgressionAdvice.UpWeight
        assertEquals(82.5, ululChestAdvice.nextKg ?: 0.0, 0.01)

        val ululLatAdvice = ProgressionEngine.getAdvice(
            requireNotNull(PpluProgram.exerciseAt(4, 4)),
            PpluProgram.variantAt(4, 4, 0),
            upperALat
        ) as ProgressionAdvice.UpWeight
        assertEquals(25.0, ululLatAdvice.nextKg ?: 0.0, 0.01)
    }

    private fun verifyPushBackStateAndAdvice() {
        val backSnap = workoutVm.uiState.value.snapshot
        val pushChestBack = backSnap.recordFor(0, 0, 0)
        assertEquals(List(3) { ArchivedSetEntry("82.5", "8") }, pushChestBack.lastSets)
        assertEquals(listOf(4, 0), pushChestBack.history.map { it.workoutIdx })
        assertEquals("Siège cran 3 • Top UL", pushChestBack.note)

        val pushChestAdvice = ProgressionEngine.getAdvice(
            requireNotNull(PpluProgram.exerciseAt(0, 0)),
            PpluProgram.variantAt(0, 0, 0),
            pushChestBack
        ) as ProgressionAdvice.UpWeight
        assertEquals(85.0, pushChestAdvice.nextKg ?: 0.0, 0.01)

        workoutVm.exerciseEditor.applyProgressionTarget(0, 0, 0)
        awaitCondition {
            val s0 = workoutVm.uiState.value.snapshot.recordFor(0, 0, 0).currentSets.getOrNull(0)
            s0?.kg == "85" && s0.reps == "6"
        }

        val pushLatBack = backSnap.recordFor(0, 3, 0)
        assertEquals(List(3) { ArchivedSetEntry("25", "10") }, pushLatBack.lastSets)
        assertEquals(2, pushLatBack.pulleyRatio)
        val pushLatAdvice = ProgressionEngine.getAdvice(
            requireNotNull(PpluProgram.exerciseAt(0, 3)),
            PpluProgram.variantAt(0, 3, 0),
            pushLatBack
        ) as ProgressionAdvice.UpReps
        assertEquals(12, pushLatAdvice.targetRepMax)
    }

    @Test
    fun midWeekSwitchPreservesStreakCalendarTrendVolumeAndNoDuplicatePrs() {
        val recaps = CopyOnWriteArrayList<WorkoutSessionLog>()
        val recapJob = collectScope.launch { workoutVm.archivedSessionRecap.collect { recaps.add(it) } }
        try {
            val today = LocalDate.now(zone)
            val seed = buildMultiWeekSeedSnapshot(today)
            systemVm.prepareImportFromRawText(BackupMigrator.encodeToJson(seed))
            awaitCondition { systemVm.uiState.value.pendingImport != null }
            systemVm.confirmPendingImport(ImportMode.REPLACE)
            awaitCondition {
                systemVm.uiState.value.analytics.recentLogs.size == seed.sessionLogs.size &&
                    systemVm.uiState.value.personalRecords.totalRecords == 2
            }

            val before = systemVm.uiState.value
            val sessionsBeforeSwitch = before.analytics.sessionsThisWeek
            assertEquals(78, before.analytics.weeklyVolume.sumOf { it.targetSets })
            assertEquals(5, before.analytics.streakWeeks)

            // Switch PPL + U -> UL + UL mid-week
            systemVm.setActiveProgram(TrainingProgram.UL_UL)
            awaitCondition { systemVm.uiState.value.activeProgram == TrainingProgram.UL_UL }

            val afterSwitch = systemVm.uiState.value
            assertEquals(before.analytics.streakWeeks, afterSwitch.analytics.streakWeeks)
            assertEquals(before.analytics.calendarDays, afterSwitch.analytics.calendarDays)
            assertEquals(before.analytics.weeklyTrend, afterSwitch.analytics.weeklyTrend)
            assertEquals(before.analytics.volume7DaysKg, afterSwitch.analytics.volume7DaysKg, 0.01)
            assertEquals(
                before.analytics.weeklyVolume.map { it.actualSets },
                afterSwitch.analytics.weeklyVolume.map { it.actualSets }
            )
            assertEquals(75, afterSwitch.analytics.weeklyVolume.sumOf { it.targetSets })

            // Archive UPPER A (4): same chest_press load (no false PR), higher incline_press_db (true PR)
            workoutVm.exerciseEditor.setVariant(4, 2, 1)
            awaitCondition { workoutVm.uiState.value.snapshot.selectedVariants["4_2"] == 1 }
            fillAndCompleteSets(4, 0, 0, kg = "80", reps = "8")
            fillAndCompleteSets(4, 2, 1, kg = "36", reps = "10")
            val upperALog = archiveAndAwaitRecap(4, recaps)
            assertEquals(4, upperALog.workoutIdx)
            assertEquals(1, upperALog.prCount)

            awaitCondition {
                val state = systemVm.uiState.value
                state.analytics.sessionsThisWeek == sessionsBeforeSwitch + 1 &&
                    state.personalRecords.groups.flatMap { it.records }
                        .firstOrNull { it.exerciseId == "incline_press_db" }
                        ?.bestWeightKg == 36.0
            }
            val afterArchive = systemVm.uiState.value
            assertEquals(5, afterArchive.analytics.streakWeeks)
            assertEquals(28, afterArchive.analytics.calendarDays.size)
            assertEquals(8, afterArchive.analytics.weeklyTrend.size)
            val allPrs = afterArchive.personalRecords.groups.flatMap { it.records }
            assertEquals(allPrs.size, allPrs.map { it.exerciseId }.distinct().size)
            assertEquals(2, allPrs.size)
            assertEquals(36.0, allPrs.first { it.exerciseId == "incline_press_db" }.bestWeightKg, 0.01)
            assertEquals(80.0, allPrs.first { it.exerciseId == "chest_press_machine" }.bestWeightKg, 0.01)
        } finally {
            recapJob.cancel()
        }
    }

    @Test
    fun deloadCycleAndCrossProgramPrDetectionStayConsistentAcrossSwitch() {
        val recaps = CopyOnWriteArrayList<WorkoutSessionLog>()
        val recapJob = collectScope.launch { workoutVm.archivedSessionRecap.collect { recaps.add(it) } }
        try {
            val seed = BackupMigrator.createEmptySnapshot().copy(
                updatedAt = 5000L,
                exercisePerformances = mapOf(
                    "chest_press_machine" to ExercisePerformance(
                        lastSets = List(3) { ArchivedSetEntry("80", "8") },
                        lastDate = "10/12/26",
                        history = listOf(
                            HistoryEntry(
                                date = "10/12/26",
                                sets = List(3) { ArchivedSetEntry("80", "8") },
                                workoutIdx = 0
                            )
                        )
                    )
                )
            )
            systemVm.prepareImportFromRawText(BackupMigrator.encodeToJson(seed))
            awaitCondition { systemVm.uiState.value.pendingImport != null }
            systemVm.confirmPendingImport(ImportMode.REPLACE)
            awaitCondition { systemVm.uiState.value.totalRecords == 1 }

            workoutVm.setDeloadConfig(enabled = true, mode = DeloadMode.LOAD_MINUS_15)
            awaitCondition { workoutVm.uiState.value.deloadConfig.enabled }

            systemVm.setActiveProgram(TrainingProgram.UL_UL)
            awaitCondition { workoutVm.uiState.value.activeProgram == TrainingProgram.UL_UL }

            // Apply Deload target on UPPER A (4, 0, 0): 80 * 0.85 = 68 -> snapped to 2.5 kg = 67.5 kg
            workoutVm.exerciseEditor.applyProgressionTarget(4, 0, 0)
            awaitCondition {
                workoutVm.uiState.value.snapshot.recordFor(4, 0, 0).currentSets.getOrNull(0)?.kg == "67.5"
            }
            fillAndCompleteSets(4, 0, 0, kg = "67.5", reps = "8")

            val deloadLog = archiveAndAwaitRecap(4, recaps)
            assertTrue(deloadLog.isDeload)
            assertEquals(0, deloadLog.prCount)

            awaitCondition { workoutVm.uiState.value.deloadCompletion.deloadSessionsCount == 1 }
            assertEquals(List(3) { ArchivedSetEntry("80", "8") }, workoutVm.uiState.value.snapshot.recordFor(4, 0, 0).lastSets)

            // Switch back to PPL + U: baseline reference & deload counter remain intact
            systemVm.setActiveProgram(TrainingProgram.PPL_U)
            awaitCondition { workoutVm.uiState.value.activeProgram == TrainingProgram.PPL_U }
            assertEquals(List(3) { ArchivedSetEntry("80", "8") }, workoutVm.uiState.value.snapshot.recordFor(0, 0, 0).lastSets)
            assertEquals(1, workoutVm.uiState.value.deloadCompletion.deloadSessionsCount)
        } finally {
            recapJob.cancel()
        }
    }

    private fun buildMultiWeekSeedSnapshot(today: LocalDate) = BackupMigrator.createEmptySnapshot().copy(
        updatedAt = System.currentTimeMillis(),
        exercisePerformances = mapOf(
            "chest_press_machine" to ExercisePerformance(
                lastSets = List(3) { ArchivedSetEntry("80", "8") },
                lastDate = today.format(dateFormatter),
                history = listOf(
                    HistoryEntry(
                        date = today.format(dateFormatter),
                        sets = List(3) { ArchivedSetEntry("80", "8") },
                        workoutIdx = 0
                    )
                )
            ),
            "incline_press_db" to ExercisePerformance(
                lastSets = List(3) { ArchivedSetEntry("32", "10") },
                lastDate = today.format(dateFormatter),
                history = listOf(
                    HistoryEntry(
                        date = today.format(dateFormatter),
                        sets = List(3) { ArchivedSetEntry("32", "10") },
                        workoutIdx = 0
                    )
                )
            )
        ),
        sessionLogs = listOf(
            sessionLogAt("w0_push", 0, today, mapOf(0 to 6, 2 to 6, 4 to 6), 4200.0),
            sessionLogAt("w0_pull", 1, today, mapOf(1 to 9, 3 to 6), 3900.0),
            sessionLogAt("w1_push", 0, today.minusWeeks(1), mapOf(0 to 6), 4000.0),
            sessionLogAt("w2_pull", 1, today.minusWeeks(2), mapOf(1 to 9), 4100.0),
            sessionLogAt("w3_legs", 2, today.minusWeeks(3), mapOf(5 to 9), 5200.0),
            sessionLogAt("w4_upper", 3, today.minusWeeks(4), mapOf(0 to 6, 1 to 6), 3800.0)
        )
    )

    private fun sessionLogAt(
        id: String,
        workoutIdx: Int,
        date: LocalDate,
        groups: Map<Int, Int>,
        volumeKg: Double
    ): WorkoutSessionLog {
        val ms = date.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        return WorkoutSessionLog(
            id = id,
            workoutIdx = workoutIdx,
            completedAtMs = ms,
            dateLabel = date.format(dateFormatter),
            durationMin = 48,
            completedSets = 18,
            totalSets = 18,
            exercisesCount = 6,
            totalVolumeKg = volumeKg,
            setsByVolumeGroup = groups
        )
    }
}
