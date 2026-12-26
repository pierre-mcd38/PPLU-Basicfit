package com.basicfit.pplu.ui

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.domain.logic.BackupMigrator
import com.basicfit.pplu.domain.model.CurrentSetEntry
import com.basicfit.pplu.domain.model.ExercisePerformance
import com.basicfit.pplu.domain.model.ExerciseRecord
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.model.WorkoutSessionLog
import com.basicfit.pplu.domain.model.WorkoutSlotDraft
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.ui.navigation.NavigationLayoutMode
import com.basicfit.pplu.ui.navigation.ResolvedNavigationTab
import com.basicfit.pplu.ui.navigation.extractWorkoutIdxFromIntent
import com.basicfit.pplu.ui.navigation.resolveDeepLinkTab
import com.basicfit.pplu.ui.navigation.resolveInitialNavigationTab
import com.basicfit.pplu.ui.navigation.resolveKeepScreenOnDescription
import com.basicfit.pplu.ui.navigation.resolveNavTabFontSizeSp
import com.basicfit.pplu.ui.navigation.resolveNavigationLayoutMode
import com.basicfit.pplu.ui.navigation.resolveRecommendedWorkoutTabIdx
import com.basicfit.pplu.ui.navigation.resolveScreenModeDescription
import com.basicfit.pplu.ui.navigation.resolveTopBarTitle
import com.basicfit.pplu.ui.navigation.shouldEmitTimerFinishedSnackbar
import com.basicfit.pplu.ui.navigation.shouldShowFirstLaunchOnboarding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppNavigationStateTest {

    @Test
    fun createOpenWorkoutIntentAndExtractWorkoutIdxHandleValidClampedAndInvalidIntents() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()

        val validIntent = MainActivity.createOpenWorkoutIntent(ctx, 2)
        assertEquals(MainActivity.ACTION_OPEN_WORKOUT, validIntent.action)
        assertEquals(2, extractWorkoutIdxFromIntent(validIntent))

        val negativeClamped = MainActivity.createOpenWorkoutIntent(ctx, -5)
        assertEquals(0, extractWorkoutIdxFromIntent(negativeClamped))

        val highClamped = MainActivity.createOpenWorkoutIntent(ctx, 999)
        assertEquals(PpluProgram.allWorkouts.lastIndex, extractWorkoutIdxFromIntent(highClamped))

        assertNull(extractWorkoutIdxFromIntent(null))
        assertNull(extractWorkoutIdxFromIntent(Intent("other.action")))

        val stringExtra = Intent(MainActivity.ACTION_OPEN_WORKOUT).apply {
            putExtra(MainActivity.EXTRA_WORKOUT_IDX, " 5 ")
        }
        assertEquals(5, extractWorkoutIdxFromIntent(stringExtra))

        val invalidStringExtra = Intent(MainActivity.ACTION_OPEN_WORKOUT).apply {
            putExtra(MainActivity.EXTRA_WORKOUT_IDX, "abc")
        }
        assertNull(extractWorkoutIdxFromIntent(invalidStringExtra))

        val outOfRangeStringExtra = Intent(MainActivity.ACTION_OPEN_WORKOUT).apply {
            putExtra(MainActivity.EXTRA_WORKOUT_IDX, "99")
        }
        assertNull(extractWorkoutIdxFromIntent(outOfRangeStringExtra))

        val extraWithoutAction = Intent().apply {
            putExtra(MainActivity.EXTRA_WORKOUT_IDX, 4)
        }
        assertEquals(4, extractWorkoutIdxFromIntent(extraWithoutAction))
    }

    @Test
    fun layoutModeAdaptsDynamicallyForNWorkouts() {
        assertEquals(NavigationLayoutMode.STANDARD, resolveNavigationLayoutMode(3))
        assertEquals(NavigationLayoutMode.STANDARD, resolveNavigationLayoutMode(4))
        assertEquals(NavigationLayoutMode.SCROLLABLE, resolveNavigationLayoutMode(5))
        assertEquals(NavigationLayoutMode.SCROLLABLE, resolveNavigationLayoutMode(6))
    }

    @Test
    fun resolveDeepLinkAndInitialTabsHandleProgramsSystemAndEmptyFallback() {
        val pplu = PpluProgram.workoutIndicesFor(TrainingProgram.PPL_U)
        val ulul = PpluProgram.workoutIndicesFor(TrainingProgram.UL_UL)

        assertEquals(
            ResolvedNavigationTab(isSystemTab = false, workoutTabIdx = 2, globalWorkoutIdx = 2),
            resolveDeepLinkTab(2, pplu)
        )
        assertEquals(
            ResolvedNavigationTab(isSystemTab = false, workoutTabIdx = 1, globalWorkoutIdx = 5),
            resolveDeepLinkTab(5, ulul)
        )
        assertEquals(
            ResolvedNavigationTab(isSystemTab = false, workoutTabIdx = 3, globalWorkoutIdx = 7),
            resolveDeepLinkTab(99, ulul)
        )
        assertEquals(
            ResolvedNavigationTab(isSystemTab = false, workoutTabIdx = 0, globalWorkoutIdx = 0),
            resolveDeepLinkTab(0, emptyList())
        )

        assertEquals(
            ResolvedNavigationTab(isSystemTab = false, workoutTabIdx = 1, globalWorkoutIdx = 5),
            resolveInitialNavigationTab(1, ulul)
        )
        assertEquals(
            ResolvedNavigationTab(isSystemTab = false, workoutTabIdx = 0, globalWorkoutIdx = 4),
            resolveInitialNavigationTab(-3, ulul)
        )
        assertEquals(
            ResolvedNavigationTab(isSystemTab = true, workoutTabIdx = 0, globalWorkoutIdx = 4),
            resolveInitialNavigationTab(4, ulul)
        )
        assertEquals(
            ResolvedNavigationTab(isSystemTab = true, workoutTabIdx = 0, globalWorkoutIdx = 0),
            resolveInitialNavigationTab(2, emptyList())
        )
    }

    @Test
    fun topBarTitleFontSizesDescriptionsAndTimerSnackbarWorkAsExpected() {
        val ppluWorkouts = PpluProgram.workoutsFor(TrainingProgram.PPL_U)
        val ululWorkouts = PpluProgram.workoutsFor(TrainingProgram.UL_UL)

        assertEquals("SYSTÈME", resolveTopBarTitle(true, ppluWorkouts, 0))
        assertEquals("PUSH", resolveTopBarTitle(false, ppluWorkouts, 0))
        assertEquals("UPPER", resolveTopBarTitle(false, ppluWorkouts, 99))
        assertEquals("SYSTÈME", resolveTopBarTitle(false, emptyList(), 0))
        assertEquals("UPPER A", resolveTopBarTitle(false, ululWorkouts, 0))

        assertEquals(10.5f, resolveNavTabFontSizeSp("PUSH"), 0.01f)
        assertEquals(10.5f, resolveNavTabFontSizeSp("UPPER"), 0.01f)
        assertEquals(9.5f, resolveNavTabFontSizeSp("UPPER A"), 0.01f)

        assertTrue(resolveKeepScreenOnDescription(true).contains("Désactiver"))
        assertTrue(resolveKeepScreenOnDescription(false).contains("Activer"))
        assertTrue(resolveScreenModeDescription(true).contains("Quitter"))
        assertTrue(resolveScreenModeDescription(false).contains("Activer"))

        assertFalse(shouldEmitTimerFinishedSnackbar(0L, 0L))
        assertFalse(shouldEmitTimerFinishedSnackbar(10L, 10L))
        assertTrue(shouldEmitTimerFinishedSnackbar(11L, 10L))
    }

    @Test
    fun resolveRecommendedWorkoutTabIdxTracksActiveSessionAndRotation() {
        val nowMs = 1_700_000_000_000L
        val emptySnapshot = BackupMigrator.createEmptySnapshot()
        assertEquals(0, resolveRecommendedWorkoutTabIdx(emptySnapshot, TrainingProgram.PPL_U, nowMs))

        val inProgressSnapshot = emptySnapshot.copy(
            sessionStartTimes = mapOf("2" to nowMs - 600_000L)
        )
        assertEquals(2, resolveRecommendedWorkoutTabIdx(inProgressSnapshot, TrainingProgram.PPL_U, nowMs))

        val ululLogSnapshot = emptySnapshot.copy(
            sessionLogs = listOf(
                WorkoutSessionLog(
                    id = "l1",
                    workoutIdx = 4, // Upper A
                    completedAtMs = nowMs - 86_400_000L,
                    dateLabel = "10/12/26",
                    durationMin = 50,
                    completedSets = 18,
                    totalSets = 18,
                    exercisesCount = 6,
                    totalVolumeKg = 2500.0
                )
            )
        )
        assertEquals(1, resolveRecommendedWorkoutTabIdx(ululLogSnapshot, TrainingProgram.UL_UL, nowMs))
    }

    @Test
    fun shouldShowFirstLaunchOnboardingProtectsExistingUsers() {
        val emptySnapshot = BackupMigrator.createEmptySnapshot()
        assertTrue(shouldShowFirstLaunchOnboarding(onboardingCompleted = false, snapshot = emptySnapshot))
        assertFalse(shouldShowFirstLaunchOnboarding(onboardingCompleted = true, snapshot = emptySnapshot))

        assertFalse(shouldShowFirstLaunchOnboarding(false, emptySnapshot.copy(updatedAt = 123L)))
        assertFalse(
            shouldShowFirstLaunchOnboarding(
                false,
                emptySnapshot.copy(sessionLogs = listOf(WorkoutSessionLog(id = "1", workoutIdx = 0)))
            )
        )
        assertFalse(
            shouldShowFirstLaunchOnboarding(
                false,
                emptySnapshot.copy(exercisePerformances = mapOf("ex1" to ExercisePerformance()))
            )
        )
        assertFalse(
            shouldShowFirstLaunchOnboarding(
                false,
                emptySnapshot.copy(sessionDrafts = mapOf("0_0_0" to WorkoutSlotDraft(listOf(CurrentSetEntry("50", "10")))))
            )
        )
        assertFalse(
            shouldShowFirstLaunchOnboarding(
                false,
                emptySnapshot.copy(records = mapOf("0_0_0" to ExerciseRecord()))
            )
        )
    }
}
