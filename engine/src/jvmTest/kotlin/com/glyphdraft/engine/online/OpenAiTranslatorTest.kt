package com.glyphdraft.engine.online

import com.glyphdraft.core.AnswerEnd
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.OnlineProblem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenAiTranslatorTest : OnlineTranslatorContract() {
    override val vendor = "OpenAI"
    override val keyName = "OpenAI"
    override val serviceId = OnlineRecognizerList.OpenAi.id
    override val modelName = "GPT-6.1 Terra"

    override fun translator(keys: ApiKeyStore, url: String) = openAiTranslator(keys, url)

    override fun finished(text: String) = openAiFinished(text)

    @Test
    fun oneRequestAsksTheModelToTranslateTheMarkedLinesAndToKeepNothing() {
        server.answer(finished("[1] Hallo"))

        translate("Hello")

        val request = server.requests.single()
        assertEquals("POST /v1/responses", "${request.method} ${request.path}")
        assertEquals("Bearer $KEY", request.headers["authorization"])
        val body = jsonOf(request.body)
        assertEquals(
            listOf("gpt-6.1-terra", 32000.0, mapOf("effort" to "low"), false),
            listOf("model", "max_output_tokens", "reasoning", "store").map { body[it] },
        )
        val system = body["instructions"] as String
        assertTrue(system.startsWith("You translate text from English to German."), system)
        val content = openAiContentOf(body).single()
        assertEquals("input_text", content["type"])
        assertEquals("Translate the text below from English to German.\n<text>\n[1] Hello\n</text>", content["text"])
    }

    @Test
    fun anAnswerThatIsNotAFinishedTranslationIsAFailureWithoutAnotherRequest() {
        val refusal = """"output":[{"type":"message","content":[{"type":"refusal","refusal":"No."}]}]"""
        val cut = """"status":"incomplete","incomplete_details":"""
        val cases =
            mapOf(
                """{"status":"completed",$refusal}""" to OnlineProblem.TextNotTranslated("OpenAI", AnswerEnd.Declined),
                """{$cut{"reason":"max_output_tokens"}}""" to OnlineProblem.TextNotTranslated(vendor, AnswerEnd.TooLong),
                """{"status":"failed","output":[]}""" to OnlineProblem.TextNotTranslated("OpenAI", AnswerEnd.Other("failed")),
            )

        for ((body, message) in cases) {
            server.answer(FakeServer.Answer(200, body))

            assertEquals(message, failure(translate("Hello")), "answer $body")
        }
        assertEquals(cases.size, server.requests.size)
    }
}
