package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.translation.JsonReader
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class AnthropicOcrEngineTest {
    private val server = FakeClaudeServer()
    private val keys = FixedKeys(Outcome.Success(KEY))
    private val engine = engine(keys)
    private val page = ImageInput("page.png", png(4000, 1000))

    @AfterTest
    fun close() = server.close()

    @Test
    fun oneRequestAsksTheModelOfTheProviderListToTranscribeTheImage() {
        server.answer(finished("Hello"))

        read()

        val request = server.requests.single()
        assertEquals("POST /v1/messages", "${request.method} ${request.path}")
        assertEquals(
            listOf(KEY, "2026-10-21", "server-side-fallback-2026-07-01", "application/json"),
            listOf("x-api-key", "anthropic-version", "anthropic-beta", "content-type").map { request.headers[it] },
        )
        val body = json(request.body)
        assertEquals("claude-opus-5-5", body["model"])
        assertEquals(16000.0, body["max_tokens"])
        assertEquals(mapOf("effort" to "low"), body["output_config"])
        assertEquals("default", body["fallbacks"])
        val message = (body["messages"] as List<*>).single() as Map<*, *>
        val content = (message["content"] as List<*>).map { it as Map<*, *> }
        assertEquals(listOf("image", "text"), content.map { it["type"] })
        assertTrue((content[1]["text"] as String).startsWith("Transcribe all the text in this image"))
        val source = content[0]["source"] as Map<*, *>
        assertEquals("image/jpeg", source["media_type"])
        val sent = ImageIO.read(Base64.getDecoder().decode(source["data"] as String).inputStream())
        assertEquals(2048 to 512, sent.width to sent.height)
    }

    @Test
    fun theTextBlocksOfTheAnswerAreTheTextOfThePage() {
        val content =
            """[{"type":"thinking","thinking":"x"},{"type":"fallback"},""" +
                """{"type":"text","text":"Мы всегда рады новым участникам,\r\nопыт "},{"type":"text","text":"не нужен.\n"}]"""
        server.answer(FakeClaudeServer.Answer(200, """{"stop_reason":"end_turn","content":$content}"""))

        val result = success(read())

        val expected =
            RecognitionResult(
                text = "Мы всегда рады новым участникам,\nопыт не нужен.",
                language = Language.Russian,
                detected = true,
                runningText = "Мы всегда рады новым участникам, опыт не нужен.",
            )
        assertEquals(expected, result)
    }

    @Test
    fun aRequestForACorrectionAsksForBothTextsAtOnce() {
        server.answer(finished("Hello"))

        read(correct = true)

        val message = (json(server.requests.single().body)["messages"] as List<*>).single() as Map<*, *>
        val prompt = ((message["content"] as List<*>)[1] as Map<*, *>)["text"] as String
        assertTrue(prompt.startsWith("First transcribe all the text in this image"), prompt)
        assertTrue("a line containing only === corrected === and after it" in prompt, prompt)
    }

    @Test
    fun theAnswerIsSplitIntoTheTextAsWrittenAndTheCorrectedOne() {
        val answer = "We are allways glad to see new members,\nno experience is needed.\n\n  === Corrected ===  \n\n" +
            "We are always glad to see new members,\nno experience is needed."
        server.answer(finished(answer))

        val result = success(read(correct = true))

        val corrected =
            PageText(
                "We are always glad to see new members,\nno experience is needed.",
                "We are always glad to see new members, no experience is needed.",
            )
        val expected =
            RecognitionResult(
                text = "We are allways glad to see new members,\nno experience is needed.",
                language = Language.English,
                detected = true,
                runningText = "We are allways glad to see new members, no experience is needed.",
                corrected = Outcome.Success(corrected),
            )
        assertEquals(expected, result)
    }

    @Test
    fun withoutACorrectedTextTheTextAsWrittenIsStillRead() {
        val missing: Outcome<PageText> = Outcome.Failure("Anthropic sent no corrected text. This is the text as written.")
        // answer, text as written
        val cases =
            listOf(
                "I has a dog." to "I has a dog.",
                "I has a dog.\n=== corrected ===" to "I has a dog.",
                "I has a dog.\n=== corrected ===\n \n" to "I has a dog.",
                // The mark counts only on a line of its own.
                "I has a dog. === corrected === I have a dog." to "I has a dog. === corrected === I have a dog.",
            )

        for ((answer, written) in cases) {
            server.answer(finished(answer))

            val result = success(read(correct = true))

            assertEquals(written to missing, result.text to result.corrected, "answer $answer")
        }
    }

    @Test
    fun anAnswerWithNothingAsWrittenIsNoReading() {
        for (answer in listOf("", "=== corrected ===", "=== corrected ===\nI have a dog.")) {
            server.answer(finished(answer))

            assertEquals(OnDeviceOcrEngine.NO_TEXT, failure(read(correct = true)), "answer $answer")
        }
    }

    @Test
    fun withoutAskingForACorrectionTheMarkIsPartOfTheText() {
        val answer = "one\n=== corrected ===\ntwo"
        server.answer(finished(answer))

        val result = success(read())

        assertEquals(answer to null, result.text to result.corrected)
    }

    @Test
    fun theLanguageIsTheHintElseWhatTheTextTells() {
        val cases =
            listOf(
                Triple("שלום לך", null, Language.Hebrew),
                Triple("The first month is free and the tools are here.", null, Language.English),
                Triple("12345", null, Language.English),
                Triple("שלום לך", Language.German, Language.German),
            )

        for ((text, hint, language) in cases) {
            server.answer(finished(text))

            val result = success(read(hint = hint))

            assertEquals(language to (hint == null), result.language to result.detected, "text $text, hint $hint")
        }
    }

    @Test
    fun anAnswerThatIsNotAFinishedReadingIsAFailure() {
        val text = """"content":[{"type":"text","text":"half a page"}]"""
        val cases =
            mapOf(
                """{"stop_reason":"refusal","content":[]}""" to "Anthropic declined to read this image.",
                """{"stop_reason":"max_tokens",$text}""" to "The page holds more text than the online reader returns at once.",
                """{"stop_reason":"pause_turn",$text}""" to "Anthropic did not finish reading the image (stop reason: pause_turn).",
                """{$text}""" to "Anthropic did not finish reading the image (stop reason: null).",
                """{"stop_reason":"end_turn","content":[]}""" to OnDeviceOcrEngine.NO_TEXT,
                """{"stop_reason":"end_turn","content":[{"type":"text","text":" \n"}]}""" to OnDeviceOcrEngine.NO_TEXT,
                """{"stop_reason":"end_turn"}""" to UNREADABLE,
                "[1]" to UNREADABLE,
                "<html>" to UNREADABLE,
                "" to UNREADABLE,
            )

        for ((body, message) in cases) {
            server.answer(FakeClaudeServer.Answer(200, body))

            assertEquals(message, failure(read()), "answer $body")
        }
        assertEquals(cases.size, server.requests.size)
    }

    @Test
    fun anErrorStatusIsAFailureThatSaysWhatToDo() {
        val said = """{"type":"error","error":{"type":"some_error","message":"the reason"}}"""
        val cases =
            listOf(
                ErrorCase(401, said, "Anthropic did not accept the API key. Check the key."),
                ErrorCase(402, said, "Anthropic reports a billing problem with your account: the reason"),
                ErrorCase(400, said, "Anthropic rejected the request (HTTP 400): the reason"),
                ErrorCase(404, "", "Anthropic rejected the request (HTTP 404)"),
                ErrorCase(307, "", "Anthropic rejected the request (HTTP 307)", mapOf("location" to "${server.url}/elsewhere")),
                // The server says that asking again cannot help: a spend limit, for one.
                ErrorCase(429, said, "Anthropic is limiting the requests of your account. Try again later: the reason", mapOf("x-should-retry" to "false")),
                // A long wait is not waited out.
                ErrorCase(529, "", "Anthropic is busy or has a problem (HTTP 529). Try again later.", mapOf("retry-after" to "3600")),
            )

        for (case in cases) {
            server.requests.clear()
            server.answer(FakeClaudeServer.Answer(case.status, case.body, case.headers))

            assertEquals(case.message, failure(read()), "status ${case.status}")
            assertEquals(1, server.requests.size, "status ${case.status}")
        }
    }

    @Test
    fun aBusyServerIsAskedThreeTimesAtMost() {
        val busy = FakeClaudeServer.Answer(529, "", mapOf("retry-after" to "0"))
        val limited = FakeClaudeServer.Answer(429, "", mapOf("retry-after" to "0"))

        server.answer(busy, limited, finished("at last"))
        assertEquals("at last", success(read()).text)
        assertEquals(3, server.requests.size)

        server.requests.clear()
        server.answer(busy, busy, busy, finished("too late"))
        assertEquals("Anthropic is busy or has a problem (HTTP 529). Try again later.", failure(read()))
        assertEquals(3, server.requests.size)
    }

    @Test
    fun nothingIsSentWithoutAUsableKeyOrImage() {
        val broken = "sk-secret\nsecond line"
        val cases =
            listOf(
                Triple(Outcome.Success(null), page, "Enter your Anthropic API key to read online."),
                Triple(Outcome.Failure("Cannot read the stored API key."), page, "Cannot read the stored API key."),
                Triple(
                    Outcome.Success(broken),
                    page,
                    "The Anthropic API key holds characters that a key cannot have. Enter it again.",
                ),
                Triple(Outcome.Success(KEY), ImageInput("notes.txt", "hello".toByteArray()), null),
            )

        for ((key, image, message) in cases) {
            val outcome = runBlocking { engine(FixedKeys(key)).recognize(image, null) }

            val said = failure(outcome)
            if (message != null) {
                assertEquals(message, said)
            }
            assertFalse(broken in outcome.toString())
        }
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun theKeyIsAskedForByTheIdOfTheReader() {
        server.answer(finished("Hello"))

        read()

        assertEquals(listOf(OnlineReaderList.Anthropic.id), keys.asked)
    }

    @Test
    fun anErrorMessageThatRepeatsTheKeyIsShownWithoutIt() {
        server.answer(FakeClaudeServer.Answer(400, """{"error":{"message":"bad header $KEY"}}"""))

        assertEquals("Anthropic rejected the request (HTTP 400): bad header (key)", failure(read()))
    }

    @Test
    fun anUnreachableServerIsAFailure() {
        server.close()

        assertEquals("The online reader did not answer. Check the network connection and try again.", failure(read()))
    }

    @Test
    fun aCancelledReadingDoesNotWaitForTheAnswer() {
        server.answer(FakeClaudeServer.Answer(200, "", stalls = true))

        runBlocking {
            val reading = launch(Dispatchers.Default) { engine.recognize(page, null) }
            assertTrue(server.stalled.await(WAIT_SECONDS, TimeUnit.SECONDS))

            withTimeout(WAIT_SECONDS * 1000) { reading.cancelAndJoin() }
        }
    }

    private fun engine(store: ApiKeyStore) = AnthropicOcrEngine(AwtImageDecoder(), AwtJpegEncoder(), store, TextLanguageDetector(), server.url)

    private fun read(hint: Language? = null, correct: Boolean = false): Outcome<RecognitionResult> =
        runBlocking { engine.recognize(page, hint, correct) }

    private fun success(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Success<RecognitionResult>>(outcome, "$outcome").value

    private fun failure(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Failure>(outcome, "$outcome").message

    private fun finished(text: String): FakeClaudeServer.Answer {
        val body = mapOf("stop_reason" to "end_turn", "content" to listOf(mapOf("type" to "text", "text" to text)))
        return FakeClaudeServer.Answer(200, JsonWriter.write(body))
    }

    private fun json(text: String): Map<*, *> = (JsonReader.parse(text) as Outcome.Success).value as Map<*, *>

    private fun png(width: Int, height: Int): ByteArray {
        val bytes = ByteArrayOutputStream()
        ImageIO.write(BufferedImage(width, height, BufferedImage.TYPE_INT_RGB), "png", bytes)
        return bytes.toByteArray()
    }

    private class ErrorCase(val status: Int, val body: String, val message: String, val headers: Map<String, String> = emptyMap())

    private class FixedKeys(private val outcome: Outcome<String?>) : ApiKeyStore {
        val asked = ArrayList<String>()

        override suspend fun load(readerId: String): Outcome<String?> {
            asked.add(readerId)
            return outcome
        }

        override suspend fun save(readerId: String, key: String): Outcome<Unit> = Outcome.Failure("not used")

        override suspend fun remove(readerId: String): Outcome<Unit> = Outcome.Failure("not used")
    }

    private companion object {
        const val KEY = "sk-ant-test-key"
        const val UNREADABLE = "The answer of Anthropic could not be read."
        const val WAIT_SECONDS = 10L
    }
}
