package com.basicfit.pplu

import android.app.Application
import com.basicfit.pplu.data.local.PpluDatabase
import com.basicfit.pplu.data.prefs.UserPreferencesStore
import com.basicfit.pplu.data.repository.WorkoutRepository
import com.basicfit.pplu.platform.health.HealthConnectManager
import com.basicfit.pplu.platform.share.AutoBackupManager
import com.basicfit.pplu.platform.timer.RestTimerController
import com.basicfit.pplu.platform.timer.RestTimerService
import com.basicfit.pplu.platform.widget.WidgetUpdater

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

    suspend fun refreshWidgets() {
        WidgetUpdater.refreshAll(application)
    }
}

class PpluApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        RestTimerService.ensureChannels(this)
        container = AppContainer(this)
    }
}
