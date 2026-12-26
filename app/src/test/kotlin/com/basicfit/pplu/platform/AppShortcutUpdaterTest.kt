package com.basicfit.pplu.platform

import android.content.Context
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.R
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.platform.shortcut.AppShortcutUpdater
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppShortcutUpdaterTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        runBlocking {
            (context.applicationContext as? PpluApplication)?.awaitStartupSyncForTest()
        }
    }

    @Test
    fun syncShortcutsSwitchesBetweenPpluAndUlulWithExpectedLabelsAndIntents() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        AppShortcutUpdater.syncShortcuts(context, TrainingProgram.PPL_U)
        val ppluShortcuts = ShortcutManagerCompat.getDynamicShortcuts(context).sortedBy { it.rank }
        assertEquals(4, ppluShortcuts.size)
        assertEquals(
            listOf("shortcut_push", "shortcut_pull", "shortcut_legs", "shortcut_upper"),
            ppluShortcuts.map { it.id }
        )
        assertEquals(
            listOf("PUSH", "PULL", "LEGS", "UPPER"),
            ppluShortcuts.map { it.shortLabel.toString() }
        )
        assertEquals(
            listOf(0, 1, 2, 3),
            ppluShortcuts.map { it.intent.getIntExtra(MainActivity.EXTRA_WORKOUT_IDX, -1) }
        )

        AppShortcutUpdater.syncShortcuts(context, TrainingProgram.UL_UL)
        val ululShortcuts = ShortcutManagerCompat.getDynamicShortcuts(context).sortedBy { it.rank }
        assertEquals(4, ululShortcuts.size)
        assertEquals(
            listOf("shortcut_upper_a", "shortcut_lower_a", "shortcut_upper_b", "shortcut_lower_b"),
            ululShortcuts.map { it.id }
        )
        assertEquals(
            listOf("UPPER A", "LOWER A", "UPPER B", "LOWER B"),
            ululShortcuts.map { it.shortLabel.toString() }
        )
        assertEquals(
            listOf("Séance 1 : UPPER A", "Séance 2 : LOWER A", "Séance 3 : UPPER B", "Séance 4 : LOWER B"),
            ululShortcuts.map { it.longLabel.toString() }
        )
        assertEquals(
            listOf(4, 5, 6, 7),
            ululShortcuts.map { it.intent.getIntExtra(MainActivity.EXTRA_WORKOUT_IDX, -1) }
        )
    }

    @Test
    fun buildDynamicShortcutsRespectsMaxCountAndResolvesIcons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val limited = AppShortcutUpdater.buildDynamicShortcuts(
            context = context,
            activeProgram = TrainingProgram.UL_UL,
            maxCount = 2
        )
        assertEquals(2, limited.size)
        assertEquals(listOf("shortcut_upper_a", "shortcut_lower_a"), limited.map { it.id })

        assertEquals(R.drawable.ic_shortcut_push, AppShortcutUpdater.resolveShortcutIconRes("upper_a", 0))
        assertEquals(R.drawable.ic_shortcut_legs, AppShortcutUpdater.resolveShortcutIconRes("lower_a", 1))
        assertEquals(R.drawable.ic_shortcut_upper, AppShortcutUpdater.resolveShortcutIconRes("upper_b", 2))
        assertEquals(R.drawable.ic_shortcut_pull, AppShortcutUpdater.resolveShortcutIconRes("lower_b", 3))
        assertEquals(R.drawable.ic_shortcut_push, AppShortcutUpdater.resolveShortcutIconRes("custom_5th", 4))
    }

    @Test
    fun shortcutIdForWorkoutAndReportShortcutUsedHandleValidAndInvalidIndices() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("shortcut_push", AppShortcutUpdater.shortcutIdForWorkout("push"))
        assertEquals("shortcut_upper_a", AppShortcutUpdater.shortcutIdForWorkout("upper_a"))

        AppShortcutUpdater.syncShortcuts(context, TrainingProgram.UL_UL)
        AppShortcutUpdater.reportShortcutUsed(context, 4)
        AppShortcutUpdater.reportShortcutUsed(context, 0)
        // Invalid indices must be safely ignored without throwing
        AppShortcutUpdater.reportShortcutUsed(context, -1)
        AppShortcutUpdater.reportShortcutUsed(context, 999)
    }
}
