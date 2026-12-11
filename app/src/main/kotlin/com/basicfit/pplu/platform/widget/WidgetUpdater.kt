package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    suspend fun refreshAll(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            PpluStreakWidget().updateAll(appCtx)
        }
        runCatching {
            PpluExpressWidget().updateAll(appCtx)
        }
    }
}
