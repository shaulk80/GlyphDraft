package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.engine.speech.FakeWhisper.AGAIN
import com.glyphdraft.engine.speech.FakeWhisper.HELLO
import com.glyphdraft.engine.speech.FakeWhisper.Heard
import com.glyphdraft.engine.speech.FakeWhisper.WORLD
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest

class WhisperTranscriberTest {
    /** [audio] in pieces of a second, declaring the length [duration]. */
    private class Pieces(
        audio: FloatArray,
        override val duration: Duration?,
        private val failure: Outcome.Failure? = null,
    ) : AudioSamples {
        private val pieces = audio.toList().chunked(AudioSamples.SAMPLE_RATE).map { it.toFloatArray() }.iterator()

        override fun read(): Outcome<FloatArray> {
            if (pieces.hasNext()) {
                return Outcome.Success(pieces.next())
            }

            return failure ?: Outcome.Success(FloatArray(0))
        }

        override fun close() = Unit
    }

    private val progress = ArrayList<SpeechProgress>()

    /** Two stretches of sound with a long pause between them: two windows. */
    private val twoParts = Signals.join(listOf(loud(3), FloatArray(4 * AudioSamples.SAMPLE_RATE), loud(2)))

    @Test
    fun theWindowsBecomeOneTextInTheLanguageOfTheFirst() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(HELLO, WORLD)), Heard(listOf(HELLO, AGAIN), language = FakeWhisper.HEBREW))

            val result = transcribe(network, twoParts, hint = null)

            assertEquals(RecognitionResult("Hello world\n\nHello again", Language.English, detected = true), result)
            assertEquals(List(2) { FakeWhisper.promptFor(Language.English) }, network.prompts)
            assertEquals(0, network.open, "something was left open")
        }

    @Test
    fun theLanguageGivenIsTheOneRead() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(HELLO)))

            val result = transcribe(network, loud(3), hint = Language.Hebrew)

            assertEquals(RecognitionResult("Hello", Language.Hebrew, detected = false), result)
            assertEquals(listOf(FakeWhisper.promptFor(Language.Hebrew)), network.prompts)
        }

    @Test
    fun chineseIsAskedForInSimplifiedCharacters() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(HELLO)))

            transcribe(network, loud(3), hint = Language.Chinese)

            val before = listOf(FakeWhisper.START_OF_PREVIOUS) + LanguagePrompts.SIMPLIFIED_CHINESE.toList()
            assertEquals(listOf(before + FakeWhisper.promptFor(Language.Chinese)), network.prompts)
        }

    @Test
    fun onlyTheLanguagesOfTheAppAreDetected() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(HELLO), language = FakeWhisper.ARMENIAN))

            val result = transcribe(network, loud(3), hint = null)

            assertEquals(Language.Hebrew, result.language)
        }

    @Test
    fun aWindowWithoutSpeechGivesNoTextAndDoesNotDecideTheLanguage() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(WORLD), noSpeech = true), Heard(listOf(HELLO), language = FakeWhisper.HEBREW))

            val result = transcribe(network, twoParts, hint = null)

            assertEquals("Hello", result.text)
            assertEquals(Language.Hebrew, result.language)
        }

    @Test
    fun silenceIsAnEmptyTextWithoutAskingTheModel() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(HELLO)))

            val result = transcribe(network, FloatArray(5 * AudioSamples.SAMPLE_RATE), hint = null)

            assertEquals("", result.text)
            assertEquals(0, network.windows)
        }

    @Test
    fun aModelThatGoesRoundIsStoppedAndSaysTheWordOnce() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(HELLO) + List(500) { AGAIN }))

            assertEquals("Hello again", transcribe(network, loud(3), hint = null).text)
        }

    @Test
    fun progressTellsHowFarTheAudioIsRead() =
        runTest {
            transcribe(FakeWhisper.Network(Heard(listOf(HELLO))), twoParts, hint = null)

            val total = 9.seconds
            // Start, the two windows (the first with 0.2 s of the pause), the end.
            assertEquals(listOf(0.seconds, 3.2.seconds, total, total), progress.map { it.done })
            assertEquals(List(4) { total }, progress.map { it.total })
        }

    @Test
    fun aFailureOfTheAudioOrTheModelIsTheResult() =
        runTest {
            val broken = Outcome.Failure("broken")
            val network = FakeWhisper.Network(Heard(listOf(HELLO)))
            val transcriber = WhisperTranscriber(WindowReader(network, FakeWhisper.vocabulary))

            assertEquals(broken, transcriber.transcribe(Pieces(loud(1), null, failure = broken), null) {})

            network.failure = broken
            assertEquals(broken, transcriber.transcribe(Pieces(loud(1), null), null) {})
        }

    @Test
    fun cancellingStopsBetweenWindows() =
        runTest {
            val network = FakeWhisper.Network(Heard(listOf(HELLO)))
            val transcriber = WhisperTranscriber(WindowReader(network, FakeWhisper.vocabulary))
            var finished = false

            coroutineScope {
                launch {
                    transcriber.transcribe(Pieces(twoParts, null), null) { progress ->
                        if (progress.done > Duration.ZERO) {
                            cancel()
                        }
                    }
                    finished = true
                }
            }

            assertEquals(false, finished)
            assertEquals(1, network.windows)
            assertEquals(0, network.open, "something was left open")
        }

    private suspend fun transcribe(network: FakeWhisper.Network, audio: FloatArray, hint: Language?): RecognitionResult {
        val length = (audio.size / AudioSamples.SAMPLE_RATE).seconds
        val transcriber = WhisperTranscriber(WindowReader(network, FakeWhisper.vocabulary))
        val outcome = transcriber.transcribe(Pieces(audio, length), hint) { progress.add(it) }

        return assertIs<Outcome.Success<RecognitionResult>>(outcome).value
    }

    private fun loud(length: Int): FloatArray = Signals.tone(AudioSamples.SAMPLE_RATE, 300.0, length * AudioSamples.SAMPLE_RATE)
}
