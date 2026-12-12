package com.glyphdraft.engine.online

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.engine.speech.AudioDecoder
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.Signals
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

class OpenAiSpeechRecognizerTest {
    private val server = FakeServer()

    @AfterTest
    fun close() = server.close()

    @Test
    fun theRequestCarriesTheKeyTheModelTheSoundAndTheChosenLanguage() {
        for (hint in listOf(null, Language.Hebrew)) {
            server.requests.clear()
            server.answer(heard("words"))

            success(recognize(tone(seconds = 2), hint))

            val request = server.requests.single()
            assertEquals("POST /v1/audio/transcriptions", "${request.method} ${request.path}")
            assertEquals("Bearer $KEY", request.headers["authorization"])
            assertTrue(request.headers.getValue("content-type").startsWith("multipart/form-data; boundary="))
            assertEquals("gpt-transcribe", field(request, "model"))
            assertEquals(hint?.code, field(request, "languages[]"))
            assertTrue("filename=\"audio.wav\"" in request.body)
            // The 2 s as 16 bit samples, and little around them: nothing of the user's file goes along.
            assertTrue(request.bytes.size in 64_000..65_000, "${request.bytes.size} bytes")
        }
    }

    @Test
    fun aLongRecordingGoesInPiecesAndTheirTextsAreJoinedInOrder() {
        server.answer(heard("The first part."), heard(" The second part. "), heard("The third."))
        val progress = ArrayList<SpeechProgress>()

        val result = success(recognize(tone(seconds = 150), onProgress = { progress.add(it) }))

        assertEquals("The first part. The second part. The third.", result.text)
        assertEquals(3, server.requests.size)
        assertTrue(server.requests.all { it.bytes.size < 61 * 32_000 })
        assertEquals(Duration.ZERO, progress.first().done)
        assertTrue(progress.zipWithNext().all { (a, b) -> a.done <= b.done }, "$progress")
        assertEquals(SpeechProgress(150.seconds, 150.seconds), progress.last())
    }

    @Test
    fun theLanguageIsTheHintOrWhatMostTextWasHeardInOrWhatTheTextShows() {
        val cases =
            listOf(
                // The hint wins, whatever the service names.
                LanguageCase(Language.German, listOf(heard("Привет всем", "ru")), Language.German),
                LanguageCase(null, listOf(heard("Привет всем", "ru")), Language.Russian),
                LanguageCase(null, listOf(heard("Ja.", "de"), heard("This is the longer piece.", "en")), Language.English),
                LanguageCase(null, listOf(heard("你好", "zh-CN")), Language.Chinese),
                // Not sure, or a language the app does not know: the text is judged.
                LanguageCase(null, listOf(heard("שלום לכולם")), Language.Hebrew),
                LanguageCase(null, listOf(heard("Привет всем", "uk")), Language.Russian),
                LanguageCase(null, listOf(heard("")), Language.English),
            )

        for (case in cases) {
            server.answer(*case.answers.toTypedArray())

            val result = success(recognize(tone(seconds = if (case.answers.size == 1) 2 else 90), case.hint))

            assertEquals(case.language, result.language, "$case")
            assertEquals(case.hint == null, result.detected, "$case")
        }
    }

