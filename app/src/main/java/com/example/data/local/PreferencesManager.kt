package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.ZhurekModels
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zhurekDataStore: DataStore<Preferences> by preferencesDataStore(name = "zhurek_settings")

data class UserPreferences(
    val selectedModelId: String = ZhurekModels.DEFAULT_CHAT_MODEL,
    val selectedImageModelId: String = ZhurekModels.DEFAULT_IMAGE_MODEL,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val darkTheme: Boolean = true,
    val memoryEnabled: Boolean = true,
    val autoSuggestMemory: Boolean = true,
    val autoSpeakReplies: Boolean = false,
    val speechRate: Float = 1.0f
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val MODEL_ID = stringPreferencesKey("selected_model_id")
        val IMAGE_MODEL_ID = stringPreferencesKey("selected_image_model_id")
        val LANGUAGE = stringPreferencesKey("app_language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val AUTO_SUGGEST_MEMORY = booleanPreferencesKey("auto_suggest_memory")
        val AUTO_SPEAK_REPLIES = booleanPreferencesKey("auto_speak_replies")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
    }

    val preferencesFlow: Flow<UserPreferences> = context.zhurekDataStore.data.map { prefs ->
        UserPreferences(
            selectedModelId = prefs[Keys.MODEL_ID] ?: ZhurekModels.DEFAULT_CHAT_MODEL,
            selectedImageModelId = prefs[Keys.IMAGE_MODEL_ID] ?: ZhurekModels.DEFAULT_IMAGE_MODEL,
            language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            autoSuggestMemory = prefs[Keys.AUTO_SUGGEST_MEMORY] ?: true,
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK_REPLIES] ?: false,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.6f, 1.5f)
        )
    }

    suspend fun setModel(modelId: String) {
        context.zhurekDataStore.edit { it[Keys.MODEL_ID] = modelId }
    }

    suspend fun setImageModel(modelId: String) {
        context.zhurekDataStore.edit { it[Keys.IMAGE_MODEL_ID] = modelId }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.zhurekDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.zhurekDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        context.zhurekDataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }
    }

    suspend fun setAutoSuggestMemory(enabled: Boolean) {
        context.zhurekDataStore.edit { it[Keys.AUTO_SUGGEST_MEMORY] = enabled }
    }

    suspend fun setAutoSpeakReplies(enabled: Boolean) {
        context.zhurekDataStore.edit { it[Keys.AUTO_SPEAK_REPLIES] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.zhurekDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.5f) }
    }
}
