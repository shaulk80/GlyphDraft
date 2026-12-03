package com.glyphdraft.core.stub

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

/** An audio file of [size] bytes that remembers whether it was closed. */
private class FakeContent(private val size: Int) : AudioContent {
    var closed = false

    override fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Outcome<Int> {
        if (position >= size) {
            return Outcome.Success(AudioContent.END)
        }

        return Outcome.Success(minOf(length, size - position.toInt()))
    }

    override fun close() {
        closed = true
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class StubSpeechRecognizerTest {
    private val recognizer = StubSpeechRecognizer(stepMillis = 100, steps = 4)
    private val content = FakeContent(size = 3)
    private val audio = AudioInput("talk.wav", 3, { Outcome.Success(content) })

    @Test
    fun usesHintOrDetectedLanguageAndClosesTheFile() =
        runTest {
            val cases: List<Triple<Language?, Language, Boolean>> =
                listOf(
                    Triple(null, StubSpeechRecognizer.DETECTED_LANGUAGE, true),
                    Triple(Language.Hebrew, Language.Hebrew, false),
                )

            for ((hint, expectedLanguage, expectedDetected) in cases) {
                content.closed = false

                val outcome = recognizer.recognize(audio, hint)

                val result = assertIs<Outcome.Success<RecognitionResult>>(outcome).value
                assertEquals(expectedLanguage, result.language)
                assertEquals(expectedDetected, result.detected)
                assertTrue(result.text.contains("talk.wav"))
                assertTrue(content.closed)
            }
        }

    @Test
    fun progressCountsTheSecondsOfTheTotal() =
        runTest {
            val reported = mutableListOf<SpeechProgress>()

            recognizer.recognize(audio, null) { reported.add(it) }

            assertEquals((1..4).map { SpeechProgress(it.seconds, 4.seconds) }, reported)
        }

    @Test
    fun aCancelledRecognitionReportsNothingMore() =
        runTest {
            val reported = mutableListOf<SpeechProgress>()
            val job = launch { recognizer.recognize(audio, null) { reported.add(it) } }
            advanceTimeBy(150)
            runCurrent()

            job.cancelAndJoin()

            assertEquals(listOf(SpeechProgress(1.seconds, 4.seconds)), reported)
        }

    @Test
    fun anEmptyFileOrOneThatCannotBeOpenedIsAFailureNotAnException() =
        runTest {
            val gone = Outcome.Failure("The file is gone.")
            val cases =
                listOf(
                    AudioInput("empty.wav", 0, { Outcome.Success(FakeContent(size = 0)) }) to Outcome.Failure("The audio 'empty.wav' is empty."),
                    AudioInput("gone.wav", null, { gone }) to gone,
                )

            for ((input, expected) in cases) {
                assertEquals(expected, recognizer.recognize(input, null), input.name)
            }
        }

    @Test
    fun progressFraction() {
        val cases: List<Pair<SpeechProgress, Double?>> =
            listOf(
                SpeechProgress(1.seconds, null) to null,
                SpeechProgress(Duration.ZERO, Duration.ZERO) to null,
                SpeechProgress(15.seconds, 60.seconds) to 0.25,
                SpeechProgress(61.seconds, 60.seconds) to 1.0,
            )

        for ((progress, expected) in cases) {
            assertEquals(expected, progress.fraction, "progress=$progress")
        }
    }
}
