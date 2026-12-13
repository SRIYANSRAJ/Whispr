package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AudioDevicePreference
import com.example.model.LocalPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.whisprDataStore: DataStore<Preferences> by preferencesDataStore(name = "voxa_local_prefs")

class LocalPreferencesRepository(private val context: Context) {

    private object Keys {
        val GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        val PREFERRED_MIC = stringPreferencesKey("preferred_mic_type")
        val FLOATING_PILL_ENABLED = booleanPreferencesKey("floating_pill_enabled")
        val PILL_OFFSET_X = intPreferencesKey("pill_offset_x")
        val PILL_OFFSET_Y = intPreferencesKey("pill_offset_y")
    }

    val prefsFlow: Flow<LocalPrefs> = context.applicationContext.whisprDataStore.data.map { prefs ->
        LocalPrefs(
            groqApiKey = prefs[Keys.GROQ_API_KEY] ?: "",
            preferredMicType = AudioDevicePreference.fromId(prefs[Keys.PREFERRED_MIC]),
            floatingPillEnabled = prefs[Keys.FLOATING_PILL_ENABLED] ?: false,
            pillOffsetX = prefs[Keys.PILL_OFFSET_X] ?: Int.MIN_VALUE,
            pillOffsetY = prefs[Keys.PILL_OFFSET_Y] ?: Int.MIN_VALUE,
        )
    }

    suspend fun setGroqApiKey(key: String) {
        context.applicationContext.whisprDataStore.edit { prefs ->
            prefs[Keys.GROQ_API_KEY] = key.trim()
        }
    }

    suspend fun setPreferredMicType(device: AudioDevicePreference) {
        context.applicationContext.whisprDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_MIC] = device.id
        }
    }

    suspend fun setFloatingPillEnabled(enabled: Boolean) {
        context.applicationContext.whisprDataStore.edit { prefs ->
            prefs[Keys.FLOATING_PILL_ENABLED] = enabled
        }
    }

    suspend fun setPillOffset(x: Int, y: Int) {
        context.applicationContext.whisprDataStore.edit { prefs ->
            prefs[Keys.PILL_OFFSET_X] = x
            prefs[Keys.PILL_OFFSET_Y] = y
        }
    }
}
