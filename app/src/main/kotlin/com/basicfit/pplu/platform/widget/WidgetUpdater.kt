package com.basicfit.pplu.platform.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

object WidgetUpdater {
    private const val TAG = "WidgetUpdater"

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()
    private val pendingRefresh = AtomicBoolean(false)
    private val lastStampMs = AtomicLong(0L)

    fun requestRefresh(context: Context) {
        val appCtx = context.applicationContext
        appScope.launch {
            refreshAll(appCtx)
        }
    }

    suspend fun refreshAll(context: Context) {
        val appCtx = context.applicationContext
        withContext(Dispatchers.IO) {
            pendingRefresh.set(true)
            while (true) {
                if (!refreshMutex.tryLock()) return@withContext
                try {
                    while (pendingRefresh.getAndSet(false)) {
                        performRefresh(appCtx)
                    }
                } finally {
                    refreshMutex.unlock()
                }
                if (!pendingRefresh.get()) return@withContext
            }
        }
    }

    private suspend fun performRefresh(appCtx: Context) {
        val glanceManager = GlanceAppWidgetManager(appCtx)
        val streakIds = resolveGlanceIds(
            appCtx = appCtx,
            glanceManager = glanceManager,
            widgetClass = PpluStreakWidget::class.java,
            receiverClass = PpluStreakWidgetReceiver::class.java
        )
        val expressIds = resolveGlanceIds(
            appCtx = appCtx,
            glanceManager = glanceManager,
            widgetClass = PpluExpressWidget::class.java,
            receiverClass = PpluExpressWidgetReceiver::class.java
        )
        if (streakIds.isEmpty() && expressIds.isEmpty()) return

        val nowMs = System.currentTimeMillis()
        val stampMs = lastStampMs.updateAndGet { prev -> maxOf(nowMs, prev + 1L) }
        val summary = WidgetSummaryLoader.load(appCtx, nowMs)
        val encoded = WidgetStateCodec.encode(summary)

        updateWidgets(appCtx, PpluStreakWidget(), streakIds, encoded, stampMs)
        updateWidgets(appCtx, PpluExpressWidget(), expressIds, encoded, stampMs)
    }

    private suspend fun <T : GlanceAppWidget> resolveGlanceIds(
        appCtx: Context,
        glanceManager: GlanceAppWidgetManager,
        widgetClass: Class<T>,
        receiverClass: Class<*>
    ): Set<GlanceId> {
        val ids = LinkedHashSet<GlanceId>()
        runCatching {
            ids.addAll(glanceManager.getGlanceIds(widgetClass))
        }.onFailure { err ->
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Failed to query Glance IDs for ${widgetClass.simpleName}", err)
        }
        val appWidgetManager = runCatching { AppWidgetManager.getInstance(appCtx) }.getOrNull()
        val rawIds = appWidgetManager?.getAppWidgetIds(ComponentName(appCtx, receiverClass))
            ?: intArrayOf()
        for (appWidgetId in rawIds) {
            runCatching { glanceManager.getGlanceIdBy(appWidgetId) }
                .onSuccess { ids.add(it) }
                .onFailure { err ->
                    currentCoroutineContext().ensureActive()
                    Log.w(TAG, "Failed to map appWidgetId=$appWidgetId", err)
                }
        }
        return ids
    }

    private suspend fun updateWidgets(
        appCtx: Context,
        widget: GlanceAppWidget,
        ids: Set<GlanceId>,
        encodedSummary: String,
        stampMs: Long
    ) {
        for (glanceId in ids) {
            runCatching {
                updateAppWidgetState(appCtx, glanceId) { prefs ->
                    prefs[WidgetStateKeys.SUMMARY_JSON] = encodedSummary
                    prefs[WidgetStateKeys.UPDATED_AT_MS] = stampMs
                }
                widget.update(appCtx, glanceId)
            }.onFailure { err ->
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Widget refresh failed for $glanceId", err)
            }
        }
    }
}
