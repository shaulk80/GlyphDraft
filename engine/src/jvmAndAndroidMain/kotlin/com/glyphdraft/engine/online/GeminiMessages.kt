package com.glyphdraft.engine.online

import com.glyphdraft.core.AnswerEnd
import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import java.util.Base64

/** The bodies of the calls to `generateContent` of Gemini: what is asked, and what the answer says. */
internal object GeminiMessages {
    /** Room for the thinking and the text; the longest reading of the spike used 2224 tokens (decision 0052). */
    private const val READING_MAX_TOKENS = 16_000
    private const val TRANSLATION_MAX_TOKENS = 32_000
    private const val THINKING_LEVEL = "low"

    private const val FINISHED = "STOP"

    /** The finish reasons with which Google declines; each comes with no usable text. */
    private val DECLINED = setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST", "SPII", "IMAGE_SAFETY")

    /** A speech model takes the audio alone: there is no prompt. */
    fun speechRequest(wav: ByteArray, languageHint: Language?): String {
        val body =
            buildMap {
                put("contents", listOf(mapOf("parts" to listOf(inlineData("audio/wav", wav)))))
                if (languageHint != null) {
                    val languages = mapOf("languageCodes" to listOf(languageHint.code))
                    put("generationConfig", mapOf("audioTranscriptionConfig" to languages))
                }
            }

        return JsonWriter.write(body)
    }

    fun readingRequest(prompt: ModelPrompt, jpeg: ByteArray): String {
        val parts = listOf(inlineData("image/jpeg", jpeg), mapOf("text" to prompt.user))

        return request(READING_MAX_TOKENS, prompt.system, parts)
    }

    fun translationRequest(prompt: ModelPrompt): String =
        request(TRANSLATION_MAX_TOKENS, prompt.system, listOf(mapOf("text" to prompt.user)))

    private fun request(maxTokens: Int, system: String, parts: List<Any>): String {
        val generation = mapOf("maxOutputTokens" to maxTokens, "thinkingConfig" to mapOf("thinkingLevel" to THINKING_LEVEL))
        val body =
            mapOf(
                "systemInstruction" to mapOf("parts" to listOf(mapOf("text" to system))),
                "contents" to listOf(mapOf("role" to "user", "parts" to parts)),
                "generationConfig" to generation,
            )

        return JsonWriter.write(body)
    }

    private fun inlineData(mimeType: String, bytes: ByteArray): Map<String, Any> =
        mapOf("inlineData" to mapOf("mimeType" to mimeType, "data" to Base64.getEncoder().encodeToString(bytes)))

    /**
     * The answer in [body] to a request to [model]. Only a finished one is a success: a declined or cut one, or one that
     * ended in another way, is a failure with the problem that [problemOf] makes of it.
     */
    fun answerOf(body: String, model: OnlineModel, problemOf: (AnswerEnd) -> Problem): Outcome<ModelAnswer> {
        val answer =
            when (val read = answerObjectOf(GeminiApi.VENDOR, body)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> read.value
            }
        val candidate = objectsOf(answer["candidates"]).firstOrNull()
        if (candidate == null) {
            // A request that is blocked as a whole has no candidate, only the reason.
            if (blockReasonOf(answer) != null) {
                return Outcome.Failure(problemOf(AnswerEnd.Declined))
            }

            return unreadableAnswer(GeminiApi.VENDOR)
        }

        // The finish reason first: the content of a declined or cut answer is not a reading.
        val end = endOf(candidate["finishReason"] as? String)
        if (end != null) {
            return Outcome.Failure(problemOf(end))
        }

        // A finished answer without text holds no content at all.
        val text =
            partsOf(candidate)
                .filter { it["thought"] != true }
                .joinToString("") { it["text"] as? String ?: "" }

        return Outcome.Success(ModelAnswer(text, answeredModelName(answer["modelVersion"] as? String, model)))
    }

    /** Null for a finished answer. */
    private fun endOf(finishReason: String?): AnswerEnd? =
        when (finishReason) {
            FINISHED -> null
            "MAX_TOKENS" -> AnswerEnd.TooLong
            "RECITATION" -> AnswerEnd.Recited
            in DECLINED -> AnswerEnd.Declined
            else -> AnswerEnd.Other(finishReason)
        }

    /** Only a finished answer is a reading; one without words is a piece in which nothing is said. */
    fun pieceOf(body: String): Outcome<HeardPiece> {
        val answer = jsonObjectOf(body) ?: return unreadableAnswer(GeminiApi.VENDOR)
        val candidate = objectsOf(answer["candidates"]).firstOrNull() ?: return refusalOf(answer)
        val finished = candidate["finishReason"] as? String
        if (finished != FINISHED) {
            return Outcome.Failure(OnlineProblem.PieceNotFinished(GeminiApi.VENDOR, finished))
        }

        val parts = partsOf(candidate)
        val text = parts.joinToString("") { it["text"] as? String ?: "" }
        val language =
            parts.firstNotNullOfOrNull {
                appLanguageOf((it["audioTranscription"] as? Map<*, *>)?.get("languageCode") as? String)
            }

        return Outcome.Success(HeardPiece(text, language))
    }

    private fun refusalOf(answer: Map<*, *>): Outcome.Failure {
        val reason = blockReasonOf(answer) ?: return unreadableAnswer(GeminiApi.VENDOR)

        return Outcome.Failure(OnlineProblem.PieceRefused(GeminiApi.VENDOR, reason))
    }

    private fun blockReasonOf(answer: Map<*, *>): String? = (answer["promptFeedback"] as? Map<*, *>)?.get("blockReason") as? String

    private fun partsOf(candidate: Map<*, *>): List<Map<*, *>> = objectsOf((candidate["content"] as? Map<*, *>)?.get("parts"))
}
