package com.basicfit.pplu.data.prefs

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.basicfit.pplu.domain.logic.EquipmentBarCategory
import com.basicfit.pplu.domain.model.DeloadConfig
import com.basicfit.pplu.domain.model.DeloadMode
import com.basicfit.pplu.domain.model.TrainingProgram
import com.basicfit.pplu.platform.timer.RestTimerService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.ppluDataStore: DataStore<Preferences> by preferencesDataStore(name = "pplu_user_prefs")

@Immutable
data class AutoBackupSettings(
    val enabled: Boolean = false,
    val treeUri: String? = null,
    val folderLabel: String? = null,
    val lastSuccessAtMs: Long = 0L,
    val lastError: String? = null
)

@Immutable
data class HealthConnectSettings(
    val autoExportEnabled: Boolean = false,
    val lastExportAtMs: Long = 0L,
    val lastExportedLogId: String? = null,
    val lastError: String? = null
)

@Immutable
data class TimerAlertSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val preAlertEnabled: Boolean = false,
    val doneNotificationEnabled: Boolean = true,
    val liveNotificationEnabled: Boolean = true
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val LAST_TAB_INDEX = intPreferencesKey("last_tab_index")
        val ACTIVE_PROGRAM = stringPreferencesKey("active_program")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_TREE_URI = stringPreferencesKey("auto_backup_tree_uri")
        val AUTO_BACKUP_FOLDER_LABEL = stringPreferencesKey("auto_backup_folder_label")
        val AUTO_BACKUP_LAST_SUCCESS_AT = longPreferencesKey("auto_backup_last_success_at")
        val AUTO_BACKUP_LAST_ERROR = stringPreferencesKey("auto_backup_last_error")
        val PLATE_BAR_OLYMPIC_KG = doublePreferencesKey("plate_bar_olympic_kg")
        val PLATE_BAR_SMITH_KG = doublePreferencesKey("plate_bar_smith_kg")
        val PLATE_BAR_EZ_KG = doublePreferencesKey("plate_bar_ez_kg")
        val PLATE_BAR_PRESS_KG = doublePreferencesKey("plate_bar_press_kg")
        val DELOAD_ENABLED = booleanPreferencesKey("deload_enabled")
        val DELOAD_MODE = stringPreferencesKey("deload_mode")
        val DELOAD_ACTIVATED_AT_MS = longPreferencesKey("deload_activated_at_ms")
        val HC_AUTO_EXPORT_ENABLED = booleanPreferencesKey("hc_auto_export_enabled")
        val HC_LAST_EXPORT_AT = longPreferencesKey("hc_last_export_at")
        val HC_LAST_EXPORTED_LOG_ID = stringPreferencesKey("hc_last_exported_log_id")
        val HC_LAST_ERROR = stringPreferencesKey("hc_last_error")
        val TIMER_SOUND_ENABLED = booleanPreferencesKey("timer_sound_enabled")
        val TIMER_VIBRATION_ENABLED = booleanPreferencesKey("timer_vibration_enabled")
        val TIMER_PRE_ALERT_ENABLED = booleanPreferencesKey("timer_pre_alert_enabled")
        val TIMER_DONE_NOTIF_ENABLED = booleanPreferencesKey("timer_done_notif_enabled")
        val TIMER_LIVE_NOTIF_ENABLED = booleanPreferencesKey("timer_live_notif_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val keepScreenOn: Flow<Boolean> = context.ppluDataStore.data.map { prefs ->
        prefs[Keys.KEEP_SCREEN_ON] ?: false
    }

    val lastTabIndex: Flow<Int> = context.ppluDataStore.data.map { prefs ->
        (prefs[Keys.LAST_TAB_INDEX] ?: 0).coerceAtLeast(0)
    }

    val activeProgram: Flow<TrainingProgram> = context.ppluDataStore.data.map { prefs ->
        TrainingProgram.fromId(prefs[Keys.ACTIVE_PROGRAM])
    }

    val onboardingCompleted: Flow<Boolean> = context.ppluDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    val autoBackupSettings: Flow<AutoBackupSettings> = context.ppluDataStore.data.map { prefs ->
        AutoBackupSettings(
            enabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            treeUri = prefs[Keys.AUTO_BACKUP_TREE_URI],
            folderLabel = prefs[Keys.AUTO_BACKUP_FOLDER_LABEL],
            lastSuccessAtMs = prefs[Keys.AUTO_BACKUP_LAST_SUCCESS_AT] ?: 0L,
            lastError = prefs[Keys.AUTO_BACKUP_LAST_ERROR]
        )
    }

    val plateBarWeights: Flow<Map<EquipmentBarCategory, Double>> = context.ppluDataStore.data.map { prefs ->
        mapOf(
            EquipmentBarCategory.BARBELL to (prefs[Keys.PLATE_BAR_OLYMPIC_KG] ?: EquipmentBarCategory.BARBELL.defaultBarKg),
            EquipmentBarCategory.SMITH to (prefs[Keys.PLATE_BAR_SMITH_KG] ?: EquipmentBarCategory.SMITH.defaultBarKg),
            EquipmentBarCategory.EZ_BAR to (prefs[Keys.PLATE_BAR_EZ_KG] ?: EquipmentBarCategory.EZ_BAR.defaultBarKg),
            EquipmentBarCategory.PRESS_MACHINE to (prefs[Keys.PLATE_BAR_PRESS_KG] ?: EquipmentBarCategory.PRESS_MACHINE.defaultBarKg)
        )
    }

    val deloadConfig: Flow<DeloadConfig> = context.ppluDataStore.data.map { prefs ->
        val enabled = prefs[Keys.DELOAD_ENABLED] ?: false
        val mode = prefs[Keys.DELOAD_MODE]
            ?.let { raw -> runCatching { DeloadMode.valueOf(raw) }.getOrNull() }
            ?: DeloadMode.LOAD_MINUS_15
        val activatedAtMs = if (enabled) {
            prefs[Keys.DELOAD_ACTIVATED_AT_MS]?.takeIf { it > 0L }
        } else {
            null
        }
        DeloadConfig(enabled = enabled, mode = mode, activatedAtMs = activatedAtMs)
    }

    val healthConnectSettings: Flow<HealthConnectSettings> = context.ppluDataStore.data.map { prefs ->
        HealthConnectSettings(
            autoExportEnabled = prefs[Keys.HC_AUTO_EXPORT_ENABLED] ?: false,
            lastExportAtMs = prefs[Keys.HC_LAST_EXPORT_AT] ?: 0L,
            lastExportedLogId = prefs[Keys.HC_LAST_EXPORTED_LOG_ID],
            lastError = prefs[Keys.HC_LAST_ERROR]
        )
    }

    val timerAlertSettings: Flow<TimerAlertSettings> = context.ppluDataStore.data.map { prefs ->
        extractTimerAlertSettings(prefs)
    }

    private fun extractTimerAlertSettings(prefs: Preferences): TimerAlertSettings = TimerAlertSettings(
        soundEnabled = prefs[Keys.TIMER_SOUND_ENABLED] ?: true,
        vibrationEnabled = prefs[Keys.TIMER_VIBRATION_ENABLED] ?: true,
        preAlertEnabled = prefs[Keys.TIMER_PRE_ALERT_ENABLED] ?: false,
        doneNotificationEnabled = prefs[Keys.TIMER_DONE_NOTIF_ENABLED] ?: true,
        liveNotificationEnabled = prefs[Keys.TIMER_LIVE_NOTIF_ENABLED] ?: true
    )

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun setLastTabIndex(index: Int) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.LAST_TAB_INDEX] = index.coerceAtLeast(0)
        }
    }

    suspend fun setActiveProgram(program: TrainingProgram) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROGRAM] = program.id
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setAutoBackupFolder(treeUri: String, folderLabel: String) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_TREE_URI] = treeUri
            prefs[Keys.AUTO_BACKUP_FOLDER_LABEL] = folderLabel
            prefs[Keys.AUTO_BACKUP_ENABLED] = true
            prefs.remove(Keys.AUTO_BACKUP_LAST_ERROR)
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun recordAutoBackupSuccess(timestampMs: Long) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_LAST_SUCCESS_AT] = timestampMs
            prefs.remove(Keys.AUTO_BACKUP_LAST_ERROR)
        }
    }

    suspend fun recordAutoBackupError(message: String) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_LAST_ERROR] = message
        }
    }

    suspend fun setPlateBarWeight(category: EquipmentBarCategory, weightKg: Double) {
        val key = when (category) {
            EquipmentBarCategory.BARBELL -> Keys.PLATE_BAR_OLYMPIC_KG
            EquipmentBarCategory.SMITH -> Keys.PLATE_BAR_SMITH_KG
            EquipmentBarCategory.EZ_BAR -> Keys.PLATE_BAR_EZ_KG
            EquipmentBarCategory.PRESS_MACHINE -> Keys.PLATE_BAR_PRESS_KG
        }
        context.ppluDataStore.edit { prefs ->
            prefs[key] = weightKg.coerceIn(0.0, 100.0)
        }
    }

    suspend fun setDeloadConfig(
        enabled: Boolean,
        mode: DeloadMode,
        nowMs: Long = System.currentTimeMillis()
    ) {
        context.ppluDataStore.edit { prefs ->
            val wasEnabled = prefs[Keys.DELOAD_ENABLED] ?: false
            prefs[Keys.DELOAD_ENABLED] = enabled
            prefs[Keys.DELOAD_MODE] = mode.name
            if (enabled) {
                val existingAt = prefs[Keys.DELOAD_ACTIVATED_AT_MS] ?: 0L
                if (!wasEnabled || existingAt <= 0L) {
                    prefs[Keys.DELOAD_ACTIVATED_AT_MS] = nowMs
                }
            } else {
                prefs.remove(Keys.DELOAD_ACTIVATED_AT_MS)
            }
        }
    }

    suspend fun setHealthConnectAutoExportEnabled(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.HC_AUTO_EXPORT_ENABLED] = enabled
            if (enabled) {
                prefs.remove(Keys.HC_LAST_ERROR)
            }
        }
    }

    suspend fun recordHealthConnectExportSuccess(timestampMs: Long, logId: String) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.HC_LAST_EXPORT_AT] = timestampMs
            prefs[Keys.HC_LAST_EXPORTED_LOG_ID] = logId
            prefs.remove(Keys.HC_LAST_ERROR)
        }
    }

    suspend fun recordHealthConnectExportError(message: String) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.HC_LAST_ERROR] = message
        }
    }

    suspend fun setTimerSoundEnabled(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.TIMER_SOUND_ENABLED] = enabled
            RestTimerService.saveAlertSettings(context, extractTimerAlertSettings(prefs))
        }
    }

    suspend fun setTimerVibrationEnabled(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.TIMER_VIBRATION_ENABLED] = enabled
            RestTimerService.saveAlertSettings(context, extractTimerAlertSettings(prefs))
        }
    }

    suspend fun setTimerPreAlertEnabled(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.TIMER_PRE_ALERT_ENABLED] = enabled
            RestTimerService.saveAlertSettings(context, extractTimerAlertSettings(prefs))
        }
    }

    suspend fun setTimerDoneNotificationEnabled(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.TIMER_DONE_NOTIF_ENABLED] = enabled
            RestTimerService.saveAlertSettings(context, extractTimerAlertSettings(prefs))
        }
    }

    suspend fun setTimerLiveNotificationEnabled(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.TIMER_LIVE_NOTIF_ENABLED] = enabled
            RestTimerService.saveAlertSettings(context, extractTimerAlertSettings(prefs))
        }
    }

    suspend fun syncTimerAlertMirror() {
        val current = timerAlertSettings.first()
        RestTimerService.saveAlertSettings(context, current)
    }

    suspend fun resetWorkoutPreferences() {
        context.ppluDataStore.edit { prefs ->
            prefs.remove(Keys.KEEP_SCREEN_ON)
            prefs.remove(Keys.LAST_TAB_INDEX)
            prefs.remove(Keys.PLATE_BAR_OLYMPIC_KG)
            prefs.remove(Keys.PLATE_BAR_SMITH_KG)
            prefs.remove(Keys.PLATE_BAR_EZ_KG)
            prefs.remove(Keys.PLATE_BAR_PRESS_KG)
            prefs.remove(Keys.DELOAD_ENABLED)
            prefs.remove(Keys.DELOAD_MODE)
            prefs.remove(Keys.DELOAD_ACTIVATED_AT_MS)
        }
    }

    internal suspend fun clearAllForTest() {
        context.ppluDataStore.edit { it.clear() }
        RestTimerService.saveAlertSettings(context, TimerAlertSettings())
    }
}
