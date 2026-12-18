package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineRecognition
import com.glyphdraft.core.OnlineRecognitionProvider
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.Settings
import com.glyphdraft.core.stub.StubModelCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

private val serviceInfo = OnlineRecognizer("fake-speech", "Fake hearing", "Costs nothing.", "https://example.test/terms", "The audio goes to a fake.")

private val heardOnline = heard.copy(text = "good evening")

private val chosen = Settings(onlineRecognizer = serviceInfo.id)

private val chosenAndAgreed = chosen.copy(recognitionConsents = setOf(serviceInfo.id))

private val speechPack = ModelPack("speech-base", "Speech", Language.Supported.toSet(), 78, kind = PackKind.Speech)

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerOnlineSpeechTest {
    private val onDevice = FakeRecognizer()
    private val online = FakeRecognizer(Outcome.Success(heardOnline))
    private val settingsStore = FakeSettingsStore()

    /** No speech model is installed unless a test says so: a service needs none. */
    private var catalog = catalogWith()

    private fun catalogWith(vararg installed: String): StubModelCatalog =
        StubModelCatalog(
            StubModelCatalog.defaultPacks() + speechPack,
            StubModelCatalog.defaultPacks().map { it.id }.toSet() + installed,
        )

    /** A controller with the audio chosen and [stored] as the settings. */
    private fun TestScope.controller(stored: Settings): AppController {
        settingsStore.stored = stored
        val speech =
            SpeechInput(FakeAudioPicker(), onDevice, OnlineRecognition(listOf(OnlineRecognitionProvider(serviceInfo, online))))
        val controller =
            AppController(
                this, FakeEngine(), FakeTranslator(), FakePicker(), FakeSaver(), catalog, FakeInstaller { catalog }, settingsStore,
                speech = speech,
            )
        advanceUntilIdle()
        controller.chooseInput(InputKind.Audio)
        controller.pickAudio()
        advanceUntilIdle()
        return controller
    }

    @Test
    fun audioGoesToAServiceOnlyWhenItIsChosenAndAgreedTo() =
        runTest {
            catalog = catalogWith(speechPack.id)
            // stored settings, question asked, calls on the device, calls online
            val cases =
                listOf(
                    Case(Settings(), asks = false, device = 1, service = 0),
                    Case(Settings(onlineRecognizer = "gone"), asks = false, device = 1, service = 0),
                    Case(chosen, asks = true, device = 0, service = 0),
                    // A consent for images or for the text of audio is not one for the audio itself.
                    Case(
                        chosen.copy(onlineConsents = setOf(serviceInfo.id), audioTranslationConsents = setOf(serviceInfo.id)),
                        asks = true,
                        device = 0,
                        service = 0,
                    ),
                    Case(chosenAndAgreed, asks = false, device = 0, service = 1),
                )

            for (case in cases) {
                onDevice.calls = 0
                online.calls = 0
                val controller = controller(case.stored)

                controller.recognize()
                advanceUntilIdle()

                assertEquals(serviceInfo.takeIf { case.asks }, controller.state.value.recognitionConsentPrompt, "$case")
                assertEquals(case.device, onDevice.calls, "$case")
                assertEquals(case.service, online.calls, "$case")
                assertEquals(serviceInfo.takeIf { case.service > 0 }, controller.state.value.session.read?.heardBy, "$case")
            }
        }

    @Test
    fun agreeingSendsTheAudioWithTheHintAndIsAskedOnce() =
        runTest {
            val controller = controller(chosen)
            controller.selectLanguage(Language.Hebrew)
            controller.recognize()
            advanceUntilIdle()

            controller.confirmRecognitionConsent()
            advanceUntilIdle()

            var state = controller.state.value
            assertEquals(Language.Hebrew, online.lastHint)
            assertEquals(heardOnline, state.session.result)
            assertEquals(Screen.Result, state.screen)
            assertEquals(setOf(serviceInfo.id), settingsStore.saves.last().recognitionConsents)

            controller.back()
            controller.recognize()
            advanceUntilIdle()

            state = controller.state.value
            assertNull(state.recognitionConsentPrompt)
            assertEquals(2, online.calls)
        }

    @Test
    fun withoutTheUsersAnswerNothingIsSentAndNothingIsHeardOnTheDevice() =
        runTest {
            catalog = catalogWith(speechPack.id)
            val cases = listOf<Pair<String, (AppController) -> Unit>>(
                "Cancel" to { it.dismissRecognitionConsent() },
                "Back" to { it.handleBack() },
            )

            for ((name, answer) in cases) {
                val controller = controller(chosen)
                controller.recognize()
                advanceUntilIdle()
                assertEquals(true, controller.state.value.asking, name)
                assertEquals(false, controller.state.value.canRecognize, name)

                answer(controller)
                advanceUntilIdle()

                val state = controller.state.value
                assertNull(state.recognitionConsentPrompt, name)
                assertNull(state.session.result, name)
                assertEquals(Screen.Home, state.screen, name)
                assertEquals(emptySet(), state.settings.recognitionConsents, name)
                assertEquals(0, online.calls, name)
                assertEquals(0, onDevice.calls, name)
            }
        }

    @Test
    fun aServiceNeedsNoSpeechModelAndNoLanguageIsMarkedForDownload() =
        runTest {
            // stored settings, whether the download of the model is offered, the label of German
            val cases =
                listOf(
                    Triple(Settings(), true, "German (download needed)"),
                    Triple(chosenAndAgreed, false, "German"),
                )

            for ((stored, offered, label) in cases) {
                val controller = controller(stored)
                assertEquals(label, controller.state.value.labelOf(Language.German, InputKind.Audio), "$stored")

                controller.recognize()
                advanceUntilIdle()

                assertEquals(offered, controller.state.value.installPrompt != null, "$stored")
            }
        }

    @Test
    fun aFailureOfTheServiceIsShownAndTheAudioIsNotHeardOnTheDeviceInstead() =
        runTest {
            catalog = catalogWith(speechPack.id)
            online.outcome = Outcome.Failure("Enter your key.")
            val controller = controller(chosenAndAgreed)

            controller.recognize()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(Notice("Enter your key.", isError = true), state.notice)
            assertNull(state.session.result)
            assertEquals(0, onDevice.calls)
        }

    @Test
    fun theChoiceOfAServiceIsSavedAndItsKeyIsLookedUp() =
        runTest {
            val controller = controller(Settings())

            controller.chooseRecognizer(serviceInfo.id)
            advanceUntilIdle()

            assertEquals(serviceInfo, controller.state.value.chosenRecognizer)
            assertEquals(serviceInfo.id, settingsStore.saves.last().onlineRecognizer)
            assertEquals(KeyStatus.Missing, controller.state.value.keys[serviceInfo.id])

            controller.chooseRecognizer(null)
            advanceUntilIdle()

            assertNull(controller.state.value.chosenRecognizer)
            assertNull(settingsStore.saves.last().onlineRecognizer)
        }

    private data class Case(val stored: Settings, val asks: Boolean, val device: Int, val service: Int)
}
