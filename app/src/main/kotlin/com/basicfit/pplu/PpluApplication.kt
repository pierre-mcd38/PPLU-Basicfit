package com.basicfit.pplu

import android.app.Application
import androidx.annotation.VisibleForTesting
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.shortcut.AppShortcutUpdater
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerService
import com.basicfit.pplu.platform.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AppContainer(private val application: Application) {
    val database: PpluDatabase by lazy { PpluDatabase.getInstance(application) }
    val repository: WorkoutRepository by lazy { WorkoutRepository(database.ppluDao()) }
    val preferencesStore: UserPreferencesStore by lazy { UserPreferencesStore(application) }
    val restTimerController: RestTimerController by lazy { RestTimerController(application) }
    val autoBackupManager: AutoBackupManager by lazy {
        AutoBackupManager(application, repository, preferencesStore)
    }
    val healthConnectManager: HealthConnectManager by lazy {
        HealthConnectManager(application, preferencesStore)
    }

    fun refreshWidgets() {
        WidgetUpdater.requestRefresh(application)
    }

    fun syncAppShortcuts(program: TrainingProgram) {
        AppShortcutUpdater.syncShortcuts(application, program)
    }
}

class PpluApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var startupSyncJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        RestTimerService.ensureChannels(this)
        container = AppContainer(this)
        startupSyncJob = appScope.launch {
            runCatching { container.preferencesStore.syncTimerAlertMirror() }
            runCatching {
                val activeProgram = container.preferencesStore.activeProgram.first()
                container.syncAppShortcuts(activeProgram)
            }
        }
    }

    @VisibleForTesting
    internal suspend fun awaitStartupSyncForTest() {
        startupSyncJob?.join()
    }
}
