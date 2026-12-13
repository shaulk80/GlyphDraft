package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.translation.JsonReader
import java.util.Base64

/** The bodies of the calls to the Claude Messages API: what is asked, and what the answer says. */
internal object ClaudeMessages {
    /** Room for the thinking and the text, twice over when it is corrected; a fixture page took under 1500 tokens a text. */
    private const val READING_MAX_TOKENS = 16_000

    /** A part of at most [TranslationChunks.MAX_CHARACTERS] characters needs under 10,000 tokens; the rest is room for thinking. */
    private const val TRANSLATION_MAX_TOKENS = 32_000

    /** The setting the model was chosen with: more effort cost twice the time and was not needed with the markers. */
    private const val TRANSLATION_EFFORT = "low"

    /** The stop reason of a finished answer. */
    private const val FINISHED = "end_turn"

    fun readingRequest(model: OnlineModel, prompt: ModelPrompt, jpeg: ByteArray): String {
        val source = mapOf("type" to "base64", "media_type" to "image/jpeg", "data" to Base64.getEncoder().encodeToString(jpeg))
        val content = listOf(mapOf("type" to "image", "source" to source), mapOf("type" to "text", "text" to prompt.user))

        return request(model, READING_MAX_TOKENS, ClaudeModels.readingEffort(model), prompt.system, content)
    }

    fun translationRequest(model: OnlineModel, prompt: ModelPrompt): String =
        request(model, TRANSLATION_MAX_TOKENS, TRANSLATION_EFFORT, prompt.system, prompt.user)

    private fun request(model: OnlineModel, maxTokens: Int, effort: String, system: String, content: Any): String {
        val body =
            buildMap {
                put("model", model.id)
                put("max_tokens", maxTokens)
                put("system", system)
                put("output_config", mapOf("effort" to effort))
                // A request that the model's classifiers decline is answered by the model Anthropic names for the case.
                if (ClaudeModels.hasFallback(model)) {
                    put("fallbacks", "default")
                }
                put("messages", listOf(mapOf("role" to "user", "content" to content)))
            }

        return JsonWriter.write(body)
    }

    /**
     * The answer in [body] to a request to [model]. Only a finished one is a success: a declined or cut one, or one that
     * ended in another way, is a failure with the message that [problemOf] has for it.
     */
    fun answerOf(body: String, model: OnlineModel, problemOf: (AnswerEnd) -> String): Outcome<ModelAnswer> {
        val answer =
            when (val parsed = JsonReader.parse(body)) {
                is Outcome.Failure -> return unreadable(parsed.cause)
                is Outcome.Success -> parsed.value as? Map<*, *> ?: return unreadable(null)
            }

        // The stop reason first: the content of a declined or cut answer is not a reading.
        val end = endOf(answer["stop_reason"] as? String)
        if (end != null) {
            return Outcome.Failure(problemOf(end))
        }

        val blocks = answer["content"] as? List<*> ?: return unreadable(null)
        val text =
            blocks
                .filterIsInstance<Map<*, *>>()
                .filter { it["type"] == "text" }
                .joinToString("") { it["text"] as? String ?: "" }

        return Outcome.Success(ModelAnswer(text, ClaudeModels.nameOfAnswer(answer["model"] as? String, model)))
    }

    /** Null for a finished answer. */
    private fun endOf(stopReason: String?): AnswerEnd? =
        when (stopReason) {
            FINISHED -> null
            "refusal" -> AnswerEnd.Declined
            "max_tokens" -> AnswerEnd.TooLong
            else -> AnswerEnd.Other(stopReason)
        }

    private fun unreadable(cause: Throwable?): Outcome.Failure = unreadableAnswer(ClaudeClient.VENDOR, cause)
}