    @Test
    fun aRecordingWithoutSoundIsNotSentAndHasNoText() {
        val result = success(recognize(FloatArray(RATE * 5)))

        assertEquals("", result.text)
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun anErrorStatusIsAFailureThatSaysWhatToDo() {
        val said = """{"error":{"message":"the reason","code":"some_code"}}"""
        val noCredit = """{"error":{"message":"You exceeded your current quota","code":"insufficient_quota"}}"""
        val cases =
            listOf(
                ErrorCase(401, said, "OpenAI did not accept the API key. Check the key."),
                ErrorCase(400, said, "OpenAI rejected the request (HTTP 400): the reason"),
                ErrorCase(400, """{"error":{"message":"bad $KEY"}}""", "OpenAI rejected the request (HTTP 400): bad (key)"),
                ErrorCase(429, said, "OpenAI is limiting the requests of your account. Try again later: the reason"),
                ErrorCase(429, noCredit, "OpenAI reports that your account has no credit left. Check the billing of your account."),
                ErrorCase(503, "", "OpenAI is busy or has a problem (HTTP 503). Try again later."),
                ErrorCase(200, "not JSON", "The answer of OpenAI could not be read."),
                ErrorCase(200, """{"usage":{}}""", "The answer of OpenAI could not be read."),
            )

        for (case in cases) {
            server.requests.clear()
            server.answer(FakeServer.Answer(case.status, case.body, mapOf("x-should-retry" to "false")))

            assertEquals(case.message, failure(recognize(tone(seconds = 2))), "status ${case.status}")
            assertEquals(1, server.requests.size, "status ${case.status}")
        }
    }

    @Test
    fun aFailureMidwayEndsTheWorkAndSaysHowFarItGot() {
        server.answer(heard("The first part."), FakeServer.Answer(400, ""))

        val message = failure(recognize(tone(seconds = 150)))

        assertTrue(message.startsWith("OpenAI rejected the request (HTTP 400) (stopped after 0:"), message)
        assertTrue(message.endsWith(" of the audio)"), message)
        assertEquals(2, server.requests.size)
    }

    @Test
    fun nothingIsDecodedOrSentWithoutAKey() {
        var opened = false
        val recognizer =
            openAiSpeechRecognizer(
                EnvironmentKey(null),
                audioDecoder = {
                    opened = true
                    Outcome.Failure("not used")
                },
                baseUrl = server.url,
            )

        val message = failure(runBlocking { recognizer.recognize(INPUT, null) })

        assertEquals("Enter your OpenAI API key to write down speech online.", message)
        assertTrue(!opened && server.requests.isEmpty())
    }

    @Test
    fun aFileThatCannotBeDecodedIsReportedAsItIs() {
        val recognizer = openAiSpeechRecognizer(EnvironmentKey(KEY), { Outcome.Failure("Not an audio file.") }, server.url)

        assertEquals("Not an audio file.", failure(runBlocking { recognizer.recognize(INPUT, null) }))
    }

    @Test
    fun aCancelledRecognitionDoesNotWaitForTheAnswer() {
        server.answer(FakeServer.Answer(200, "", stalls = true))

        runBlocking {
            val hearing = launch(Dispatchers.Default) { recognizer(tone(seconds = 2)).recognize(INPUT, null) }
            assertTrue(server.stalled.await(WAIT_SECONDS, TimeUnit.SECONDS))

            withTimeout(WAIT_SECONDS * 1000) { hearing.cancelAndJoin() }
        }
    }

    private fun recognizer(audio: FloatArray, keys: ApiKeyStore = EnvironmentKey(KEY)) =
        openAiSpeechRecognizer(keys, decoderOf(audio), server.url)

    private fun recognize(
        audio: FloatArray,
        hint: Language? = null,
        onProgress: (SpeechProgress) -> Unit = {},
    ): Outcome<RecognitionResult> = runBlocking { recognizer(audio).recognize(INPUT, hint, onProgress = onProgress) }

    /** A decoder that gives [audio] in blocks, whatever file it is asked to open. */
    private fun decoderOf(audio: FloatArray) =
        object : AudioDecoder {
            override fun open(audio: AudioInput): Outcome<AudioSamples> = Outcome.Success(samples())

            private fun samples() =
                object : AudioSamples {
                    private var at = 0

                    override val duration: Duration = (audio.size / RATE).seconds

                    override fun read(): Outcome<FloatArray> {
                        val block = audio.copyOfRange(at, minOf(audio.size, at + BLOCK))
                        at += block.size

                        return Outcome.Success(block)
                    }

                    override fun close() = Unit
                }
        }

    private fun tone(seconds: Int): FloatArray = Signals.tone(RATE, 250.0, RATE * seconds)

    private fun heard(text: String, vararg languages: String): FakeServer.Answer {
        val named = languages.joinToString(",") { """{"code":"$it"}""" }

        return FakeServer.Answer(200, """{"text":"$text","languages":[$named],"usage":{"seconds":2}}""")
    }

    /** The value of the form field [name], or null when the request has none. */
    private fun field(request: FakeServer.Request, name: String): String? =
        request.body.substringAfter("name=\"$name\"\r\n\r\n", "").substringBefore("\r\n").ifEmpty { null }

    private fun success(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Success<RecognitionResult>>(outcome, "$outcome").value

    private fun failure(outcome: Outcome<RecognitionResult>) = assertIs<Outcome.Failure>(outcome, "$outcome").message

    private data class LanguageCase(val hint: Language?, val answers: List<FakeServer.Answer>, val language: Language)

    private class ErrorCase(val status: Int, val body: String, val message: String)

    private companion object {
        const val KEY = "sk-openai-test-key"
        const val RATE = AudioSamples.SAMPLE_RATE
        const val BLOCK = 40_000
        const val WAIT_SECONDS = 10L
        val INPUT = AudioInput("speech.wav", null) { Outcome.Failure("The test reads no file.") }
    }
}
