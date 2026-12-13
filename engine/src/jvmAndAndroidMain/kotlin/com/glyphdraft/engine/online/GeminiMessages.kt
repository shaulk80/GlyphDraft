package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import java.util.Base64
import kotlin.time.Duration

/** What is sent to `generateContent` of Gemini for one piece of audio, and what its answers say. */
internal object GeminiMessages {
    /** A speech model takes the audio alone: there is no prompt. */
    fun request(wav: ByteArray, languageHint: Language?): String {
        val sound = mapOf("mimeType" to "audio/wav", "data" to Base64.getEncoder().encodeToString(wav))
        val body =
            buildMap {
                put("contents", listOf(mapOf("parts" to listOf(mapOf("inlineData" to sound)))))
                if (languageHint != null) {
                    val languages = mapOf("languageCodes" to listOf(languageHint.code))
                    put("generationConfig", mapOf("audioTranscriptionConfig" to languages))
                }
            }

        return JsonWriter.write(body)
    }

    /** Only a finished answer is a reading; one without words is a piece in which nothing is said. */
    fun pieceOf(body: String): Outcome<HeardPiece> {
        val answer = jsonObjectOf(body) ?: return unreadable()
        val candidate = objectsOf(answer["candidates"]).firstOrNull() ?: return refusalOf(answer)
        val finished = candidate["finishReason"] as? String
        if (finished != FINISHED) {
            val reason = finished ?: "no reason given"

            return Outcome.Failure("Google did not finish writing down a piece of the audio ($reason).")
        }

        val parts = objectsOf((candidate["content"] as? Map<*, *>)?.get("parts"))
        val text = parts.joinToString("") { it["text"] as? String ?: "" }
        val language =
            parts.firstNotNullOfOrNull {
                appLanguageOf((it["audioTranscription"] as? Map<*, *>)?.get("languageCode") as? String)
            }

        return Outcome.Success(HeardPiece(text, language))
    }

    /** How long an error answer asks to wait (`RetryInfo`); Google says it in the body, not in a header. */
    fun retryDelayOf(body: String): Duration? =
        detailsOf(body).firstNotNullOfOrNull { detail -> (detail["retryDelay"] as? String)?.let { Duration.parseOrNull(it) } }

    /** True for the answer to a request over the limit of a day, which waiting a little does not help. */
    fun isDailyLimit(body: String): Boolean =
        detailsOf(body).any { detail ->
            objectsOf(detail["violations"]).any { (it["quotaId"] as? String)?.contains(PER_DAY) == true }
        }

    /** True when the key is the problem; Google answers a wrong one with HTTP 400, as it does a bad request. */
    fun isKeyRefused(body: String): Boolean = detailsOf(body).any { (it["reason"] as? String)?.startsWith(KEY_REASON) == true }

    private fun refusalOf(answer: Map<*, *>): Outcome.Failure {
        val reason = (answer["promptFeedback"] as? Map<*, *>)?.get("blockReason") as? String ?: return unreadable()

        return Outcome.Failure("Google refused to write down a piece of the audio ($reason).")
    }

    private fun unreadable() = Outcome.Failure("The answer of Google could not be read.")

    private fun detailsOf(body: String): List<Map<*, *>> = objectsOf(errorOf(body)?.get("details"))

    private fun objectsOf(value: Any?): List<Map<*, *>> = (value as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()

    private const val FINISHED = "STOP"
    private const val PER_DAY = "PerDay"
    private const val KEY_REASON = "API_KEY_"
}
