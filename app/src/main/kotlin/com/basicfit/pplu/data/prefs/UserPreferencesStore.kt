package com.basicfit.pplu.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ppluDataStore: DataStore<Preferences> by preferencesDataStore(name = "pplu_user_prefs")

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val LAST_TAB_INDEX = intPreferencesKey("last_tab_index")
    }

    val keepScreenOn: Flow<Boolean> = context.ppluDataStore.data.map { prefs ->
        prefs[Keys.KEEP_SCREEN_ON] ?: false
    }

    val lastTabIndex: Flow<Int> = context.ppluDataStore.data.map { prefs ->
        (prefs[Keys.LAST_TAB_INDEX] ?: 0).coerceIn(0, 4)
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun setLastTabIndex(index: Int) {
        context.ppluDataStore.edit { prefs ->
            prefs[Keys.LAST_TAB_INDEX] = index.coerceIn(0, 4)
        }
    }
}
