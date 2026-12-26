package com.basicfit.pplu.platform.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.basicfit.pplu.PpluApplication
import com.basicfit.pplu.platform.shortcut.AppShortcutUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WidgetRefreshBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                if (action == Intent.ACTION_MY_PACKAGE_REPLACED) {
                    runCatching {
                        val activeProgram = (appCtx as? PpluApplication)
                            ?.container
                            ?.preferencesStore
                            ?.activeProgram
                            ?.first()
                        if (activeProgram != null) {
                            AppShortcutUpdater.syncShortcuts(appCtx, activeProgram)
                        }
                    }
                }
                WidgetUpdater.refreshAll(appCtx)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
