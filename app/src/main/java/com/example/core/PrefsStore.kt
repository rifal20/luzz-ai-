package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.luzzDataStore: DataStore<Preferences> by preferencesDataStore(name = "luzz_prefs")

data class LocalPrefs(
    val onboardingSeen: Boolean = false,
    val continuousVoice: Boolean = false,
    val requireConfirmation: Boolean = true,
    val lastVoiceWakeEnabled: Boolean = false,
    val ttsEnabled: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val preferredModel: String = "gemini-4-hydrogen",
)

class PrefsStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val ONBOARDING_SEEN = booleanPreferencesKey("onboarding_seen")
        val CONTINUOUS_VOICE = booleanPreferencesKey("continuous_voice")
        val REQUIRE_CONFIRMATION = booleanPreferencesKey("require_confirmation")
        val WAKE_ENABLED = booleanPreferencesKey("wake_enabled")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val PREFERRED_MODEL = stringPreferencesKey("preferred_model")
    }

    val prefsFlow: Flow<LocalPrefs> = appContext.luzzDataStore.data.map { prefs ->
        LocalPrefs(
            onboardingSeen = prefs[Keys.ONBOARDING_SEEN] ?: false,
            continuousVoice = prefs[Keys.CONTINUOUS_VOICE] ?: false,
            requireConfirmation = prefs[Keys.REQUIRE_CONFIRMATION] ?: true,
            lastVoiceWakeEnabled = prefs[Keys.WAKE_ENABLED] ?: false,
            ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
            ttsSpeechRate = prefs[Keys.TTS_RATE] ?: 1.0f,
            preferredModel = prefs[Keys.PREFERRED_MODEL] ?: "gemini-4-hydrogen",
        )
    }

    suspend fun setOnboardingSeen(seen: Boolean) {
        appContext.luzzDataStore.edit { it[Keys.ONBOARDING_SEEN] = seen }
    }

    suspend fun setContinuousVoice(enabled: Boolean) {
        appContext.luzzDataStore.edit { it[Keys.CONTINUOUS_VOICE] = enabled }
    }

    suspend fun setRequireConfirmation(enabled: Boolean) {
        appContext.luzzDataStore.edit { it[Keys.REQUIRE_CONFIRMATION] = enabled }
    }

    suspend fun setWakeEnabled(enabled: Boolean) {
        appContext.luzzDataStore.edit { it[Keys.WAKE_ENABLED] = enabled }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        appContext.luzzDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setTtsRate(rate: Float) {
        appContext.luzzDataStore.edit { it[Keys.TTS_RATE] = rate.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setPreferredModel(model: String) {
        appContext.luzzDataStore.edit { it[Keys.PREFERRED_MODEL] = model }
    }
}
