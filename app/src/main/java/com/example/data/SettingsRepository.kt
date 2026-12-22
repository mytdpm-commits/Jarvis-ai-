package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_settings"
)

enum class AssistantLanguage(val code: String, val label: String, val localeTag: String) {
    AUTO("auto", "Auto-Detect", "en-IN"),
    ENGLISH("en", "English", "en-IN"),
    TELUGU("te", "Telugu (తెలుగు)", "te-IN"),
    HINDI("hi", "Hindi (हिन्दी)", "hi-IN"),
    MIXED("mixed", "Mixed (Te/Hi/En)", "en-IN")
}

enum class AnimationQuality(val label: String, val particleCount: Int, val targetFpsHint: String) {
    HIGH("High (Ultra)", 1600, "60 fps"),
    BALANCED("Balanced", 950, "60 fps"),
    LOW("Eco (Low)", 480, "30 fps")
}

enum class GeminiModelOption(val modelId: String, val label: String, val description: String) {
    HYDROGEN("gemini-4-hydrogen", "Gemini Hydrogen", "Best balance of intelligence & speed"),
    FLASH("gemini-3.8-flash", "Gemini 3.8 Flash", "General-purpose fast reasoning"),
    FLASH_LITE("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Ultra-low latency voice replies")
}

data class JarvisSettings(
    val geminiModel: String = GeminiModelOption.HYDROGEN.modelId,
    val language: AssistantLanguage = AssistantLanguage.AUTO,
    val elevenLabsVoiceId: String = "21m00Tcm4TlvDq8ikWAM", // Rachel default authorized public voice
    val elevenLabsModelId: String = "eleven_multilingual_v2",
    val speechSpeed: Float = 1.0f,
    val voiceStability: Float = 0.55f,
    val voiceSimilarity: Float = 0.75f,
    val voiceOutputEnabled: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val memoryEnabled: Boolean = true,
    val animationQuality: AnimationQuality = AnimationQuality.BALANCED,
    val batterySaverMode: Boolean = false,
    val scanlinesEnabled: Boolean = true,
    val weatherCity: String = "Hyderabad",
    val weatherLat: Double = 17.3850,
    val weatherLon: Double = 78.4867
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val LANGUAGE = stringPreferencesKey("assistant_language")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val ELEVENLABS_MODEL_ID = stringPreferencesKey("elevenlabs_model_id")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val VOICE_STABILITY = floatPreferencesKey("voice_stability")
        val VOICE_SIMILARITY = floatPreferencesKey("voice_similarity")
        val VOICE_OUTPUT_ENABLED = booleanPreferencesKey("voice_output_enabled")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val MEMORY_ENABLED = booleanPreferencesKey("memory_enabled")
        val ANIMATION_QUALITY = stringPreferencesKey("animation_quality")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver_mode")
        val SCANLINES = booleanPreferencesKey("scanlines_enabled")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
    }

    val settings: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: GeminiModelOption.HYDROGEN.modelId,
            language = AssistantLanguage.entries.firstOrNull { it.code == prefs[Keys.LANGUAGE] }
                ?: AssistantLanguage.AUTO,
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID] ?: "21m00Tcm4TlvDq8ikWAM",
            elevenLabsModelId = prefs[Keys.ELEVENLABS_MODEL_ID] ?: "eleven_multilingual_v2",
            speechSpeed = prefs[Keys.SPEECH_SPEED] ?: 1.0f,
            voiceStability = prefs[Keys.VOICE_STABILITY] ?: 0.55f,
            voiceSimilarity = prefs[Keys.VOICE_SIMILARITY] ?: 0.75f,
            voiceOutputEnabled = prefs[Keys.VOICE_OUTPUT_ENABLED] ?: true,
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
            memoryEnabled = prefs[Keys.MEMORY_ENABLED] ?: true,
            animationQuality = AnimationQuality.entries.firstOrNull {
                it.name == prefs[Keys.ANIMATION_QUALITY]
            } ?: AnimationQuality.BALANCED,
            batterySaverMode = prefs[Keys.BATTERY_SAVER] ?: false,
            scanlinesEnabled = prefs[Keys.SCANLINES] ?: true,
            weatherCity = prefs[Keys.WEATHER_CITY] ?: "Hyderabad",
            weatherLat = prefs[Keys.WEATHER_LAT] ?: 17.3850,
            weatherLon = prefs[Keys.WEATHER_LON] ?: 78.4867
        )
    }

    suspend fun setGeminiModel(modelId: String) =
        context.jarvisDataStore.edit { it[Keys.GEMINI_MODEL] = modelId }

    suspend fun setLanguage(language: AssistantLanguage) =
        context.jarvisDataStore.edit { it[Keys.LANGUAGE] = language.code }

    suspend fun setElevenLabsVoice(voiceId: String, modelId: String) =
        context.jarvisDataStore.edit {
            it[Keys.ELEVENLABS_VOICE_ID] = voiceId.trim()
            it[Keys.ELEVENLABS_MODEL_ID] = modelId.trim()
        }

    suspend fun setVoiceTuning(speed: Float, stability: Float, similarity: Float) =
        context.jarvisDataStore.edit {
            it[Keys.SPEECH_SPEED] = speed.coerceIn(0.7f, 1.3f)
            it[Keys.VOICE_STABILITY] = stability.coerceIn(0f, 1f)
            it[Keys.VOICE_SIMILARITY] = similarity.coerceIn(0f, 1f)
        }

    suspend fun setVoiceOutputEnabled(enabled: Boolean) =
        context.jarvisDataStore.edit { it[Keys.VOICE_OUTPUT_ENABLED] = enabled }

    suspend fun setWakeWordEnabled(enabled: Boolean) =
        context.jarvisDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }

    suspend fun setMemoryEnabled(enabled: Boolean) =
        context.jarvisDataStore.edit { it[Keys.MEMORY_ENABLED] = enabled }

    suspend fun setAnimationQuality(quality: AnimationQuality) =
        context.jarvisDataStore.edit { it[Keys.ANIMATION_QUALITY] = quality.name }

    suspend fun setBatterySaverMode(enabled: Boolean) =
        context.jarvisDataStore.edit { it[Keys.BATTERY_SAVER] = enabled }

    suspend fun setScanlinesEnabled(enabled: Boolean) =
        context.jarvisDataStore.edit { it[Keys.SCANLINES] = enabled }

    suspend fun setWeatherLocation(city: String, lat: Double, lon: Double) =
        context.jarvisDataStore.edit {
            it[Keys.WEATHER_CITY] = city
            it[Keys.WEATHER_LAT] = lat
            it[Keys.WEATHER_LON] = lon
        }

    suspend fun resetDefaults() = context.jarvisDataStore.edit { it.clear() }
}
