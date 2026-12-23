package com.example.ai

import android.util.Log
import com.example.model.AssistantStyle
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "AuraAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AuraAiService {
    private val primaryModels = ConcurrentHashMap<AssistantStyle, GenerativeModel>()
    private val fallbackModels = ConcurrentHashMap<AssistantStyle, GenerativeModel>()

    private fun buildSystemPrompt(style: AssistantStyle): String {
        return """
You are Aura, a sleek, calm, intelligent voice assistant on Android.
${style.instruction}
Avoid markdown headings, bullet lists, asterisks, emojis, or code fences unless the user specifically asks for code or a list.

When the user asks you to perform a supported Android device action, reply naturally in one short sentence AND append exactly ONE action tag on the very last line using one of these exact formats:
[ACTION:SET_ALARM|HOUR_24|MINUTE|LABEL]
[ACTION:SET_TIMER|SECONDS|LABEL]
[ACTION:WEB_SEARCH|QUERY]
[ACTION:MAPS|QUERY_OR_PLACE]
[ACTION:YOUTUBE|SEARCH_QUERY]
[ACTION:DIAL|PHONE_NUMBER]
[ACTION:SMS|PHONE_NUMBER_OR_EMPTY|MESSAGE_TEXT]
[ACTION:OPEN_SETTINGS|wifi|bluetooth|display|sound|battery|general]
[ACTION:OPEN_CAMERA]
[ACTION:OPEN_CALENDAR]
[ACTION:LOCK_PHONE]
[ACTION:OPEN_VOICE_LOCK]

Only append an [ACTION:...] tag when the user clearly wants to trigger that device action. Use [ACTION:LOCK_PHONE] when the user asks to lock the phone or screen, and [ACTION:OPEN_VOICE_LOCK] when the user asks to unlock, verify their voice, or enroll their voiceprint. For normal questions, explanations, drafting ideas, jokes, or conversation, reply with plain natural speech and NO action tag.
""".trimIndent()
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        style: AssistantStyle
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(buildSystemPrompt(style))
        }
    )

    private fun primaryFor(style: AssistantStyle): GenerativeModel =
        primaryModels.getOrPut(style) {
            createModel(PRIMARY_MODEL, ThinkingLevel.LOW, style)
        }

    private fun fallbackFor(style: AssistantStyle): GenerativeModel =
        fallbackModels.getOrPut(style) {
            createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, style)
        }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val lower = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in lower || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(lower)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(lower) ||
                TRANSIENT_PHRASES.any { it in lower }
        }
        return false
    }

    suspend fun streamReply(
        userPrompt: String,
        style: AssistantStyle,
        history: List<Content>,
        onPartialRaw: (String) -> Unit
    ): String {
        val stamp = SimpleDateFormat("EEE MMM d, yyyy HH:mm", Locale.getDefault()).format(Date())
        val promptWithTime = "[Local time: $stamp]\n$userPrompt"

        val primary = primaryFor(style)
        val fallback = fallbackFor(style)

        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                streamFromModel(primary, history, promptWithTime, onPartialRaw)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; switching to fallback", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamFromModel(fallback, history, promptWithTime, onPartialRaw)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                throw e
            }
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model hit transient error; switching to fallback", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamFromModel(fallback, history, promptWithTime, onPartialRaw)
            }
        }
    }

    private suspend fun streamFromModel(
        model: GenerativeModel,
        history: List<Content>,
        prompt: String,
        onPartialRaw: (String) -> Unit
    ): String {
        val chat = model.startChat(history = history)
        val buffer = StringBuilder()
        chat.sendMessageStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onPartialRaw(buffer.toString())
            }
        }
        return buffer.toString()
    }
}
