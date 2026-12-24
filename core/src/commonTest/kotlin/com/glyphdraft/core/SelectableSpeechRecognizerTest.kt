package com.glyphdraft.core

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class SelectableSpeechRecognizerTest {
    private val audio = AudioInput("talk.wav", 10) { Outcome.Failure("not opened here") }
    private val progress = SpeechProgress(1.seconds, 2.seconds)
    private val calls = ArrayList<String>()

    @Test
    fun theChosenRecognizerHearsAndNoOtherOne() =
        runTest {
            val cases =
                listOf(
                    Triple(null, Outcome.Success("device"), listOf("device")),
                    Triple("first", Outcome.Success("first"), listOf("first")),
                    // A failure is reported as it is: the device does not hear it instead.
                    Triple("failing", Outcome.Failure("failing"), listOf("failing")),
                    Triple("unknown", Outcome.Failure(Problem.UnknownService("unknown")), emptyList()),
                )

            for ((chosen, expected, called) in cases) {
                calls.clear()
                val online = mapOf("first" to NamedRecognizer("first"), "failing" to NamedRecognizer("failing", fails = true))
                val recognizer = SelectableSpeechRecognizer(NamedRecognizer("device"), online) { chosen }

                val outcome = recognizer.recognize(audio, Language.German)

                val actual =
                    when (outcome) {
                        is Outcome.Success -> Outcome.Success(outcome.value.text)
                        is Outcome.Failure -> outcome
                    }
                assertEquals(expected, actual, "chosen $chosen")
                assertEquals(called, calls, "chosen $chosen")
            }
        }

    @Test
    fun theChoiceIsAskedOnEveryCall() =
        runTest {
            var chosen: String? = null
            val recognizer = SelectableSpeechRecognizer(NamedRecognizer("device"), mapOf("first" to NamedRecognizer("first"))) { chosen }

            recognizer.recognize(audio, null)
            chosen = "first"
            recognizer.recognize(audio, null)

            assertEquals(listOf("device", "first"), calls)
        }

    @Test
    fun theSpeechPackGoesToTheDeviceOnlyAndTheProgressComesBack() =
        runTest {
            // chosen, the pack that the recognizer is given
            val cases = listOf(null to "speech-small", "first" to null)

            for ((chosen, pack) in cases) {
                val device = NamedRecognizer("device")
                val service = NamedRecognizer("first")
                val reported = ArrayList<SpeechProgress>()
                val recognizer = SelectableSpeechRecognizer(device, mapOf("first" to service)) { chosen }

                recognizer.recognize(audio, Language.Hebrew, "speech-small") { reported.add(it) }

                val heard = if (chosen == null) device else service
                assertEquals(listOf<Pair<Language?, String?>>(Language.Hebrew to pack), heard.asked, "chosen $chosen")
                assertEquals(listOf(progress), reported, "chosen $chosen")
            }
        }

    @Test
    fun noOnlineRecognitionOffersNothing() {
        assertEquals(emptyList(), OnlineRecognition.None.recognizers)
        assertEquals(emptyMap(), OnlineRecognition.None.engines)
    }

    @Test
    fun theEngineOfEachRecognizerIsFoundByItsId() {
        val first = NamedRecognizer("first")
        val second = NamedRecognizer("second")
        val online =
            OnlineRecognition(
                listOf(
                    OnlineRecognitionProvider(describe("first"), first),
                    OnlineRecognitionProvider(describe("second"), second),
                ),
            )

        assertEquals(listOf("first", "second"), online.recognizers.map { it.id })
        assertEquals(mapOf<String, SpeechRecognizer>("first" to first, "second" to second), online.engines)
    }

    private fun describe(id: String) = OnlineRecognizer(id, "Service $id", ServiceFact.OpenAiSpeechPrice, "https://example.com/terms", ServiceFact.OpenAiGetsAudio)

    private inner class NamedRecognizer(private val name: String, private val fails: Boolean = false) : SpeechRecognizer {
        /** The language hint and the model of every call. */
        val asked = ArrayList<Pair<Language?, String?>>()

        override suspend fun recognize(
            audio: AudioInput,
            languageHint: Language?,
            model: String?,
            onProgress: (SpeechProgress) -> Unit,
        ): Outcome<RecognitionResult> {
            calls.add(name)
            asked.add(languageHint to model)
            onProgress(progress)
            if (fails) {
                return Outcome.Failure(name)
            }

            return Outcome.Success(RecognitionResult(name, Language.English, detected = true))
        }
    }
}
