package com.basicfit.pplu

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.basicfit.pplu.domain.program.PpluProgram
import com.basicfit.pplu.platform.shortcut.AppShortcutUpdater
import com.basicfit.pplu.ui.navigation.PpluAppRoot
import com.basicfit.pplu.ui.theme.PpluTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer
    private val deepLinkWorkoutFlow = MutableStateFlow<Pair<Long, Int>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        appContainer = (application as PpluApplication).container
        extractWorkoutIdx(intent)?.let { idx ->
            AppShortcutUpdater.reportShortcutUsed(this, idx)
            deepLinkWorkoutFlow.value = System.nanoTime() to idx
        }

        setContent {
            PpluTheme {
                PpluAppRoot(
                    container = appContainer,
                    deepLinkWorkoutFlow = deepLinkWorkoutFlow,
                    onApplyKeepScreenOn = { enabled ->
                        if (enabled) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        }
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractWorkoutIdx(intent)?.let { idx ->
            AppShortcutUpdater.reportShortcutUsed(this, idx)
            deepLinkWorkoutFlow.value = System.nanoTime() to idx
        }
    }

    override fun onResume() {
        super.onResume()
        if (::appContainer.isInitialized) {
            appContainer.restTimerController.syncClock()
            appContainer.refreshWidgets()
        }
    }

    override fun onStop() {
        super.onStop()
        if (::appContainer.isInitialized) {
            appContainer.refreshWidgets()
        }
    }

    companion object {
        const val ACTION_OPEN_WORKOUT = "com.basicfit.pplu.ACTION_OPEN_WORKOUT"
        const val EXTRA_WORKOUT_IDX = "extra_workout_idx"

        fun createOpenWorkoutIntent(context: Context, workoutIdx: Int): Intent {
            val safeIdx = workoutIdx.coerceIn(0, PpluProgram.allWorkouts.lastIndex)
            return Intent(context, MainActivity::class.java).apply {
                action = ACTION_OPEN_WORKOUT
                putExtra(EXTRA_WORKOUT_IDX, safeIdx)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        }

        private fun extractWorkoutIdx(intent: Intent?): Int? {
            if (intent == null) return null
            if (intent.action != ACTION_OPEN_WORKOUT && !intent.hasExtra(EXTRA_WORKOUT_IDX)) return null
            val rawInt = intent.getIntExtra(EXTRA_WORKOUT_IDX, -1)
            if (rawInt in PpluProgram.allWorkouts.indices) return rawInt
            val rawStr = intent.getStringExtra(EXTRA_WORKOUT_IDX)?.trim()?.toIntOrNull()
            return rawStr?.takeIf { it in PpluProgram.allWorkouts.indices }
        }
    }
}
