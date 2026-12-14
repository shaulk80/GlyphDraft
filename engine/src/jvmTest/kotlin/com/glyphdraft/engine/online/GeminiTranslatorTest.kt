package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeminiTranslatorTest : OnlineTranslatorContract() {
    override val vendor = "Google"
    override val keyName = "Gemini"
    override val serviceId = OnlineRecognizerList.Gemini.id
    override val modelName = "Gemini 4 Hydrogen"

    override fun translator(keys: ApiKeyStore, url: String) = geminiTranslator(keys, url)

    override fun finished(text: String) = geminiFinished(text)

    @Test
    fun oneRequestAsksTheModelToTranslateTheMarkedLines() {
        server.answer(finished("[1] Hallo"))

        translate("Hello")

        val request = server.requests.single()
        assertEquals("POST /v1beta/models/gemini-4-hydrogen:generateContent", "${request.method} ${request.path}")
        assertEquals(KEY, request.headers["x-goog-api-key"])
        val body = jsonOf(request.body)
        assertEquals(
            mapOf("maxOutputTokens" to 32000.0, "thinkingConfig" to mapOf("thinkingLevel" to "low")),
            body["generationConfig"],
        )
        val system = ((body["systemInstruction"] as Map<*, *>)["parts"] as List<*>).single() as Map<*, *>
        assertTrue((system["text"] as String).startsWith("You translate text from English to German."), "$system")
        assertEquals(
            listOf(mapOf("text" to "Translate the text below from English to German.\n<text>\n[1] Hello\n</text>")),
            geminiPartsOf(body),
        )
    }

    @Test
    fun anAnswerThatIsNotAFinishedTranslationIsAFailureWithoutAnotherRequest() {
        val cases =
            mapOf(
                """{"candidates":[{"finishReason":"SAFETY"}]}""" to "Google declined to translate this text.",
                """{"candidates":[{"finishReason":"MAX_TOKENS"}]}""" to
                    "The text is longer than the online translator returns at once.",
                """{"candidates":[{"finishReason":"RECITATION"}]}""" to
                    "Google stopped translating this text because it is close to a published work.",
                """{"candidates":[{"finishReason":"OTHER"}]}""" to
                    "Google did not finish translating the text (stop reason: OTHER).",
            )

        for ((body, message) in cases) {
            server.answer(FakeServer.Answer(200, body))

            assertEquals(message, failure(translate("Hello")), "answer $body")
        }
        assertEquals(cases.size, server.requests.size)
    }
}
