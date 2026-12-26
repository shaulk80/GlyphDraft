package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineRecognition
import com.glyphdraft.core.OnlineRecognitionProvider
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.Translation
import com.glyphdraft.core.TranslationProblem
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

private const val TERMS = "https://example.test/terms"
private val models = OnlineModels(OnlineModel("model", "Model"), listOf(OnlineModel("better", "Better model")))
private val reader = OnlineReader("alpha", "Alpha", models, TERMS, ServiceFact.OpenAiGetsImage)
private val recognizer = OnlineRecognizer("beta", "Beta", ServiceFact.OpenAiSpeechPrice, TERMS, ServiceFact.OpenAiGetsAudio)
private val translator = OnlineTranslator("gamma", "Gamma", models, TERMS, ServiceFact.OpenAiGetsText)

private val image = Source.Image(photo)
private val audio = Source.Audio(talk)
private val englishToGerman = StubModelCatalog.translationPack(Language.English, Language.German, 100)
private val englishToRussian = StubModelCatalog.translationPack(Language.English, Language.Russian, 100)

/** Every step goes online, and no service has a consent. */
private val online = StepChoices(reader = reader, recognizer = recognizer, translator = translator)
private val agreed = online.copy(settings = Settings(serviceConsents = setOf(reader.id, recognizer.id, translator.id)))

class WorkStepsTest {
    private val engineHere = FakeEngine()
    private val recognizerHere = FakeRecognizer()
    private val translatorHere = FakeTranslator()
    private val enginesOnline = models.all.associate { it.id to FakeEngine() }
    private val recognizerOnline = FakeRecognizer()
    private val translatorsOnline = models.all.associate { it.id to FakeTranslator() }
    private var starts = 0

    private val steps = stepsWith(SpeechInput(FakeAudioPicker(), recognizerHere, OnlineRecognition(listOf(OnlineRecognitionProvider(recognizer, recognizerOnline)))))

    private fun stepsWith(speech: SpeechInput?) =
        WorkSteps(
            engineHere,
            OnlineReading(listOf(OnlineProvider(reader) { enginesOnline.getValue(it.id) }), InMemoryApiKeyStore()),
            translatorHere,
            OnlineTranslation(listOf(OnlineTranslationProvider(translator) { translatorsOnline.getValue(it.id) })),
            speech,
            StubModelCatalog(StubModelCatalog.defaultPacks() + englishToGerman + englishToRussian, setOf(englishToGerman.id)),
        )

    private suspend fun run(step: OnlineStep, choices: StepChoices): Any =
        when (step) {
            OnlineStep.Reading -> steps.read(image, choices, onStart = { starts++ })
            OnlineStep.Speech -> steps.listen(audio, choices, onStart = { starts++ })
            OnlineStep.Translation -> steps.translate("hello", Language.English, Language.German, choices, onStart = { starts++ })
        }

    /** How often each step was done: on the device, then online. */
    private fun callsOf(step: OnlineStep): Pair<Int, Int> =
        when (step) {
            OnlineStep.Reading -> engineHere.calls to enginesOnline.values.sumOf { it.calls }
            OnlineStep.Speech -> recognizerHere.calls to recognizerOnline.calls
            OnlineStep.Translation -> translatorHere.calls.size to translatorsOnline.values.sumOf { it.calls.size }
        }

    @Test
    fun nothingGoesToAServiceWithoutAConsentForIt() =
        runTest {
            // the step, the service that it goes to
            val cases =
                listOf(
                    OnlineStep.Reading to OnlineService("alpha", "Alpha"),
                    OnlineStep.Speech to OnlineService("beta", "Beta"),
                    OnlineStep.Translation to OnlineService("gamma", "Gamma"),
                )

            for ((step, service) in cases) {
                val others = agreed.settings.serviceConsents - service.id
                for (consents in listOf(emptySet(), others)) {
                    val result = run(step, online.copy(settings = Settings(serviceConsents = consents)))

                    assertEquals(ConsentMissing(ConsentRequest(service, step)), result, "$step with $consents")
                    assertEquals(0 to 0, callsOf(step), "$step with $consents")
                    assertEquals(0, starts, "$step with $consents")
                }
            }
        }

