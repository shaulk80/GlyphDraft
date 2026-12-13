package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.ocr.AwtImageDecoder
import java.util.Base64
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GeminiOcrEngineTest : OnlineReaderContract() {
    override val vendor = "Google"
    override val keyName = "Gemini"
    override val serviceId = OnlineRecognizerList.Gemini.id
    override val modelName = "Gemini 4 Hydrogen"

    override fun engine(keys: ApiKeyStore) =
        geminiOcrEngine(AwtImageDecoder(), AwtJpegEncoder(), keys, TextLanguageDetector(), server.url)

    override fun finished(text: String, model: String?): FakeServer.Answer {
        val candidate = mapOf("finishReason" to "STOP", "content" to mapOf("parts" to listOf(mapOf("text" to text))))
        val body =
            buildMap {
                put("candidates", listOf(candidate))
                model?.let { put("modelVersion", it) }
            }
        return FakeServer.Answer(200, JsonWriter.write(body))
    }

    override fun promptOf(body: Map<*, *>) = partsOf(body)[1]["text"] as String

    @Test
    fun oneRequestAsksTheModelToTranscribeTheImage() {
        server.answer(finished("Hello"))

        read()

        val request = server.requests.single()
        assertEquals("POST /v1beta/models/gemini-4-hydrogen:generateContent", "${request.method} ${request.path}")
        assertEquals(
            listOf(KEY, "application/json", "GlyphDraft"),
            listOf("x-goog-api-key", "content-type", "user-agent").map { request.headers[it] },
        )
        val body = jsonOf(request.body)
        assertEquals(mapOf("parts" to listOf(mapOf("text" to "You transcribe images of text."))), body["systemInstruction"])
        assertEquals(
            mapOf("maxOutputTokens" to 16000.0, "thinkingConfig" to mapOf("thinkingLevel" to "low")),
            body["generationConfig"],
        )
        val image = partsOf(body)[0]["inlineData"] as Map<*, *>
        assertEquals("image/jpeg", image["mimeType"])
        val sent = ImageIO.read(Base64.getDecoder().decode(image["data"] as String).inputStream())
        assertEquals(400 to 100, sent.width to sent.height)
        assertTrue(promptOf(body).startsWith("Transcribe all the text in this image"))
    }

    @Test
    fun thePartsThatAreNoThoughtsAreTheTextOfThePage() {
        val parts = """[{"text":"not this","thought":true},{"text":"one "},{"text":"two","thoughtSignature":"x"}]"""
        server.answer(FakeServer.Answer(200, """{"candidates":[{"finishReason":"STOP","content":{"parts":$parts}}]}"""))

        assertEquals("one two", success(read()).text)
    }

    @Test
    fun theReadingNamesTheModelThatTheAnswerSaysItIsFrom() {
        // the model of the answer, the name that is kept with the reading
        val cases = listOf("gemini-4-hydrogen" to "Gemini 4 Hydrogen", "gemini-4-hydrogen-002" to "gemini-4-hydrogen-002")

        for ((answered, name) in cases) {
            server.answer(finished("Hello", answered))

            assertEquals(name, success(read()).onlineModel, "answered by $answered")
        }
    }

    @Test
    fun anAnswerThatIsNotAFinishedReadingIsAFailure() {
        val half = """"content":{"parts":[{"text":"half a page"}]}"""
        val declined = "Google declined to read this image."
        val unfinished = "Google did not finish reading the image (stop reason:"
        val cases =
            mapOf(
                """{"candidates":[{"finishReason":"SAFETY"}]}""" to declined,
                """{"candidates":[{"finishReason":"PROHIBITED_CONTENT",$half}]}""" to declined,
                """{"promptFeedback":{"blockReason":"OTHER"}}""" to declined,
                """{"candidates":[{"finishReason":"MAX_TOKENS",$half}]}""" to
                    "The page holds more text than the online reader returns at once.",
                """{"candidates":[{"finishReason":"RECITATION"}]}""" to
                    "Google stopped reading this image because its text is close to a published work.",
                """{"candidates":[{"finishReason":"OTHER",$half}]}""" to "$unfinished OTHER).",
                """{"candidates":[{$half}]}""" to "$unfinished null).",
                """{"candidates":[]}""" to UNREADABLE,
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
        val wrongKey = """{"error":{"message":"bad","details":[{"reason":"API_KEY_INVALID"}]}}"""
        val daily =
            """{"error":{"details":[{"violations":[{"quotaId":"RequestsPerDayPerProject"}]},{"retryDelay":"3600s"}]}}"""
        val cases =
            listOf(
                Triple(400, wrongKey, "Google did not accept the API key. Check the key."),
                Triple(400, """{"error":{"message":"the reason"}}""", "Google rejected the request (HTTP 400): the reason"),
                Triple(
                    429,
                    daily,
                    "Google reports that your key has reached its limit for the day. Try again tomorrow, or use a paid key.",
                ),
            )

        for ((status, body, message) in cases) {
            server.requests.clear()
            server.answer(FakeServer.Answer(status, body))

            assertEquals(message, failure(read()), "status $status")
            assertEquals(1, server.requests.size, "status $status")
        }
    }

    @Test
    fun aLimitThatPassesSoonIsWaitedOutAsTheBodyOfTheAnswerSays() {
        val soon = """{"error":{"details":[{"retryDelay":"0s"}]}}"""
        server.answer(FakeServer.Answer(429, soon), finished("Hello"))

        assertEquals("Hello", success(read()).text)
        assertEquals(2, server.requests.size)
    }

    private fun partsOf(body: Map<*, *>): List<Map<*, *>> {
        val content = (body["contents"] as List<*>).single() as Map<*, *>
        return (content["parts"] as List<*>).map { it as Map<*, *> }
    }

    private companion object {
        const val UNREADABLE = "The answer of Google could not be read."
    }
}
