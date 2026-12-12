package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

/** What differs for Gemini; what every online recognizer does is tested with [OpenAiSpeechRecognizerTest]. */
class GeminiSpeechRecognizerTest {
    private val server = FakeServer()

    @AfterTest
    fun close() = server.close()

    @Test
    fun theRequestCarriesTheKeyTheSoundAndTheChosenLanguage() {
        for (hint in listOf(null, Language.Hebrew)) {
            server.requests.clear()
            server.answer(heard("words"))

            success(recognize(hint))

            val request = server.requests.single()
            assertEquals("POST /v1beta/models/gemini-transcribe-1:generateContent", "${request.method} ${request.path}")
            assertEquals(KEY, request.headers["x-goog-api-key"])
            assertEquals("application/json", request.headers["content-type"])
            val sound = "\"inlineData\":{\"mimeType\":\"audio/wav\",\"data\":\"UklGR"
            assertTrue(request.body.startsWith("{\"contents\":[{\"parts\":[{$sound"), request.body.take(120))
            val language = "\"generationConfig\":{\"audioTranscriptionConfig\":{\"languageCodes\":[\"he\"]}}"
            assertEquals(hint != null, language in request.body)
            assertEquals(hint != null, "generationConfig" in request.body)
        }
    }

    @Test
    fun theTextIsThatOfAllPartsAndTheLanguageTheFirstThatTheAppKnows() {
        val cases =
            listOf(
                AnswerCase(finished(part("Привет ", "ru-RU"), part("всем", "ru-RU")), "Привет всем", Language.Russian),
                AnswerCase(finished(part("Привет ", "uk"), part("всем", "de")), "Привет всем", Language.German),
                // Nothing said: no parts, or no content at all.
                AnswerCase(finished(), "", Language.English),
                AnswerCase("""{"candidates":[{"finishReason":"STOP"}]}""", "", Language.English),
            )

        for (case in cases) {
            server.answer(FakeServer.Answer(200, case.body))

            val result = success(recognize())

            assertEquals(case.text, result.text, case.body)
            assertEquals(case.language, result.language, case.body)
        }
    }

    @Test
    fun anAnswerThatIsNoFinishedReadingIsAFailure() {
        val cut = """{"candidates":[{"finishReason":"MAX_TOKENS","content":{"parts":[{"text":"half"}]}}]}"""
        val cases =
            listOf(
                ErrorCase(200, cut, "Google did not finish writing down a piece of the audio (MAX_TOKENS)."),
                ErrorCase(200, """{"candidates":[{}]}""", "Google did not finish writing down a piece of the audio (no reason given)."),
                ErrorCase(200, """{"promptFeedback":{"blockReason":"OTHER"}}""", "Google refused to write down a piece of the audio (OTHER)."),
                ErrorCase(200, "{}", "The answer of Google could not be read."),
                ErrorCase(200, "not JSON", "The answer of Google could not be read."),
            )

        check(cases)
    }

    @Test
    fun anErrorStatusIsAFailureThatSaysWhatToDo() {
        val said = """{"error":{"message":"the reason"}}"""
        val wrongKey = error("API key not valid.", """{"reason":"API_KEY_INVALID"}""")
        val perDay = error("Quota exceeded", quota("GenerateRequestsPerDayPerProjectPerModel-FreeTier"), retry("82376s"))
        val perMinute = error("Quota exceeded", quota("GenerateRequestsPerMinutePerProjectPerModel-FreeTier"), retry("75s"))
        val refused = "Google did not accept the API key. Check the key."
        val cases =
            listOf(
                ErrorCase(400, wrongKey, refused),
                ErrorCase(403, said, refused),
                ErrorCase(400, said, "Google rejected the request (HTTP 400): the reason"),
                ErrorCase(400, """{"error":{"message":"bad $KEY"}}""", "Google rejected the request (HTTP 400): bad (key)"),
                // Both ask to wait longer than a minute, so neither is sent again.
                ErrorCase(429, perDay, "Google reports that your key has reached its limit for the day. Try again tomorrow, or use a paid key."),
                ErrorCase(429, perMinute, "Google is limiting the requests of your account. Try again later."),
            )

        check(cases)
    }

    @Test
    fun aServerThatIsBusyOrAsksToWaitAShortTimeIsAskedAgain() {
        val cases =
            listOf(
                FakeServer.Answer(429, error("Quota exceeded", retry("0.1s"))),
                FakeServer.Answer(503, error("high demand", retry("0.1s"))),
            )

        for (first in cases) {
            server.requests.clear()
            // Four refusals and then the answer: the service is asked five times.
            server.answer(first, first, first, first, heard("words"))

            assertEquals("words", success(recognize()).text, "status ${first.status}")
            assertEquals(5, server.requests.size, "status ${first.status}")
        }
    }

    @Test
    fun nothingIsSentWithoutAKey() {
        val message = failure(recognize(key = null))

        assertEquals("Enter your Gemini API key to write down speech online.", message)
        assertTrue(server.requests.isEmpty())
    }

    private fun check(cases: List<ErrorCase>) {
        for (case in cases) {
            server.requests.clear()
            server.answer(FakeServer.Answer(case.status, case.body))

            assertEquals(case.message, failure(recognize()), case.body)
            assertEquals(1, server.requests.size, case.body)
        }
    }

    private fun recognize(hint: Language? = null, key: String? = KEY): Outcome<RecognitionResult> =
        runBlocking { geminiSpeechRecognizer(EnvironmentKey(key), decoderOf(tone(seconds = 2)), server.url).recognize(INPUT, hint) }

    private fun heard(text: String) = FakeServer.Answer(200, finished(part(text, "en")))

    private fun part(text: String, language: String) = """{"text":"$text","audioTranscription":{"languageCode":"$language"}}"""

    private fun finished(vararg parts: String): String =
        """{"candidates":[{"content":{"parts":[${parts.joinToString(",")}]},"finishReason":"STOP"}]}"""

    private fun error(message: String, vararg details: String): String =
        """{"error":{"message":"$message","details":[${details.joinToString(",")}]}}"""

    private fun quota(id: String) = """{"violations":[{"quotaId":"$id"}]}"""

    private fun retry(delay: String) = """{"retryDelay":"$delay"}"""

    private fun success(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Success<RecognitionResult>>(outcome, "$outcome").value

    private fun failure(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Failure>(outcome, "$outcome").message

    private class AnswerCase(val body: String, val text: String, val language: Language)

    private class ErrorCase(val status: Int, val body: String, val message: String)

    private companion object {
        const val KEY = "gemini-test-key"
    }
}
