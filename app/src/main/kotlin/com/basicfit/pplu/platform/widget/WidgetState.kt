package com.basicfit.pplu.platform.widget

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.domain.logic.WorkoutAnalyticsEngine
import com.basicfit.pplu.domain.model.WidgetDashboardSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

internal object WidgetStateKeys {
    val SUMMARY_JSON = stringPreferencesKey("widget_summary_json")
    val UPDATED_AT_MS = longPreferencesKey("widget_updated_at_ms")
}

internal object WidgetStateCodec {
    private const val TAG = "WidgetStateCodec"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(summary: WidgetDashboardSummary): String =
        json.encodeToString(WidgetDashboardSummary.serializer(), summary)

    fun decode(raw: String): WidgetDashboardSummary? =
        try {
            json.decodeFromString(WidgetDashboardSummary.serializer(), raw)
        } catch (err: SerializationException) {
            Log.w(TAG, "Invalid widget summary JSON", err)
            null
        } catch (err: IllegalArgumentException) {
            Log.w(TAG, "Malformed widget summary JSON", err)
            null
        }
}

internal object WidgetSummaryLoader {
    suspend fun load(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): WidgetDashboardSummary = withContext(Dispatchers.IO) {
        val app = context.applicationContext as PpluApplication
        val snapshot = app.container.repository.getSnapshot()
        val deload = app.container.preferencesStore.deloadConfig.first()
        val activeProgram = app.container.preferencesStore.activeProgram.first()
        WorkoutAnalyticsEngine.computeWidgetSummary(
            snapshot = snapshot,
            nowMs = nowMs,
            deload = deload,
            activeProgram = activeProgram
        )
    }
}

internal fun selectLatestSummary(
    stateSummaryJson: String?,
    stateUpdatedAtMs: Long,
    fallbackSummary: WidgetDashboardSummary,
    fallbackLoadedAtMs: Long
): WidgetDashboardSummary {
    if (stateUpdatedAtMs > fallbackLoadedAtMs && !stateSummaryJson.isNullOrBlank()) {
        WidgetStateCodec.decode(stateSummaryJson)?.let { return it }
    }
    return fallbackSummary
}
