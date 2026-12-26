package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition

open class PpluStreakWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(SIZE_EXPRESS, SIZE_SQUARE, SIZE_STANDARD, SIZE_LARGE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val fallbackLoadedAtMs = System.currentTimeMillis()
        val fallbackSummary = WidgetSummaryLoader.load(context, fallbackLoadedAtMs)

        provideContent {
            val prefs = currentState<Preferences>()
            val stateUpdatedAtMs = prefs[WidgetStateKeys.UPDATED_AT_MS] ?: 0L
            val stateJson = prefs[WidgetStateKeys.SUMMARY_JSON]
            val summary = remember(stateUpdatedAtMs, stateJson) {
                selectLatestSummary(
                    stateSummaryJson = stateJson,
                    stateUpdatedAtMs = stateUpdatedAtMs,
                    fallbackSummary = fallbackSummary,
                    fallbackLoadedAtMs = fallbackLoadedAtMs
                )
            }
            val size = LocalSize.current
            when (resolveWidgetSizeBucket(size.width.value, size.height.value)) {
                WidgetSizeBucket.EXPRESS -> ExpressBarLayout(context = context, summary = summary)
                WidgetSizeBucket.SQUARE -> SquareFlameLayout(context = context, summary = summary)
                WidgetSizeBucket.STANDARD -> StandardCardLayout(context = context, summary = summary)
                WidgetSizeBucket.LARGE -> LargeDashboardLayout(context = context, summary = summary)
            }
        }
    }

    companion object {
        private val SIZE_EXPRESS = DpSize(240.dp, 56.dp)
        private val SIZE_SQUARE = DpSize(140.dp, 140.dp)
        private val SIZE_STANDARD = DpSize(240.dp, 130.dp)
        private val SIZE_LARGE = DpSize(240.dp, 210.dp)
    }
}
