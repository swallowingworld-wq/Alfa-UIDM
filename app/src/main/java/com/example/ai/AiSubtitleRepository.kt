package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiSubtitleRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

sealed interface AiStreamEvent {
    data object Loading : AiStreamEvent
    data class Chunk(val accumulatedText: String) : AiStreamEvent
    data class Completed(val finalText: String) : AiStreamEvent
    data class Error(val message: String) : AiStreamEvent
}

class AiSubtitleRepository {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are a precision media localization and subtitle engineering assistant for Alfa UDM. " +
                        "When generating or translating subtitles, strictly follow valid SRT, WebVTT, ASS, or TTML formatting " +
                        "with accurate sequential timestamps and clean, readable captions without markdown code fences."
                )
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun generateSubtitlesStream(
        mediaTitle: String,
        languageName: String,
        format: String,
        sourceTranscriptOrDescription: String
    ): Flow<AiStreamEvent> = streamPrompt(
        prompt = """
            Generate complete, realistic $format subtitles in $languageName for the media titled "$mediaTitle".
            Source transcript / dialogue notes:
            $sourceTranscriptOrDescription

            Requirements:
            - Output ONLY valid $format subtitle content (no markdown fences, no commentary).
            - Use properly formatted sequential cue timestamps starting from 00:00:01.
            - Keep each caption concise (1-2 lines).
        """.trimIndent()
    )

    fun translateSubtitlesStream(
        subtitleContent: String,
        targetLanguageName: String,
        format: String
    ): Flow<AiStreamEvent> = streamPrompt(
        prompt = """
            Translate the following $format subtitle file into $targetLanguageName.
            Strictly preserve all cue numbers, timestamps, and formatting tags.
            Output ONLY the translated $format content with no markdown fences or extra explanation.

            Subtitles:
            $subtitleContent
        """.trimIndent()
    )

    fun generateAudioTrackScriptStream(
        mediaTitle: String,
        targetLanguageName: String,
        contextNotes: String
    ): Flow<AiStreamEvent> = streamPrompt(
        prompt = """
            Create a synchronized multi-language AI Audio Dubbing & Voiceover Track script in $targetLanguageName
            for "$mediaTitle".
            Include detected source cues, pacing notes, and natural spoken lines ready for audio track production.
            Context / Dialogue:
            $contextNotes
        """.trimIndent()
    )

    private fun streamPrompt(prompt: String): Flow<AiStreamEvent> = flow {
        emit(AiStreamEvent.Loading)
        try {
            val fullText = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(AiStreamEvent.Chunk(buffer.toString()))
                    }
                }
                buffer.toString()
            }
            if (fullText.isNotBlank()) {
                emit(AiStreamEvent.Completed(fullText.trim()))
            } else {
                emit(AiStreamEvent.Error("Gemini returned an empty response."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI generation timed out after fallback", e)
            emit(AiStreamEvent.Error("AI generation timed out. Please check your connection and try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI generation failed", e)
            emit(AiStreamEvent.Error(e.localizedMessage ?: "AI request failed."))
        }
    }
}
