package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.translation.JsonReader
import java.util.Base64

/**
 * The texts of one page in an answer: [written] as on the page, and [corrected] with the writer's mistakes corrected,
 * which is null when that was not asked for.
 */
internal class Transcript(
    val written: String,
    val corrected: Outcome<String>? = null,
    /** The id of the model that answered, when the answer says it. */
    val model: String? = null,
)

/** A finished answer: its text, which may be empty, and the id of the model it says it is from. */
internal class ClaudeAnswer(
    val text: String,
    val model: String?,
)

/** The two bodies of a Claude Messages API call that reads one page: what is asked, and what the answer says. */
internal object ClaudeMessages {
    private const val SYSTEM_PROMPT = "You transcribe images of text."
    private const val NO_TEXT_PROMPT = "If the image holds no text, reply with nothing."
    private const val PROMPT =
        "Transcribe all the text in this image, handwritten or printed, exactly as written, keeping the line breaks. " +
            "Do not correct spelling or grammar, do not add, drop or reorder words. Reply with the text only. " +
            NO_TEXT_PROMPT

    /** The line between the two texts; a page is unlikely to hold it, unlike a plain row of signs. */
    const val CORRECTED_MARK = "=== corrected ==="

    private const val CORRECTING_PROMPT =
        "First transcribe all the text in this image, handwritten or printed, exactly as written, keeping the line " +
            "breaks, mistakes included. Then write a line containing only " + CORRECTED_MARK + " and after it the same " +
            "text with obvious spelling, grammar and missing-letter mistakes of the writer corrected. In the second " +
            "text change nothing else: keep every sentence, its order, its line and its meaning. Reply with the two " +
            "texts only. " + NO_TEXT_PROMPT

    const val NO_CORRECTION = "Anthropic sent no corrected text. This is the text as written."

    /** Room for the thinking and the text, twice over when it is corrected; a fixture page took under 1500 tokens a text. */
    private const val MAX_TOKENS = 16_000

    fun request(model: OnlineModel, jpeg: ByteArray, correct: Boolean): String {
        val source = mapOf("type" to "base64", "media_type" to "image/jpeg", "data" to Base64.getEncoder().encodeToString(jpeg))
        val prompt = if (correct) CORRECTING_PROMPT else PROMPT
        val content = listOf(mapOf("type" to "image", "source" to source), mapOf("type" to "text", "text" to prompt))

        val body =
            buildMap {
                put("model", model.id)
                put("max_tokens", MAX_TOKENS)
                put("system", SYSTEM_PROMPT)
                put("output_config", mapOf("effort" to ClaudeModels.readingEffort(model)))
                // A request that the model's classifiers decline is answered by the model Anthropic names for the case.
                if (ClaudeModels.hasFallback(model)) {
                    put("fallbacks", "default")
                }
                put("messages", listOf(mapOf("role" to "user", "content" to content)))
            }

        return JsonWriter.write(body)
    }

    /**
     * What the answer in [body] says the page holds; [correct] must be what the [request] was made with. Only a finished
     * answer with a text as written is a reading: a declined, cut or empty one, or one that ended in another way, is a
     * failure with a message for the user. A missing corrected text leaves the reading usable ([Transcript.corrected]).
     */
    fun transcriptOf(body: String, correct: Boolean): Outcome<Transcript> =
        answerOf(body, ::problemWith).flatMap { answer ->
            val transcript = if (correct) split(answer.text, answer.model) else Transcript(answer.text, model = answer.model)
            if (transcript.written.isEmpty()) {
                Outcome.Failure(OnDeviceOcrEngine.NO_TEXT)
            } else {
                Outcome.Success(transcript)
            }
        }

    /** The message of an error answer; null when [body] holds none. */
    fun errorMessageOf(body: String): String? {
        val answer = (JsonReader.parse(body) as? Outcome.Success)?.value as? Map<*, *>
        val error = answer?.get("error") as? Map<*, *>

        return error?.get("message") as? String
    }

    /**
     * A finished answer with its text trimmed. [problemWith] gives the message for a stop reason that is not a finished
     * answer, and null for a finished one.
     */
    fun answerOf(body: String, problemWith: (String?) -> String?): Outcome<ClaudeAnswer> {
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

        return Outcome.Success(ClaudeAnswer(text, answer["model"] as? String))
    }

    /** The two texts of [answer], at the first line that is the [CORRECTED_MARK]. */
    private fun split(answer: String, model: String?): Transcript {
        val lines = answer.lines()
        val mark = lines.indexOfFirst(::isCorrectedMark)
        if (mark < 0) {
            return Transcript(answer, Outcome.Failure(NO_CORRECTION), model)
        }

        val written = lines.take(mark).joinToString("\n").trim()
        val corrected = lines.drop(mark + 1).joinToString("\n").trim()
        if (corrected.isEmpty()) {
            return Transcript(written, Outcome.Failure(NO_CORRECTION), model)
        }

        return Transcript(written, Outcome.Success(corrected), model)
    }

    /** A model does not always write the spaces of the mark as asked, so they do not count. */
    private fun isCorrectedMark(line: String): Boolean = withoutSpaces(line).equals(withoutSpaces(CORRECTED_MARK), ignoreCase = true)

    private fun withoutSpaces(text: String): String = text.filterNot { it.isWhitespace() }

    private fun problemWith(stopReason: String?): String? =
        when (stopReason) {
            FINISHED -> null
            "refusal" -> "Anthropic declined to read this image."
            "max_tokens" -> "The page holds more text than the online reader returns at once."
            else -> "Anthropic did not finish reading the image (stop reason: $stopReason)."
        }

    /** The stop reason of a finished answer, for the callers that have their own messages. */
    const val FINISHED = "end_turn"

    private fun unreadable(cause: Throwable?): Outcome.Failure = Outcome.Failure("The answer of Anthropic could not be read.", cause)
}
