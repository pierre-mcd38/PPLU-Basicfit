package com.basicfit.pplu.platform.shortcut

import android.content.Context
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.R
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.domain.program.PpluProgram

/**
 * Synchronise les raccourcis dynamiques de l'icône Android avec les séances du programme actif.
 */
object AppShortcutUpdater {
    private const val TAG = "AppShortcutUpdater"
    private const val DEFAULT_MAX_SHORTCUTS = 4

    private val FALLBACK_ICONS = listOf(
        R.drawable.ic_shortcut_push,
        R.drawable.ic_shortcut_pull,
        R.drawable.ic_shortcut_legs,
        R.drawable.ic_shortcut_upper
    )

    fun resolveMaxShortcuts(context: Context): Int {
        val systemMax = runCatching {
            ShortcutManagerCompat.getMaxShortcutCountPerActivity(context)
        }.getOrDefault(DEFAULT_MAX_SHORTCUTS)
        return if (systemMax > 0) systemMax else DEFAULT_MAX_SHORTCUTS
    }

    @DrawableRes
    internal fun resolveShortcutIconRes(workoutId: String, position: Int): Int = when (workoutId) {
        "push", "upper_a" -> R.drawable.ic_shortcut_push
        "pull", "lower_b" -> R.drawable.ic_shortcut_pull
        "legs", "lower_a" -> R.drawable.ic_shortcut_legs
        "upper", "upper_b" -> R.drawable.ic_shortcut_upper
        else -> FALLBACK_ICONS[position.coerceAtLeast(0) % FALLBACK_ICONS.size]
    }

    fun shortcutIdForWorkout(workoutId: String): String = "shortcut_$workoutId"

    fun buildDynamicShortcuts(
        context: Context,
        activeProgram: TrainingProgram,
        maxCount: Int = resolveMaxShortcuts(context)
    ): List<ShortcutInfoCompat> {
        val limit = maxCount.coerceAtLeast(1)
        val indices = PpluProgram.workoutIndicesFor(activeProgram).take(limit)
        return indices.mapIndexedNotNull { pos, globalIdx ->
            val workout = PpluProgram.workoutAt(globalIdx) ?: return@mapIndexedNotNull null
            val iconRes = resolveShortcutIconRes(workout.id, pos)
            ShortcutInfoCompat.Builder(context, shortcutIdForWorkout(workout.id))
                .setShortLabel(workout.shortTab)
                .setLongLabel("Séance ${pos + 1} : ${workout.shortTab}")
                .setRank(pos)
                .setIcon(IconCompat.createWithResource(context, iconRes))
                .setIntent(MainActivity.createOpenWorkoutIntent(context, globalIdx))
                .build()
        }
    }

    fun reportShortcutUsed(context: Context, workoutIdx: Int) {
        val workout = PpluProgram.workoutAt(workoutIdx) ?: return
        val appCtx = context.applicationContext
        runCatching {
            ShortcutManagerCompat.reportShortcutUsed(appCtx, shortcutIdForWorkout(workout.id))
        }.onFailure { err ->
            Log.w(TAG, "Failed to report shortcut usage for ${workout.id}", err)
        }
    }

    fun syncShortcuts(context: Context, activeProgram: TrainingProgram) {
        val appCtx = context.applicationContext
        runCatching {
            val shortcuts = buildDynamicShortcuts(appCtx, activeProgram)
            ShortcutManagerCompat.setDynamicShortcuts(appCtx, shortcuts)
        }.onFailure { err ->
            Log.w(TAG, "Failed to update dynamic shortcuts for ${activeProgram.id}", err)
        }
    }
}