    @Test
    fun aStepRunsWhereTheChoicesSayAndTellsWhenItStarts() =
        runTest {
            // the choices, the calls on the device and online
            val cases = listOf(StepChoices() to (1 to 0), agreed to (1 to 1))

            for ((choices, calls) in cases) {
                for (step in OnlineStep.entries) {
                    starts = 0

                    run(step, choices)

                    assertEquals(calls, callsOf(step), "$step")
                    assertEquals(1, starts, "$step")
                }
            }
        }

    @Test
    fun aTextTellsItsSourceAndTheServiceThatGaveIt() =
        runTest {
            // the result, the text expected
            val cases =
                listOf(
                    steps.read(image, StepChoices()) to ReadText(image, sample),
                    steps.read(image, agreed) to ReadText(image, sample, readBy = reader),
                    steps.listen(audio, StepChoices()) to ReadText(audio, heard),
                    steps.listen(audio, agreed) to ReadText(audio, heard, heardBy = recognizer),
                )

            for ((result, text) in cases) {
                assertEquals(TextTaken(text), result)
            }
        }

    @Test
    fun theChoicesGoToTheEngines() =
        runTest {
            val settings = Settings(correctMistakes = true, speechModel = "speech-small", readingModel = "better", translationModel = "better")
            val here = StepChoices(settings, Language.Russian)
            val there = agreed.copy(settings = settings.copy(serviceConsents = agreed.settings.serviceConsents))

            for (step in OnlineStep.entries) {
                run(step, here)
                run(step, there)
            }

            assertEquals(Language.Russian, engineHere.lastHint)
            assertEquals(true, engineHere.lastCorrect)
            assertEquals(Language.Russian, recognizerHere.lastHint)
            assertEquals("speech-small", recognizerHere.lastModel)
            assertEquals(mapOf("model" to 0, "better" to 1), enginesOnline.mapValues { it.value.calls })
            assertEquals(mapOf("model" to 0, "better" to 1), translatorsOnline.mapValues { it.value.calls.size })
        }

    @Test
    fun aFailureOfAnEngineIsTheResult() =
        runTest {
            engineHere.outcome = Outcome.Failure("broken")
            recognizerHere.outcome = Outcome.Failure("broken")
            translatorHere.failure = "broken"

            for (step in OnlineStep.entries) {
                assertEquals(StepFailed(Problem.Other("broken")), run(step, StepChoices()), "$step")
            }
        }

    @Test
    fun audioWithoutWordsGivesNoTextAndProgressIsPassedOn() =
        runTest {
            val report = SpeechProgress(12.seconds, 60.seconds)
            val reports = ArrayList<SpeechProgress>()
            recognizerHere.progress = report
            recognizerHere.outcome = Outcome.Success(heard.copy(text = " \n"))

            val result = steps.listen(audio, StepChoices(), onProgress = { reports.add(it) })

            assertEquals(NoSpeech, result)
            assertEquals(listOf(report), reports)
        }

    @Test
    fun anAppWithoutSpeechFailsToListen() =
        runTest {
            assertIs<StepFailed>(stepsWith(speech = null).listen(audio, StepChoices()))
        }

    @Test
    fun aTranslationRunsOnlyWhenThereIsSomethingToDoAndTheModelsAreThere() =
        runTest {
            val german = Translation("[de] hello", Language.English, Language.German, listOf(Language.English, Language.German))
            // the target, the choices, the result
            val cases =
                listOf(
                    Triple(Language.English, StepChoices(), AlreadyInTarget),
                    // Without a consent: nothing would be sent, so nothing is asked.
                    Triple(Language.English, online, AlreadyInTarget),
                    Triple(Language.German, StepChoices(), Translated(german)),
                    Triple(Language.Russian, StepChoices(), ModelsMissing(listOf(englishToRussian))),
                    Triple(Language.Hebrew, StepChoices(), StepFailed(TranslationProblem.NoRoute(Language.English, Language.Hebrew))),
                    Triple(Language.German, agreed, Translated(german.copy(onlineService = translator.id))),
                )

            for ((target, choices, expected) in cases) {
                assertEquals(expected, steps.translate("hello", Language.English, target, choices), "$target")
            }
        }
}
