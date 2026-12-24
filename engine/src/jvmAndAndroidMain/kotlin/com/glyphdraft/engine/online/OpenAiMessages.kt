package com.glyphdraft.engine.online

import com.glyphdraft.core.AnswerEnd
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import java.util.Base64

/** The bodies of the calls to the Responses API of OpenAI: what is asked, and what the answer says. */
internal object OpenAiMessages {
    /** Room for the reasoning and the text, as for the other services (decision 0052). */
    private const val READING_MAX_TOKENS = 16_000
    private const val TRANSLATION_MAX_TOKENS = 32_000
    private const val EFFORT = "low"

    private const val FINISHED = "completed"

    fun readingRequest(model: OnlineModel, prompt: ModelPrompt, jpeg: ByteArray): String {
        val url = "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpeg)
        val image = mapOf("type" to "input_image", "image_url" to url, "detail" to "original")
        val content = listOf(image, mapOf("type" to "input_text", "text" to prompt.user))

        return request(model, READING_MAX_TOKENS, prompt.system, content)
    }

    fun translationRequest(model: OnlineModel, prompt: ModelPrompt): String {
        val content = listOf(mapOf("type" to "input_text", "text" to prompt.user))

        return request(model, TRANSLATION_MAX_TOKENS, prompt.system, content)
    }

    /** A request with one message of the user, which holds [content]. */
    private fun request(model: OnlineModel, maxTokens: Int, system: String, content: List<Any>): String {
        val body =
            mapOf(
                "model" to model.id,
                "instructions" to system,
                "input" to listOf(mapOf("role" to "user", "content" to content)),
                "reasoning" to mapOf("effort" to EFFORT),
                "max_output_tokens" to maxTokens,
                // Without it the service keeps the request and the answer for 30 days (decision 0052).
                "store" to false,
            )

        return JsonWriter.write(body)
    }

    /**
     * The answer in [body] to a request to [model]. Only a finished one is a success: a declined or cut one, or one that
     * ended in another way, is a failure with the problem that [problemOf] makes of it.
     */
    fun answerOf(body: String, model: OnlineModel, problemOf: (AnswerEnd) -> Problem): Outcome<ModelAnswer> {
        val answer =
            when (val read = answerObjectOf(OpenAiApi.VENDOR, body)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> read.value
            }
        // The reasoning is an item of the output too, so only the messages count.
        val parts =
            objectsOf(answer["output"])
                .filter { it["type"] == "message" }
                .flatMap { objectsOf(it["content"]) }

        // How it ended first: the content of a declined or cut answer is not a reading.
        val end = endOf(answer, parts)
        if (end != null) {
            return Outcome.Failure(problemOf(end))
        }
        if (answer["output"] !is List<*>) {
            return unreadableAnswer(OpenAiApi.VENDOR)
        }

        val text =
            parts
                .filter { it["type"] == "output_text" }
                .joinToString("") { it["text"] as? String ?: "" }

        return Outcome.Success(ModelAnswer(text, answeredModelName(answer["model"] as? String, model)))
    }

    /** Null for a finished answer. A model that declines finishes its answer, with a refusal in place of the text. */
    private fun endOf(answer: Map<*, *>, parts: List<Map<*, *>>): AnswerEnd? {
        if (parts.any { it["type"] == "refusal" }) {
            return AnswerEnd.Declined
        }

        val status = answer["status"] as? String
        if (status == FINISHED) {
            return null
        }

        val reason = (answer["incomplete_details"] as? Map<*, *>)?.get("reason") as? String

        return when (reason) {
            "max_output_tokens" -> AnswerEnd.TooLong
            "content_filter" -> AnswerEnd.Declined
            else -> AnswerEnd.Other(reason ?: status)
        }
    }
}
