package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.SpeechChunk
import com.glyphdraft.engine.speech.WindowText
import com.glyphdraft.engine.speech.live.LiveSounds.quiet
import com.glyphdraft.engine.speech.live.LiveSounds.speech
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource

/** The session on the clock of the test, with a model that takes as long as a test says. */
@OptIn(ExperimentalCoroutinesApi::class)
class LiveSessionTest {
    /** Writes one word for each second of speech; takes [time] for a window. */
    private inner class Model(val name: String, var time: Duration) : LiveReader {
        val languages = ArrayList<Language?>()
        var failure: Outcome.Failure? = null

        override suspend fun read(chunk: SpeechChunk, language: Language?, isWholePhrase: Boolean): Outcome<WindowText> {
            languages.add(language)
            delay(time)
            val words = List(chunk.soundingSeconds.toInt()) { "$name$it" }

            return failure ?: Outcome.Success(WindowText(language ?: Language.German, words.joinToString(" "), words.size))
        }

        override fun close() {
            happened.add("$name closed")
        }
    }

    private val happened = ArrayList<String>()
    private val logged = ArrayList<String>()
    private val voice = FakeVoice()
    private val first = Model("a", 1.seconds)
    private val second = Model("b", 1.seconds)
    private var openingFails: Outcome.Failure? = null
    private val broken = Outcome.Failure(ModelProblem.Failed("broken"))

    private fun TestScope.session(language: Language?, vararg models: Model): LiveSession {
        val dispatcher = StandardTestDispatcher(testScheduler)

        return LiveSession(
            chosen = language,
            models =
                models.map { model ->
                    LiveModel(model.name, finishAfter = 10.seconds) {
                        happened.add("${model.name} opened")
                        openingFails ?: Outcome.Success(model)
                    }
                },
            openVoice = { Outcome.Success(voice) },
            dispatchers = LiveDispatchers(dispatcher, dispatcher),
            clock = testTimeSource,
            log = { message, _ -> logged.add(message) },
        )
    }

    /** Lets the session hear the [sounds] at the speed at which they are spoken. */
    private fun TestScope.speak(session: LiveSession, vararg sounds: FloatArray) {
        for (sound in sounds) {
            for (piece in sound.toList().chunked(AudioSamples.SAMPLE_RATE / 10)) {
                testScheduler.advanceTimeBy(100.milliseconds)
                session.hear(piece.toFloatArray())
                runCurrent()
            }
        }
    }

    @Test
    fun theTextGrowsWhileSomeoneSpeaks() =
        runTest {
            val session = session(Language.English, first)
            assertEquals(LiveSpeechState(language = Language.English), session.state.value)

            speak(session, speech(3.9))
            assertEquals("", session.state.value.text)
            assertEquals(3.seconds, session.state.value.delay)
            speak(session, speech(0.2))
            assertEquals("a0 a1 a2" to 0, session.state.value.text to session.state.value.settledLength)
            assertEquals(1.seconds, session.state.value.delay)

            speak(session, speech(3.0))
            assertEquals("a0 a1 a2 a3 a4 a5" to 8, session.state.value.text to session.state.value.settledLength)
            assertEquals(listOf(false), session.state.value.segments.map { it.isFinished })

            speak(session, speech(4.4), quiet(4.0), speech(1.0), quiet(2.0))
            val state = session.state.value
            assertEquals("a0 a1 a2 a3 a4 a5 a6 a7 a8 a9 a10\n\na0", state.text)
            assertEquals(listOf(true, false), state.segments.map { it.isFinished })
            assertEquals(Duration.ZERO, state.delay)
            assertEquals("a", state.model)
            assertFalse(state.tookSmallerModel || state.isFarBehind)
            assertNull(state.problem)

            session.stop()
            assertEquals(state, session.state.value)
            assertEquals(listOf("a opened", "a closed"), happened)
            assertTrue(voice.isClosed)
            assertEquals(emptyList(), logged)
        }

    @Test
    fun theModelIsNotAskedAboutSoundWithoutSpeech() =
        runTest {
            val session = session(null, first)

            // The second is shorter than any word.
            speak(session, quiet(10.0), speech(0.1), quiet(10.0))

            assertEquals(0, first.languages.size)
            assertEquals("" to Duration.ZERO, session.state.value.text to session.state.value.delay)
            session.stop()
        }

