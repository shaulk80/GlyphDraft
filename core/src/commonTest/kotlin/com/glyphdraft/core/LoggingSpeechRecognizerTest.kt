package com.glyphdraft.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest

class LoggingSpeechRecognizerTest {
    private val audio = AudioInput("talk.wav", 10) { Outcome.Failure("not opened here") }
    private val progress = SpeechProgress(1.seconds, 2.seconds)

    @Test
    fun passesTheOutcomeAndTheProgressOfTheInnerRecognizerOn() =
        runTest {
            val success = Outcome.Success(RecognitionResult("text", Language.English, detected = true))
            val failure = Outcome.Failure("no model", IllegalStateException("boom"))

            for (expected in listOf(success, failure)) {
                val reported = ArrayList<SpeechProgress>()
                val causes = ArrayList<Throwable?>()
                val recognizer = LoggingSpeechRecognizer(FixedRecognizer(expected)) { _, cause -> causes.add(cause) }

                val outcome = recognizer.recognize(audio, null) { reported.add(it) }

                assertSame(expected, outcome)
                assertEquals(listOf(progress), reported)
                assertEquals(listOf((expected as? Outcome.Failure)?.cause), causes)
            }
        }

    private inner class FixedRecognizer(private val outcome: Outcome<RecognitionResult>) : SpeechRecognizer {
        override suspend fun recognize(
            audio: AudioInput,
            languageHint: Language?,
            model: String?,
            onProgress: (SpeechProgress) -> Unit,
        ): Outcome<RecognitionResult> {
            onProgress(progress)
            return outcome
        }
    }
}
