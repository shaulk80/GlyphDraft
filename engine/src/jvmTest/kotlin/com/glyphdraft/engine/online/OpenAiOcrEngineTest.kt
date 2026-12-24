package com.glyphdraft.engine.online

import com.glyphdraft.core.AnswerEnd
import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.ocr.AwtImageDecoder
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpenAiOcrEngineTest : OnlineReaderContract() {
    override val vendor = "OpenAI"
    override val keyName = "OpenAI"
    override val serviceId = OnlineRecognizerList.OpenAi.id
    override val modelName = "GPT-6.2 Sol"

    override fun engine(keys: ApiKeyStore) =
        openAiOcrEngine(AwtImageDecoder(), AwtJpegEncoder(), keys, TextLanguageDetector(), server.url)

    override fun finished(text: String, model: String?) = openAiFinished(text, model)

    override fun promptOf(body: Map<*, *>) = openAiContentOf(body)[1]["text"] as String

    @Test
    fun oneRequestAsksTheModelToTranscribeTheImageAndToKeepNothing() {
        server.answer(finished("Hello"))

        read()

        val request = server.requests.single()
        assertEquals("POST /v1/responses", "${request.method} ${request.path}")
        assertEquals(
            listOf("Bearer $KEY", "application/json", "GlyphDraft"),
            listOf("authorization", "content-type", "user-agent").map { request.headers[it] },
        )
        val body = jsonOf(request.body)
        assertEquals(
            listOf("gpt-6.2-sol", 16000.0, mapOf("effort" to "low"), false, "You transcribe images of text."),
            listOf("model", "max_output_tokens", "reasoning", "store", "instructions").map { body[it] },
        )
        val content = openAiContentOf(body)
        assertEquals(listOf("input_image", "input_text"), content.map { it["type"] })
        assertEquals("original", content[0]["detail"])
        assertTrue(promptOf(body).startsWith("Transcribe all the text in this image"))
        val url = content[0]["image_url"] as String
        assertTrue(url.startsWith("data:image/jpeg;base64,"), url.take(40))
        val sent = ImageIO.read(Base64.getDecoder().decode(url.substringAfter(',')).inputStream())
        assertEquals(400 to 100, sent.width to sent.height)
    }

    @Test
    fun theTextPartsOfTheMessagesAreTheTextOfThePage() {
        val output =
            """[{"type":"reasoning","content":[{"type":"output_text","text":"not this"}]},""" +
                """{"type":"message","content":[{"type":"output_text","text":"one "},{"type":"output_text","text":"two"}]}]"""
        server.answer(FakeServer.Answer(200, """{"status":"completed","output":$output}"""))

        assertEquals("one two", success(read()).text)
    }

    @Test
    fun theReadingNamesTheModelThatTheAnswerSaysItIsFrom() {
        // the model of the answer, the name that is kept with the reading
        val cases = listOf("gpt-6.2-sol" to "GPT-6.2 Sol", "gpt-6.2-sol-2026-11-01" to "gpt-6.2-sol-2026-11-01", null to "GPT-6.2 Sol")

        for ((answered, name) in cases) {
            server.answer(finished("Hello", answered))

            assertEquals(name, success(read()).onlineModel, "answered by $answered")
        }
    }

    @Test
    fun anAnswerThatIsNotAFinishedReadingIsAFailure() {
        val half = """"output":[{"type":"message","content":[{"type":"output_text","text":"half a page"}]}]"""
        val refusal = """"output":[{"type":"message","content":[{"type":"refusal","refusal":"No."}]}]"""
        val cut = """"status":"incomplete","incomplete_details":"""
        val declined = OnlineProblem.ImageNotRead("OpenAI", AnswerEnd.Declined)
        val cases =
            mapOf(
                """{"status":"completed",$refusal}""" to declined,
                """{$cut{"reason":"content_filter"},$half}""" to declined,
                """{$cut{"reason":"max_output_tokens"},$half}""" to OnlineProblem.ImageNotRead(vendor, AnswerEnd.TooLong),
                """{$cut{"reason":"other"},$half}""" to OnlineProblem.ImageNotRead(vendor, AnswerEnd.Other("other")),
                """{"status":"failed","output":[]}""" to OnlineProblem.ImageNotRead(vendor, AnswerEnd.Other("failed")),
                """{$half}""" to OnlineProblem.ImageNotRead(vendor, AnswerEnd.Other(null)),
                """{"status":"completed"}""" to UNREADABLE,
                "[1]" to UNREADABLE,
                "<html>" to UNREADABLE,
            )

        for ((body, message) in cases) {
            server.answer(FakeServer.Answer(200, body))

            assertEquals(message, failure(read()), "answer $body")
        }
        assertEquals(cases.size, server.requests.size)
    }

    @Test
    fun anErrorStatusIsAFailureThatSaysWhatToDo() {
        val cases =
            listOf(
                Triple(401, "", OnlineProblem.KeyRefused("OpenAI")),
                Triple(400, """{"error":{"message":"the reason"}}""", OnlineProblem.Rejected("OpenAI", 400, "the reason")),
                Triple(
                    429,
                    """{"error":{"message":"quota","code":"insufficient_quota"}}""",
                    OnlineProblem.NoCredit("OpenAI"),
                ),
            )

        for ((status, body, message) in cases) {
            server.answer(FakeServer.Answer(status, body, mapOf("x-should-retry" to "false")))

            assertEquals(message, failure(read()), "status $status")
        }
    }

    private companion object {
        val UNREADABLE = OnlineProblem.AnswerUnreadable("OpenAI")
    }
}
