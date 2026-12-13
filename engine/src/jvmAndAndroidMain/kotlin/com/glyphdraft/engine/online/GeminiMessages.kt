package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import java.util.Base64

/** The bodies of the calls to `generateContent` of Gemini: what is asked, and what the answer says. */
internal object GeminiMessages {
    /** A speech model takes the audio alone: there is no prompt. */
    fun speechRequest(wav: ByteArray, languageHint: Language?): String {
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
        val answer = jsonObjectOf(body) ?: return unreadableAnswer(GeminiApi.VENDOR)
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

    private fun refusalOf(answer: Map<*, *>): Outcome.Failure {
        val reason = (answer["promptFeedback"] as? Map<*, *>)?.get("blockReason") as? String ?: return unreadableAnswer(GeminiApi.VENDOR)

        return Outcome.Failure("Google refused to write down a piece of the audio ($reason).")
    }

    private const val FINISHED = "STOP"
}