    @Test
    fun theLanguageIsSettledWhenEnoughWasHeard() =
        runTest {
            val session = session(null, first)

            speak(session, speech(1.0), quiet(1.9))
            assertEquals("a0", session.state.value.text)
            assertNull(session.state.value.language)

            speak(session, speech(2.5), quiet(1.9))
            assertEquals(Language.German, session.state.value.language)

            speak(session, speech(1.0), quiet(1.9))
            assertEquals(listOf(null, null, Language.German), first.languages)
            session.stop()
        }

    @Test
    fun anotherLanguageCountsFromTheOpenWindowOn() =
        runTest {
            val session = session(Language.English, first)
            speak(session, speech(11.0), quiet(2.0), speech(1.0), quiet(1.8))
            val before = first.languages.size

            session.changeLanguage(Language.Russian)
            runCurrent()
            assertEquals(Language.Russian, session.state.value.language)
            speak(session, speech(1.0), quiet(1.9))

            val asked: List<Language?> = List(before) { Language.English } + List(2) { Language.Russian }
            assertEquals(asked, first.languages)
            session.stop()
        }

    @Test
    fun aModelThatIsTooSlowGivesWayToTheNext() =
        runTest {
            first.time = 5.seconds
            val session = session(Language.English, first, second)

            speak(session, speech(120.0), quiet(4.0))

            val state = session.state.value
            assertEquals("b" to true, state.model to state.tookSmallerModel)
            // Never both in memory.
            assertEquals(listOf("a opened", "a closed", "b opened"), happened)
            assertEquals(15, first.languages.size)
            assertEquals(Duration.ZERO, state.delay)
            assertEquals(listOf("live text: a is too slow for this device"), logged)
            session.stop()
        }

    @Test
    fun theLastModelGoesOnHoweverSlowAndTheTextStaysNearWhatIsSaid() =
        runTest {
            first.time = 20.seconds
            val session = session(Language.English, first)
            val phrase = arrayOf(speech(11.0), quiet(0.6))

            speak(session, *phrase, *phrase, *phrase)
            assertTrue(session.state.value.isFarBehind)
            assertEquals("a", session.state.value.model)

            repeat(20) { speak(session, *phrase) }
            assertTrue(session.state.value.delay < 90.seconds, "${session.state.value.delay}")
            assertTrue("…" in session.state.value.text, session.state.value.text)

            speak(session, quiet(100.0))
            assertEquals(false to Duration.ZERO, session.state.value.isFarBehind to session.state.value.delay)
            session.stop()
        }

    @Test
    fun aFailureEndsTheLiveTextAndKeepsWhatIsWritten() =
        runTest {
            val causes = listOf({ first.failure = broken }, { voice.failure = broken })
            for (fail in causes) {
                first.failure = null
                voice.failure = null
                happened.clear()
                logged.clear()
                val session = session(Language.English, first)
                speak(session, speech(2.0), quiet(1.9))

                fail()
                speak(session, speech(2.0), quiet(1.9))
                session.changeLanguage(Language.German)
                runCurrent()

                val state = session.state.value
                assertEquals(broken.problem, state.problem)
                assertEquals("a0 a1", state.text)
                assertEquals(Language.English, state.language)
                assertEquals(listOf("a opened", "a closed"), happened)
                assertEquals(listOf("live text has stopped: ${broken.message}"), logged)
                session.stop()
            }
        }

    @Test
    fun aModelThatIsMissingOrCannotBeOpenedIsToldOf() =
        runTest {
            val none = session(Language.English)
            runCurrent()
            assertEquals(ModelProblem.SpeechNotInstalled, none.state.value.problem)

            openingFails = broken
            val unusable = session(Language.English, first)
            runCurrent()
            assertEquals(broken.problem, unusable.state.value.problem)
            assertEquals(listOf("a opened"), happened)
        }

    @Test
    fun stoppingDoesNotWaitForTheText() =
        runTest {
            first.time = 20.seconds
            val session = session(Language.English, first)
            speak(session, speech(4.0))
            val asked = testScheduler.currentTime

            session.stop()

            assertEquals(asked, testScheduler.currentTime)
            assertEquals("", session.state.value.text)
            assertEquals(listOf("a opened", "a closed"), happened)
        }
}
