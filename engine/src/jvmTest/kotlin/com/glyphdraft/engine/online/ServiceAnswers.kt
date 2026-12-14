package com.glyphdraft.engine.online

/** A finished answer of the Responses API of OpenAI that holds [text]. */
internal fun openAiFinished(text: String, model: String? = null): FakeServer.Answer {
    val message = mapOf("type" to "message", "content" to listOf(mapOf("type" to "output_text", "text" to text)))
    val body =
        buildMap {
            put("status", "completed")
            put("output", listOf(message))
            model?.let { put("model", it) }
        }
    return FakeServer.Answer(200, JsonWriter.write(body))
}

/** The content of the one message of a request to the Responses API. */
internal fun openAiContentOf(body: Map<*, *>): List<Map<*, *>> {
    val input = (body["input"] as List<*>).single() as Map<*, *>
    return (input["content"] as List<*>).map { it as Map<*, *> }
}

/** A finished answer of `generateContent` of Gemini that holds [text]. */
internal fun geminiFinished(text: String, model: String? = null): FakeServer.Answer {
    val candidate = mapOf("finishReason" to "STOP", "content" to mapOf("parts" to listOf(mapOf("text" to text))))
    val body =
        buildMap {
            put("candidates", listOf(candidate))
            model?.let { put("modelVersion", it) }
        }
    return FakeServer.Answer(200, JsonWriter.write(body))
}

/** The parts of the one content of a request to `generateContent`. */
internal fun geminiPartsOf(body: Map<*, *>): List<Map<*, *>> {
    val content = (body["contents"] as List<*>).single() as Map<*, *>
    return (content["parts"] as List<*>).map { it as Map<*, *> }
}
