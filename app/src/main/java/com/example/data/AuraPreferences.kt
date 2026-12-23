package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AssistantStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.auraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aura_preferences"
)

data class AuraSettings(
    val autoSpeak: Boolean = true,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val assistantStyle: AssistantStyle = AssistantStyle.CONCISE,
    val hapticFeedback: Boolean = true,
    val showSuggestions: Boolean = true
)

class AuraPreferencesRepository(private val context: Context) {
    private object Keys {
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val ASSISTANT_STYLE = stringPreferencesKey("assistant_style")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val SHOW_SUGGESTIONS = booleanPreferencesKey("show_suggestions")
    }

    val settings: Flow<AuraSettings> = context.auraDataStore.data.map { prefs ->
        val styleName = prefs[Keys.ASSISTANT_STYLE]
        val style = AssistantStyle.entries.firstOrNull { it.name == styleName }
            ?: AssistantStyle.CONCISE
        AuraSettings(
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true,
            speechRate = (prefs[Keys.SPEECH_RATE] ?: 1.0f).coerceIn(0.7f, 1.5f),
            speechPitch = (prefs[Keys.SPEECH_PITCH] ?: 1.0f).coerceIn(0.75f, 1.35f),
            assistantStyle = style,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            showSuggestions = prefs[Keys.SHOW_SUGGESTIONS] ?: true
        )
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.auraDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.7f, 1.5f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.auraDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.75f, 1.35f) }
    }

    suspend fun setAssistantStyle(style: AssistantStyle) {
        context.auraDataStore.edit { it[Keys.ASSISTANT_STYLE] = style.name }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setShowSuggestions(enabled: Boolean) {
        context.auraDataStore.edit { it[Keys.SHOW_SUGGESTIONS] = enabled }
    }
}
