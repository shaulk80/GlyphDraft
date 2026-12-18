package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.ui.removeNotes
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

internal val talk = AudioInput("talk.m4a", 1_000) { Outcome.Failure("the fake recognizer opens nothing") }
internal val heard = RecognitionResult("good morning", Language.English, detected = true)

private val baseSpeech =
    ModelPack("speech-base", "Speech", Language.Supported.toSet(), 78, kind = PackKind.Speech)
private val smallSpeech =
    ModelPack("speech-small", "Speech (more accurate)", Language.Supported.toSet(), 250, kind = PackKind.Speech)
private val germanModel =
    ModelPack("mt-en-de", "English to German", emptySet(), 100, TranslationDirection(Language.English, Language.German))

internal class FakeAudioPicker(var outcome: Outcome<AudioInput?> = Outcome.Success(talk)) : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> = outcome
}

/** Reports [progress] and then waits on [gate] when set, like a native step that cannot be interrupted. */
internal class FakeRecognizer(var outcome: Outcome<RecognitionResult> = Outcome.Success(heard)) : SpeechRecognizer {
    var progress: SpeechProgress? = null
    var gate: CompletableDeferred<Unit>? = null
    var lateReport: SpeechProgress? = null
    var calls = 0
    var lastHint: Language? = null
    var lastModel: String? = null

    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        calls++
        lastHint = languageHint
        lastModel = model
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
            assertEquals(InputKind.Image, controller.state.value.session.inputKind)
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

