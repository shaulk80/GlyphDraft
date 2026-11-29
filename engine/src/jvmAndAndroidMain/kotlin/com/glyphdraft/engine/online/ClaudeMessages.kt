package com.glyphdraft.engine.online

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.translation.JsonReader
import java.util.Base64

/** The two bodies of a Claude Messages API call that reads one page: what is asked, and what the answer says. */
internal object ClaudeMessages {
    private const val SYSTEM_PROMPT = "You transcribe images of text."
    private const val PROMPT =
        "Transcribe all the text in this image, handwritten or printed, exactly as written, keeping the line breaks. " +
            "Do not correct spelling or grammar, do not add, drop or reorder words. Reply with the text only. " +
            "If the image holds no text, reply with nothing."

    /** The setting the model was chosen with: more effort did not read better. */
    private const val EFFORT = "low"

    /** Room for the thinking and the text; the longest fixture page took under 1500 tokens. */
    private const val MAX_TOKENS = 16_000

    private const val FINISHED = "end_turn"

    fun request(model: String, jpeg: ByteArray): String {
        val source = mapOf("type" to "base64", "media_type" to "image/jpeg", "data" to Base64.getEncoder().encodeToString(jpeg))
        val content = listOf(mapOf("type" to "image", "source" to source), mapOf("type" to "text", "text" to PROMPT))

        return JsonWriter.write(
            mapOf(
                "model" to model,
                "max_tokens" to MAX_TOKENS,
                "system" to SYSTEM_PROMPT,
                "output_config" to mapOf("effort" to EFFORT),
                // A request that the model's classifiers decline is answered by the model Anthropic names for the case.
                "fallbacks" to "default",
                "messages" to listOf(mapOf("role" to "user", "content" to content)),
            ),
        )
    }

    /**
     * The text of the answer in [body], trimmed. Only a finished answer with text is a reading: a declined, cut or empty
     * one, or one that ended in another way, is a failure with a message for the user.
     */
    fun textOf(body: String): Outcome<String> {
        val answer =
            when (val parsed = JsonReader.parse(body)) {
                is Outcome.Failure -> return unreadable(parsed.cause)
                is Outcome.Success -> parsed.value as? Map<*, *> ?: return unreadable(null)
            }

        // The stop reason first: the content of a declined or cut answer is not a reading.
        val problem = problemWith(answer["stop_reason"] as? String)
        if (problem != null) {
            return Outcome.Failure(problem)
        }

        val blocks = answer["content"] as? List<*> ?: return unreadable(null)
        val text =
            blocks
                .filterIsInstance<Map<*, *>>()
                .filter { it["type"] == "text" }
                .joinToString("") { it["text"] as? String ?: "" }
                .replace("\r\n", "\n")
                .trim()
        if (text.isEmpty()) {
            return Outcome.Failure(OnDeviceOcrEngine.NO_TEXT)
        }

        return Outcome.Success(text)
    }

    /** The message of an error answer; null when [body] holds none. */
    fun errorMessageOf(body: String): String? {
        val answer = (JsonReader.parse(body) as? Outcome.Success)?.value as? Map<*, *>
        val error = answer?.get("error") as? Map<*, *>

        return error?.get("message") as? String
    }

    private fun problemWith(stopReason: String?): String? =
        when (stopReason) {
            FINISHED -> null
            "refusal" -> "Anthropic declined to read this image."
            "max_tokens" -> "The page holds more text than the online reader returns at once."
            else -> "Anthropic did not finish reading the image (stop reason: $stopReason)."
        }

    private fun unreadable(cause: Throwable?): Outcome.Failure = Outcome.Failure("The answer of Anthropic could not be read.", cause)
}
