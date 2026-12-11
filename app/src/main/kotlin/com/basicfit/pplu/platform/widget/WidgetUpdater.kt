package com.basicfit.pplu.platform.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    suspend fun refreshAll(context: Context) {
        runCatching {
            PpluStreakWidget().updateAll(context.applicationContext)
        }
    }
}
