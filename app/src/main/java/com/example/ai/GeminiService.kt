package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.actions.AssistantAction
import com.example.memory.ChatMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

data class GeminiReply(
    val displayText: String,
    val rawText: String,
    val action: AssistantAction?,
    val modelUsed: String
)

/**
 * Gemini inference module powered by Firebase AI Logic (keyless App Check attestation).
 * Supports streaming text, multimodal image input, multi-turn history, split-timeout failover,
 * and structured action extraction.
 */
class GeminiService {

    private fun thinkingLevelFor(modelName: String): ThinkingLevel = when (modelName) {
        // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400; use LOW safely.
        "gemini-4-hydrogen", "gemini-3.8-flash" -> ThinkingLevel.LOW
        else -> ThinkingLevel.MINIMAL
    }

    private fun buildModel(modelName: String, systemPrompt: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPrompt) },
            generationConfig = generationConfig {
                temperature = 0.7f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(modelName)
                }
            }
        )

    private val testPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    suspend fun streamReply(
        preferredModel: String,
        systemPrompt: String,
        history: List<ChatMessage>,
        userText: String,
        imageBitmap: Bitmap? = null,
        onPartialText: (String) -> Unit
    ): GeminiReply {
        val primaryName = preferredModel.ifBlank { DEFAULT_PRIMARY_MODEL }
        val fallbackName = DEFAULT_FALLBACK_MODEL

        suspend fun runAttempt(modelName: String): GeminiReply {
            val model = buildModel(modelName, systemPrompt)
            val sdkHistory = mutableListOf<Content>()
            // Keep recent turns for crisp context and low latency
            history.takeLast(14).forEach { msg ->
                val role = if (msg.role == "user") "user" else "model"
                if (msg.content.isNotBlank()) {
                    sdkHistory.add(content(role) { text(msg.content) })
                }
            }
            val chat = model.startChat(history = sdkHistory)
            val inputContent = content {
                if (imageBitmap != null) image(imageBitmap)
                text(userText.ifBlank { "Please describe and analyze this image." })
            }
            val accumulated = StringBuilder()
            chat.sendMessageStream(inputContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(stripActionTag(accumulated.toString()))
                }
            }
            val raw = accumulated.toString()
            if (raw.isBlank()) throw IllegalStateException("Gemini returned an empty response.")
            val (clean, action) = extractAction(raw)
            return GeminiReply(
                displayText = clean.ifBlank { action?.summary ?: "Action ready." },
                rawText = raw,
                action = action,
                modelUsed = modelName
            )
        }

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) { runAttempt(primaryName) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            if (primaryName == fallbackName) throw e
            Log.w(TAG, "Primary model $primaryName timed out; failing over to $fallbackName")
            withTimeout(FALLBACK_TIMEOUT_MS) { runAttempt(fallbackName) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (primaryName == fallbackName || !isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model $primaryName transient failure; failing over to $fallbackName", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { runAttempt(fallbackName) }
        }
    }

    suspend fun testConnection(): Result<String> {
        return try {
            val res = withTimeout(15_000L) {
                testPrimaryModel.generateContent("Respond with exactly: JARVIS link online.")
            }
            val text = res.text?.trim().orEmpty()
            if (text.isNotEmpty()) Result.success(text)
            else Result.failure(IllegalStateException("Empty response from Gemini."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini connection test failed", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "GeminiService"
        const val DEFAULT_PRIMARY_MODEL = "gemini-4-hydrogen"
        const val DEFAULT_FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val ACTION_TAG_REGEX = Regex(
            "<JARVIS_ACTION>\\s*(\\{.*?\\})\\s*</JARVIS_ACTION>",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
        )
        private val PARTIAL_TAG_REGEX = Regex("<JARVIS_ACTION>.*$", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        private val TRANSIENT_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )

        private fun stripActionTag(text: String): String {
            return text
                .replace(ACTION_TAG_REGEX, "")
                .replace(PARTIAL_TAG_REGEX, "")
                .trim()
        }

        private fun extractAction(raw: String): Pair<String, AssistantAction?> {
            val match = ACTION_TAG_REGEX.find(raw)
            val action = match?.groupValues?.getOrNull(1)?.let { AssistantAction.parseAndValidate(it) }
            val clean = stripActionTag(raw)
            return clean to action
        }
    }
}
