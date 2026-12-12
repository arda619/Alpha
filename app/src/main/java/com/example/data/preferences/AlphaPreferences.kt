package com.example.data.preferences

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

private val Context.alphaDataStore: DataStore<Preferences> by preferencesDataStore(name = "alpha_settings")

enum class AiProvider(
    val displayName: String,
    val defaultModel: String,
    val defaultBaseUrl: String,
    val keyHint: String,
    val description: String
) {
    GEMINI(
        displayName = "Google Gemini",
        defaultModel = "gemini-2.5-flash",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        keyHint = "AIzaSy...",
        description = "Google AI Studio API anahtarı ile hızlı ve görsel destekli yanıtlar."
    ),
    OPENAI(
        displayName = "OpenAI (GPT)",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.openai.com/v1",
        keyHint = "sk-...",
        description = "OpenAI API anahtarı ile GPT-4o / GPT-4o-mini modelleri."
    ),
    GROQ(
        displayName = "Groq (Llama)",
        defaultModel = "llama-3.3-70b-versatile",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        keyHint = "gsk_...",
        description = "Groq API anahtarı ile ultra düşük gecikmeli Llama modelleri."
    ),
    OPENROUTER(
        displayName = "OpenRouter",
        defaultModel = "google/gemini-2.5-flash",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        keyHint = "sk-or-v1-...",
        description = "Tek API anahtarı ile yüzlerce farklı AI modeline erişim."
    ),
    CUSTOM(
        displayName = "Özel API (OpenAI Uyumlu)",
        defaultModel = "gpt-4o-mini",
        defaultBaseUrl = "https://api.example.com/v1",
        keyHint = "Özel API Anahtarı",
        description = "Kendi sunucunuz veya OpenAI uyumlu özel uç noktanız."
    );

    companion object {
        fun fromName(name: String?): AiProvider =
            entries.firstOrNull { it.name == name } ?: GEMINI
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("Sistem"),
    LIGHT("Açık"),
    DARK("Koyu");

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name == name } ?: DARK
    }
}

data class AlphaSettings(
    val provider: AiProvider = AiProvider.GEMINI,
    val apiKey: String = "",
    val modelName: String = AiProvider.GEMINI.defaultModel,
    val customBaseUrl: String = AiProvider.GEMINI.defaultBaseUrl,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val voiceEnabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val backgroundVoiceEnabled: Boolean = false,
    val continuousListening: Boolean = false,
    val permissionsRequestedOnStart: Boolean = false
) {
    val isApiConfigured: Boolean
        get() = apiKey.isNotBlank()

    val effectiveBaseUrl: String
        get() = if (provider == AiProvider.CUSTOM) {
            customBaseUrl.trim().trimEnd('/')
        } else {
            provider.defaultBaseUrl
        }

    val effectiveModel: String
        get() = modelName.trim().ifBlank { provider.defaultModel }
}

class AlphaPreferences(private val context: Context) {

    private object Keys {
        val PROVIDER = stringPreferencesKey("ai_provider")
        val API_KEY = stringPreferencesKey("ai_api_key")
        val MODEL_NAME = stringPreferencesKey("ai_model_name")
        val CUSTOM_BASE_URL = stringPreferencesKey("ai_custom_base_url")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val BACKGROUND_VOICE_ENABLED = booleanPreferencesKey("background_voice_enabled")
        val CONTINUOUS_LISTENING = booleanPreferencesKey("continuous_listening")
        val PERMISSIONS_REQUESTED = booleanPreferencesKey("permissions_requested_on_start")
    }

    val settingsFlow: Flow<AlphaSettings> = context.alphaDataStore.data.map { prefs ->
        val provider = AiProvider.fromName(prefs[Keys.PROVIDER])
        AlphaSettings(
            provider = provider,
            apiKey = prefs[Keys.API_KEY].orEmpty(),
            modelName = prefs[Keys.MODEL_NAME] ?: provider.defaultModel,
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL] ?: provider.defaultBaseUrl,
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE]),
            voiceEnabled = prefs[Keys.VOICE_ENABLED] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            backgroundVoiceEnabled = prefs[Keys.BACKGROUND_VOICE_ENABLED] ?: false,
            continuousListening = prefs[Keys.CONTINUOUS_LISTENING] ?: false,
            permissionsRequestedOnStart = prefs[Keys.PERMISSIONS_REQUESTED] ?: false
        )
    }

    suspend fun saveApiConfig(
        provider: AiProvider,
        apiKey: String,
        modelName: String,
        customBaseUrl: String
    ) {
        context.alphaDataStore.edit { prefs ->
            prefs[Keys.PROVIDER] = provider.name
            prefs[Keys.API_KEY] = apiKey.trim()
            prefs[Keys.MODEL_NAME] = modelName.trim().ifBlank { provider.defaultModel }
            prefs[Keys.CUSTOM_BASE_URL] = customBaseUrl.trim().ifBlank { provider.defaultBaseUrl }
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.alphaDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setVoiceEnabled(enabled: Boolean) {
        context.alphaDataStore.edit { prefs ->
            prefs[Keys.VOICE_ENABLED] = enabled
        }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.alphaDataStore.edit { prefs ->
            prefs[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f)
        }
    }

    suspend fun setBackgroundVoiceEnabled(enabled: Boolean) {
        context.alphaDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_VOICE_ENABLED] = enabled
        }
    }

    suspend fun setContinuousListening(enabled: Boolean) {
        context.alphaDataStore.edit { prefs ->
            prefs[Keys.CONTINUOUS_LISTENING] = enabled
        }
    }

    suspend fun markPermissionsRequested() {
        context.alphaDataStore.edit { prefs ->
            prefs[Keys.PERMISSIONS_REQUESTED] = true
        }
    }
}