                assertEquals(talk, controller.state.value.session.audio?.input, "$outcome")
                assertEquals(notice, controller.state.value.notice, "$outcome")
                assertEquals(Activity.Idle, controller.state.value.activity, "$outcome")
            }
        }

    @Test
    fun switchingTheInputKeepsBothFilesAndTheText() =
        runTest {
            val controller = controllerWithAudio()
            assertEquals(true, controller.state.value.canRecognize)
            controller.recognize()
            advanceUntilIdle()
            controller.back()

            controller.chooseInput(InputKind.Image)

            assertEquals(talk, controller.state.value.session.audio?.input)
            assertEquals(heard, controller.state.value.session.result)
            assertEquals(false, controller.state.value.canRecognize, "no image was chosen yet")
            controller.pickImage()
            advanceUntilIdle()
            controller.chooseInput(InputKind.Audio)
            assertEquals(photo, controller.state.value.session.image?.input)
            assertEquals("talk.m4a", controller.state.value.inputName)
            assertEquals(heard, controller.state.value.session.result)
        }

    @Test
    fun theTextOfAudioKeepsItsNameAndItsConsentAfterAnImageWasChosen() =
        runTest {
            val online = FakeTranslator()
            val imagesAgreed = Settings(onlineTranslator = translatorInfo.id, translationConsents = setOf(translatorInfo.id))
            val controller = recognizedSpeech(imagesAgreed, online)
            controller.dismissTranslationConsent()
            controller.back()
            controller.chooseInput(InputKind.Image)
            controller.pickImage()
            advanceUntilIdle()

            controller.openResult()
            controller.saveText()
            advanceUntilIdle()
            controller.translate()
            advanceUntilIdle()

            assertEquals("talk.txt", saver.savedName)
            assertEquals(translatorInfo, controller.state.value.translationConsentPrompt)
            assertEquals(0, online.calls.size)

            controller.confirmTranslationConsent()
            advanceUntilIdle()

            assertEquals(1, online.calls.size)
            assertEquals(setOf(translatorInfo.id), settingsStore.saves.last().audioTranslationConsents)
        }

    @Test
    fun recognizingAudioSendsTheHintOpensTheResultAndNeverAsksTheImageEngines() =
        runTest {
            val reader = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "Goes to a fake.")
            val online = OnlineReading(listOf(OnlineProvider(reader) { engine }), InMemoryApiKeyStore())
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
                assertEquals(heard, state.session.result, "hint $hint")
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
                assertEquals(heard, controller.state.value.session.result, "installed $installed")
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
            assertNull(state.session.result)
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

                controller.recognizeAndTranslate()
                advanceUntilIdle()

                val state = controller.state.value
                assertEquals(notice, state.notice)
                assertEquals(Screen.Home, state.screen)
                assertNull(state.session.result)
                assertNull(state.session.translation)
                assertEquals(Activity.Idle, state.activity)
            }
        }

    @Test
    fun theTranscriptIsTranslatedAndSavedUnderTheNameOfTheAudio() =
        runTest {
            val controller = controllerWithAudio()
            controller.selectTarget(Language.German)
            controller.recognizeAndTranslate()
            advanceUntilIdle()

            val cases = listOf(controller::saveText to "talk.txt", controller::saveTranslation to "talk.de.txt")
            for ((save, name) in cases) {
                save()
                advanceUntilIdle()

                assertEquals(name, saver.savedName)
            }
            assertEquals(Language.German, controller.state.value.session.translation?.to)
        }

    @Test
    fun aLanguageIsMarkedForDownloadByTheModelsOfTheInput() =
        runTest {
            catalog = catalogWith()
            val state = controller().state.value

            assertEquals("German", state.labelOf(Language.German, InputKind.Image))
            assertEquals("German (download needed)", state.labelOf(Language.German, InputKind.Audio))
        }

    @Test
    fun theChosenSpeechModelIsSavedAndGoesToTheRecognizer() =
        runTest {
            catalog = catalogWith(baseSpeech.id, smallSpeech.id)
            val controller = controllerWithAudio()
            val cases = listOf<String?>(null, baseSpeech.id, smallSpeech.id)

            for (chosen in cases) {
                controller.selectSpeechModel(chosen)
                controller.recognize()
                advanceUntilIdle()

                assertEquals(chosen, recognizer.lastModel)
                assertEquals(chosen, settingsStore.saves.last().speechModel)
            }
        }

    @Test
    fun twoInstalledSpeechModelsMakeAChoiceAndTheMoreAccurateOneIsInUseUnlessAnotherIsChosen() =
        runTest {
            catalog = catalogWith(baseSpeech.id, smallSpeech.id)
            val controller = controller()
            advanceUntilIdle()
            assertEquals(true, controller.state.value.choosesSpeechModel)
            assertEquals(smallSpeech, controller.state.value.activeSpeechPack)

            controller.selectSpeechModel(baseSpeech.id)

            assertEquals(baseSpeech, controller.state.value.activeSpeechPack)
        }

    @Test
    fun aSpeechModelIsRemovedOnlyAfterTheConfirmationAndTheChoiceOfItIsForgotten() =
        runTest {
            catalog = catalogWith(baseSpeech.id, smallSpeech.id)
            val controller = controller()
            controller.selectSpeechModel(smallSpeech.id)
            advanceUntilIdle()

            controller.requestRemove(smallSpeech)
            advanceUntilIdle()
            assertEquals(smallSpeech, controller.state.value.removePrompt)
            assertEquals(emptyList(), installer.removed)

            controller.dismissRemove()
            controller.requestRemove(smallSpeech)
            controller.confirmRemove()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(listOf(smallSpeech.id), installer.removed)
            assertNull(state.removePrompt)
            assertEquals(false, state.isInstalled(smallSpeech))
            assertEquals(true, state.isInstalled(baseSpeech))
            assertNull(state.settings.speechModel)
            assertEquals(Notice("Removed Speech (more accurate).", isError = false), state.notice)
        }

    @Test
    fun aFailedRemovalIsShownAndTheChoiceStays() =
        runTest {
            catalog = catalogWith(baseSpeech.id, smallSpeech.id)
            installer.removeOutcome = Outcome.Failure("Model files could not be removed: locked")
            val controller = controller()
            controller.selectSpeechModel(smallSpeech.id)

            controller.requestRemove(smallSpeech)
            controller.confirmRemove()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(Notice("Model files could not be removed: locked", isError = true), state.notice)
            assertEquals(smallSpeech.id, state.settings.speechModel)
            assertEquals(Activity.Idle, state.activity)
        }

    @Test
    fun onlyAnInstalledSpeechPackCanBeRemovedAndNotWhileBusy() =
        runTest {
            catalog = catalogWith(baseSpeech.id)
            val controller = controllerWithAudio()
            val refused = listOf(smallSpeech, germanModel, StubModelCatalog.defaultPacks().first())

            for (pack in refused) {
                controller.requestRemove(pack)

                assertNull(controller.state.value.removePrompt, pack.id)
            }

            recognizer.gate = CompletableDeferred()
            controller.recognize()
            runCurrent()
            controller.requestRemove(baseSpeech)

            assertNull(controller.state.value.removePrompt)
            recognizer.gate?.complete(Unit)
            advanceUntilIdle()
        }

    @Test
    fun theRemovalNotesSayWhatStopsWorkingOnlyForTheLastSpeechModel() =
        runTest {
            val cases = mapOf(setOf(baseSpeech.id) to true, setOf(baseSpeech.id, smallSpeech.id) to false)

            for ((installed, warns) in cases) {
                catalog = catalogWith(*installed.toTypedArray())
                val state = controller().state.value

                val notes = removeNotes(baseSpeech, state)

                assertEquals(warns, notes.any { "cannot be read" in it }, "installed=$installed")
            }
        }

    @Test
    fun theTextOfAudioGoesOnlineOnlyAfterItsOwnConsent() =
        runTest {
            val id = translatorInfo.id
            // stored settings, whether the user is asked before the text of the speech goes out
            val cases =
                listOf(
                    Settings(onlineTranslator = id) to true,
                    Settings(onlineTranslator = id, translationConsents = setOf(id)) to true,
                    Settings(onlineTranslator = id, audioTranslationConsents = setOf(id)) to false,
                )

            for ((stored, asks) in cases) {
                val online = FakeTranslator()
                val controller = recognizedSpeech(stored, online)

                val state = controller.state.value
                assertEquals(translatorInfo.takeIf { asks }, state.translationConsentPrompt, "$stored")
                assertEquals(if (asks) 0 else 1, online.calls.size, "$stored")
                assertEquals(0, translator.calls.size, "$stored")
            }
        }

    @Test
    fun agreeingToSendTheTextOfAudioSaysNothingAboutTheTextOfImages() =
        runTest {
            val online = FakeTranslator()
            val controller = recognizedSpeech(Settings(onlineTranslator = translatorInfo.id), online)

            controller.confirmTranslationConsent()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(listOf(Triple("good morning", Language.English, Language.German)), online.calls)
            assertEquals(translatorInfo.id, state.session.translation?.onlineService)
            assertEquals(setOf(translatorInfo.id), settingsStore.saves.last().audioTranslationConsents)
            assertEquals(emptySet(), settingsStore.saves.last().translationConsents)
        }

    @Test
    fun withoutTheUsersAnswerTheTextOfAudioIsNeitherSentNorTranslatedOnTheDevice() =
        runTest {
            val online = FakeTranslator()
            val controller = recognizedSpeech(Settings(onlineTranslator = translatorInfo.id), online)

            controller.dismissTranslationConsent()
            advanceUntilIdle()

            val state = controller.state.value
            assertNull(state.session.translation)
            assertEquals(emptySet(), state.settings.audioTranslationConsents)
            assertEquals(0, online.calls.size)
            assertEquals(0, translator.calls.size)
        }

    /** A controller that has written down the chosen audio with German as the target and [online] to translate. */
    private fun TestScope.recognizedSpeech(
        stored: Settings,
        online: FakeTranslator,
    ): AppController {
        settingsStore.stored = stored
        val controller =
            AppController(
                this, engine, translator, picker, saver, catalog, installer, settingsStore,
                speech = SpeechInput(audioPicker, recognizer),
                onlineTranslation = OnlineTranslation(listOf(OnlineTranslationProvider(translatorInfo) { online })),
            )
        advanceUntilIdle()
        controller.chooseInput(InputKind.Audio)
        controller.pickAudio()
        advanceUntilIdle()
        controller.selectTarget(Language.German)
        controller.recognizeAndTranslate()
        advanceUntilIdle()

        return controller
    }
}
