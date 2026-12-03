package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.StubModelCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

private val talk = AudioInput("talk.m4a", 1_000) { Outcome.Failure("the fake recognizer opens nothing") }
private val heard = RecognitionResult("good morning", Language.English, detected = true)

private val baseSpeech =
    ModelPack("speech-base", "Speech", Language.Supported.toSet(), 78, kind = PackKind.Speech)
private val smallSpeech =
    ModelPack("speech-small", "Speech (more accurate)", Language.Supported.toSet(), 250, kind = PackKind.Speech)
private val germanModel =
    ModelPack("mt-en-de", "English to German", emptySet(), 100, TranslationDirection(Language.English, Language.German))

private class FakeAudioPicker(var outcome: Outcome<AudioInput?> = Outcome.Success(talk)) : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> = outcome
}

/** Reports [progress] and then waits on [gate] when set, like a native step that cannot be interrupted. */
private class FakeRecognizer(var outcome: Outcome<RecognitionResult> = Outcome.Success(heard)) : SpeechRecognizer {
    var progress: SpeechProgress? = null
    var gate: CompletableDeferred<Unit>? = null
    var lateReport: SpeechProgress? = null
    var calls = 0
    var lastHint: Language? = null

    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        calls++
        lastHint = languageHint
        progress?.let(onProgress)
        withContext(NonCancellable) { gate?.await() }
        lateReport?.let(onProgress)
        coroutineContext.ensureActive()
        return outcome
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerAudioTest {
    private val picker = FakePicker()
    private val engine = FakeEngine()
    private val translator = FakeTranslator()
    private val saver = FakeSaver()
    private val audioPicker = FakeAudioPicker()
    private val recognizer = FakeRecognizer()
    private var catalog = catalogWith(baseSpeech.id)
    private val installer = FakeInstaller { catalog }
    private val settingsStore = FakeSettingsStore()

    private fun catalogWith(vararg installed: String): StubModelCatalog =
        StubModelCatalog(
            StubModelCatalog.defaultPacks() + baseSpeech + smallSpeech + germanModel,
            StubModelCatalog.defaultPacks().map { it.id }.toSet() + germanModel.id + installed,
        )

    private fun TestScope.controller(online: OnlineReading = OnlineReading.None) =
        AppController(
            this,
            engine,
            translator,
            picker,
            saver,
            catalog,
            installer,
            settingsStore,
            online,
            SpeechInput(audioPicker, recognizer),
        )

    private fun TestScope.controllerWithAudio(online: OnlineReading = OnlineReading.None): AppController {
        val controller = controller(online)
        controller.chooseInput(InputKind.Audio)
        controller.pickAudio()
        advanceUntilIdle()
        return controller
    }

    @Test
    fun anAppWithoutSpeechCannotBeSwitchedToAudio() =
        runTest {
            val controller = AppController(this, engine, translator, picker, saver, catalog, installer, settingsStore)

            controller.chooseInput(InputKind.Audio)

            assertEquals(false, controller.state.value.offersAudio)
            assertEquals(InputKind.Image, controller.state.value.inputKind)
        }

    @Test
    fun pickingAudioStoresItAndACancelOrAFailureKeepsThePreviousOne() =
        runTest {
            val cases: List<Pair<Outcome<AudioInput?>, Notice?>> =
                listOf(
                    Outcome.Success(null) to null,
                    Outcome.Failure("cannot read") to Notice("cannot read", isError = true),
                )

            for ((outcome, notice) in cases) {
                audioPicker.outcome = Outcome.Success(talk)
                val controller = controllerWithAudio()

                audioPicker.outcome = outcome
                controller.pickAudio()
                advanceUntilIdle()

                assertEquals(talk, controller.state.value.audio, "$outcome")
                assertEquals(notice, controller.state.value.notice, "$outcome")
                assertEquals(Activity.Idle, controller.state.value.activity, "$outcome")
            }
        }

    @Test
    fun switchingTheInputKeepsBothFilesAndDropsTheResultOfTheOther() =
        runTest {
            val controller = controllerWithAudio()
            assertEquals(true, controller.state.value.canRecognize)
            controller.recognize()
            advanceUntilIdle()
            controller.back()

            controller.chooseInput(InputKind.Image)

            assertEquals(talk, controller.state.value.audio)
            assertNull(controller.state.value.result)
            assertEquals(false, controller.state.value.canRecognize, "no image was chosen yet")
            controller.pickImage()
            advanceUntilIdle()
            controller.chooseInput(InputKind.Audio)
            assertEquals(photo, controller.state.value.image)
            assertEquals("talk.m4a", controller.state.value.inputName)
        }

    @Test
    fun recognizingAudioSendsTheHintOpensTheResultAndNeverAsksTheImageEngines() =
        runTest {
            val reader = OnlineReader("fake", "Fake reader", "fake-model", "https://example.test/terms", "Goes to a fake.")
            val online = OnlineReading(listOf(OnlineProvider(reader, engine)), InMemoryApiKeyStore())
            // With an online reader chosen and not yet agreed to, audio is still heard on the device without a question.
            val cases = listOf<Language?>(null, Language.Russian)
            settingsStore.stored = Settings(onlineReader = reader.id)

            for (hint in cases) {
                val controller = controllerWithAudio(online)
                controller.selectLanguage(hint)

                controller.recognize()
                advanceUntilIdle()

                val state = controller.state.value
                assertEquals(hint, recognizer.lastHint)
                assertEquals(heard, state.result, "hint $hint")
                assertEquals(Screen.Result, state.screen, "hint $hint")
                assertNull(state.consentPrompt, "hint $hint")
                assertNull(state.speechProgress, "hint $hint")
                assertEquals(0, engine.calls, "hint $hint")
            }
        }

    @Test
    fun aMissingSpeechModelIsOfferedThenTheAudioIsRecognized() =
        runTest {
            // installed speech packs, pack offered (null: recognizes at once)
            val cases =
                listOf(
                    emptyList<String>() to baseSpeech.id,
                    listOf(baseSpeech.id) to null,
                    listOf(smallSpeech.id) to null,
                )

            for ((installed, offered) in cases) {
                catalog = catalogWith(*installed.toTypedArray())
                recognizer.calls = 0
                val controller = controllerWithAudio()

                controller.recognize()
                advanceUntilIdle()
                assertEquals(offered, controller.state.value.installPrompt?.packs?.singleOrNull()?.id, "installed $installed")
                assertEquals(if (offered == null) 1 else 0, recognizer.calls, "installed $installed")

                controller.confirmInstall()
                advanceUntilIdle()
                assertEquals(1, recognizer.calls, "installed $installed")
                assertEquals(heard, controller.state.value.result, "installed $installed")
            }
        }

    @Test
    fun progressIsShownWhileRecognizingAndGoneAfterwards() =
        runTest {
            recognizer.progress = SpeechProgress(12.seconds, 60.seconds)
            recognizer.gate = CompletableDeferred()
            val controller = controllerWithAudio()

            controller.recognize()
            runCurrent()

            assertEquals(Activity.Recognizing, controller.state.value.activity)
            assertEquals(SpeechProgress(12.seconds, 60.seconds), controller.state.value.speechProgress)

            recognizer.gate?.complete(Unit)
            advanceUntilIdle()

            assertNull(controller.state.value.speechProgress)
            assertEquals(Activity.Idle, controller.state.value.activity)
        }

    @Test
    fun cancelStopsAtOnceAndALateReportOfTheEngineIsIgnored() =
        runTest {
            recognizer.progress = SpeechProgress(12.seconds, 60.seconds)
            recognizer.lateReport = SpeechProgress(24.seconds, 60.seconds)
            recognizer.gate = CompletableDeferred()
            val controller = controllerWithAudio()
            controller.recognize()
            runCurrent()

            controller.handleBack()
            assertEquals(Activity.Cancelling, controller.state.value.activity)
            recognizer.gate?.complete(Unit)
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(Activity.Idle, state.activity)
            assertNull(state.speechProgress)
            assertNull(state.result)
            assertEquals(Screen.Home, state.screen)
            assertEquals(true, state.canRecognize)
        }

    @Test
    fun audioWithoutSpeechAndAFailureStayOnHomeWithANotice() =
        runTest {
            val cases: List<Pair<Outcome<RecognitionResult>, Notice>> =
                listOf(
                    Outcome.Success(heard.copy(text = "")) to Notice("No speech was heard in talk.m4a.", isError = false),
                    Outcome.Failure("damaged file") to Notice("damaged file", isError = true),
                )

            for ((outcome, notice) in cases) {
                recognizer.outcome = outcome
                val controller = controllerWithAudio()
                controller.selectTarget(Language.German)

                controller.recognize()
                advanceUntilIdle()

                val state = controller.state.value
                assertEquals(notice, state.notice)
                assertEquals(Screen.Home, state.screen)
                assertNull(state.result)
                assertNull(state.translation)
                assertEquals(Activity.Idle, state.activity)
            }
        }

    @Test
    fun theTranscriptIsTranslatedAndSavedUnderTheNameOfTheAudio() =
        runTest {
            val controller = controllerWithAudio()
            controller.selectTarget(Language.German)
            controller.recognize()
            advanceUntilIdle()

            val cases = listOf(false to "talk.txt", true to "talk.de.txt")
            for ((translated, name) in cases) {
                controller.saveResult(translated)
                advanceUntilIdle()

                assertEquals(name, saver.savedName)
            }
            assertEquals(Language.German, controller.state.value.translation?.to)
        }

    @Test
    fun aLanguageIsMarkedForDownloadByTheModelsOfTheInput() =
        runTest {
            catalog = catalogWith()
            val state = controller().state.value

            assertEquals("German", state.labelOf(Language.German, InputKind.Image))
            assertEquals("German (download needed)", state.labelOf(Language.German, InputKind.Audio))
        }
}
