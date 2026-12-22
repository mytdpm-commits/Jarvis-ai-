package com.example.voice

import android.content.Context
import android.util.Log
import com.example.security.SecureStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

sealed interface ElevenLabsResult {
    data class Success(val audioFile: File) : ElevenLabsResult
    data class NotConfigured(val reason: String) : ElevenLabsResult
    data class Error(val message: String) : ElevenLabsResult
}

/**
 * Official ElevenLabs HTTPS REST client (/v1/text-to-speech/{voice_id}).
 * Reads credentials strictly from Android Keystore-backed SecureStorage.
 * Never logs API keys or raw audio bytes.
 */
class ElevenLabsService(
    private val context: Context,
    private val secureStorage: SecureStorage
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var activeCall: okhttp3.Call? = null

    fun cancelActive() {
        activeCall?.cancel()
        activeCall = null
    }

    suspend fun synthesizeToFile(
        text: String,
        voiceId: String,
        modelId: String,
        speed: Float,
        stability: Float,
        similarity: Float
    ): ElevenLabsResult = withContext(Dispatchers.IO) {
        val apiKey = secureStorage.getElevenLabsApiKey()
        if (apiKey.isBlank()) {
            return@withContext ElevenLabsResult.NotConfigured("ElevenLabs API key not configured.")
        }
        val cleanVoiceId = voiceId.trim().ifEmpty { DEFAULT_VOICE_ID }
        val cleanText = text.trim().take(2400)
        if (cleanText.isEmpty()) {
            return@withContext ElevenLabsResult.Error("No text to synthesize.")
        }

        try {
            val payload = JSONObject().apply {
                put("text", cleanText)
                put("model_id", modelId.ifBlank { "eleven_multilingual_v2" })
                put("voice_settings", JSONObject().apply {
                    put("stability", stability.coerceIn(0f, 1f).toDouble())
                    put("similarity_boost", similarity.coerceIn(0f, 1f).toDouble())
                    put("speed", speed.coerceIn(0.7f, 1.2f).toDouble())
                })
            }

            val url = "https://api.elevenlabs.io/v1/text-to-speech/$cleanVoiceId?output_format=mp3_44100_128"
            val request = Request.Builder()
                .url(url)
                .addHeader("xi-api-key", apiKey)
                .addHeader("Accept", "audio/mpeg")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            val call = client.newCall(request)
            activeCall = call
            call.execute().use { response ->
                activeCall = null
                if (!response.isSuccessful) {
                    val code = response.code
                    val msg = when (code) {
                        401 -> "Invalid ElevenLabs API key (HTTP 401)."
                        404 -> "ElevenLabs voice ID not found (HTTP 404)."
                        429 -> "ElevenLabs rate limit reached (HTTP 429)."
                        else -> "ElevenLabs synthesis failed (HTTP $code)."
                    }
                    Log.w(TAG, msg)
                    return@withContext ElevenLabsResult.Error(msg)
                }
                val bytes = response.body?.bytes()
                if (bytes == null || bytes.isEmpty()) {
                    return@withContext ElevenLabsResult.Error("Empty audio received from ElevenLabs.")
                }
                val outFile = File(context.cacheDir, "jarvis_tts_${System.currentTimeMillis()}.mp3")
                outFile.writeBytes(bytes)
                ElevenLabsResult.Success(outFile)
            }
        } catch (e: Exception) {
            activeCall = null
            if (e.javaClass.simpleName.contains("IOException") && e.message?.contains("Canceled", ignoreCase = true) == true) {
                return@withContext ElevenLabsResult.Error("Synthesis cancelled.")
            }
            Log.e(TAG, "ElevenLabs request failed")
            ElevenLabsResult.Error("ElevenLabs unavailable: falling back to device speech.")
        }
    }

    suspend fun testConnection(voiceId: String): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = secureStorage.getElevenLabsApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Enter your ElevenLabs API key first."))
        }
        try {
            val cleanVoiceId = voiceId.trim().ifEmpty { DEFAULT_VOICE_ID }
            val request = Request.Builder()
                .url("https://api.elevenlabs.io/v1/voices/$cleanVoiceId")
                .addHeader("xi-api-key", apiKey)
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Connection failed (HTTP ${response.code}). Check key and voice ID.")
                    )
                }
                val json = JSONObject(response.body?.string().orEmpty())
                val name = json.optString("name", cleanVoiceId)
                Result.success("Connected to voice: $name")
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach ElevenLabs. Check internet connection."))
        }
    }

    companion object {
        private const val TAG = "ElevenLabsService"
        const val DEFAULT_VOICE_ID = "21m00Tcm4TlvDq8ikWAM"
    }
}
