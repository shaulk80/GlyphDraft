package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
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
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.PackName
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val TERMS = "https://example.test/terms"
private val oneModel = OnlineModels(OnlineModel("model", "Model"))
private val readers = listOf("alpha", "beta").map { OnlineReader(it, it, oneModel, TERMS, ServiceFact.OpenAiGetsImage) }
private val translators = listOf("alpha", "beta").map { OnlineTranslator(it, it, oneModel, TERMS, ServiceFact.OpenAiGetsText) }
private val recognizers = listOf("beta", "gamma").map { OnlineRecognizer(it, it, ServiceFact.OpenAiSpeechPrice, TERMS, ServiceFact.OpenAiGetsAudio) }

/** Everything agreed to, so that a test sees what a withdrawal leaves. */
private val allAgreed =
    Settings(
        onlineReader = "alpha",
        onlineTranslator = "beta",
        onlineRecognizer = "beta",
        serviceConsents = setOf("alpha", "beta", "gamma"),
    )

/** The pages of Settings, the consent for each service (decision 0060) and the keys (decision 0055). */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerSettingsPagesTest {
    private val settingsStore = FakeSettingsStore()
    private val keys = InMemoryApiKeyStore()
    private val online = FakeEngine()
    private val catalog = StubModelCatalog(StubModelCatalog.defaultPacks(), StubModelCatalog.defaultPacks().map { it.id }.toSet())

    private fun TestScope.controller(layout: AppLayout = AppLayout.Phone, stored: Settings = Settings()): AppController {
        settingsStore.stored = stored
        val hearing = OnlineRecognition(recognizers.map { OnlineRecognitionProvider(it, FakeRecognizer()) })
        val controller =
            AppController(
                this, FakeEngine(), FakeTranslator(), FakePicker(), FakeSaver(), catalog, FakeInstaller { catalog }, settingsStore,
                OnlineReading(readers.map { reader -> OnlineProvider(reader) { online } }, keys),
                SpeechInput(FakeAudioPicker(), FakeRecognizer(), hearing),
                onlineTranslation = OnlineTranslation(translators.map { translator -> OnlineTranslationProvider(translator) { FakeTranslator() } }),
                layout = layout,
            )
        advanceUntilIdle()
        return controller
    }

    @Test
    fun backGoesFromPageToPageOnAPhoneAndLeavesTheTabsOfAComputerAtOnce() =
        runTest {
            // the layout, where Settings open, the pages that Back leads to before Home
            val cases =
                listOf(
                    Triple(AppLayout.Phone, SettingsPage.Overview, listOf(SettingsPage.Reading, SettingsPage.Overview)),
                    Triple(AppLayout.Pc, SettingsPage.General, emptyList()),
                )

            for ((layout, first, way) in cases) {
                val controller = controller(layout)
                controller.openSettings()
                assertEquals(first, controller.state.value.settingsPage, "$layout")

                controller.showSettingsPage(SettingsPage.Reading)
                controller.showSettingsPage(SettingsPage.ApiKeys)
                controller.showSettingsPage(SettingsPage.ApiKeys)
                assertEquals(SettingsPage.ApiKeys, controller.state.value.settingsPage, "$layout")

                for (page in way) {
                    controller.handleBack()
                    assertEquals(Screen.Settings, controller.state.value.screen, "$layout")
                    assertEquals(page, controller.state.value.settingsPage, "$layout")
                }
                controller.handleBack()
                assertEquals(Screen.Home, controller.state.value.screen, "$layout")

                controller.openSettings()
                assertEquals(first, controller.state.value.settingsPage, "$layout, opened again")
            }
        }

    @Test
    fun aPageOpenedFromElsewhereLeadsBackThere() =
        runTest {
            for (layout in AppLayout.entries) {
                val controller = controller(layout)

                controller.openSettings(SettingsPage.ApiKeys)
                assertEquals(SettingsPage.ApiKeys, controller.state.value.settingsPage, "$layout")

                controller.back()
                assertEquals(Screen.Home, controller.state.value.screen, "$layout")
            }
        }

    @Test
    fun noPageShowsWhileSettingsAreClosed() =
        runTest {
            val controller = controller()

            controller.showSettingsPage(SettingsPage.Reading)

            assertEquals(Screen.Home, controller.state.value.screen)
            assertEquals(SettingsPage.Overview, controller.state.value.settingsPage)
        }

    @Test
    fun onlyPagesWithSomethingToSetAreOffered() {
        val speechPack = ModelPack("speech", PackName.SmallerSpeech, setOf(Language.English), 1, kind = PackKind.Speech)
        val always = listOf(SettingsPage.General, SettingsPage.Reading, SettingsPage.About)
        // what the app has, the pages it offers beside those that are always there
        val cases =
            listOf(
                AppState() to emptySet(),
                AppState(offersAudio = true) to setOf(SettingsPage.Speech),
                AppState(packs = listOf(speechPack)) to setOf(SettingsPage.Speech),
                AppState(onlineReaders = readers) to setOf(SettingsPage.ApiKeys),
                AppState(onlineTranslators = translators) to setOf(SettingsPage.Translation, SettingsPage.ApiKeys),
            )

        for ((state, more) in cases) {
            assertEquals((always + more).sorted(), state.offeredSettingsPages, "$more")
        }
    }

    @Test
    fun aWithdrawnConsentIsGoneForThatServiceOnlyAndIsSaved() =
        runTest {
            val controller = controller(stored = allAgreed)

            controller.withdrawConsent("beta")
            advanceUntilIdle()

            val left = allAgreed.copy(serviceConsents = setOf("alpha", "gamma"))
            assertEquals(left, controller.state.value.settings)
            assertEquals(left, settingsStore.saves.last())
        }

    @Test
    fun afterAWithdrawalTheNextImageIsAskedForAgainBeforeItIsSent() =
        runTest {
            val controller = controller(stored = allAgreed)
            controller.pickImage()
            advanceUntilIdle()

            controller.withdrawConsent("alpha")
            controller.recognize()
            advanceUntilIdle()

            assertEquals(ConsentRequest(OnlineService("alpha", "alpha"), OnlineStep.Reading), controller.state.value.consentPrompt)
            assertEquals(0, online.calls)

            controller.confirmConsent()
            advanceUntilIdle()

            assertEquals(1, online.calls)
            assertEquals(allAgreed.serviceConsents, settingsStore.saves.last().serviceConsents)
        }

    @Test
    fun oneAnswerCoversEveryStepOfAServiceAndNoOtherService() =
        runTest {
            val controller = controller(stored = Settings(onlineReader = "beta", onlineRecognizer = "beta", onlineTranslator = "beta"))
            controller.pickImage()
            advanceUntilIdle()
            controller.pickAudio()
            advanceUntilIdle()
            controller.selectTarget(Language.German)

            controller.chooseInput(InputKind.Image)
            controller.recognizeAndTranslate()
            advanceUntilIdle()
            assertEquals(OnlineStep.Reading, controller.state.value.consentPrompt?.step)
            controller.confirmConsent()
            advanceUntilIdle()
            assertNull(controller.state.value.consentPrompt, "the text of the image")
            assertEquals("beta", controller.state.value.session.translation?.onlineService)

            controller.chooseInput(InputKind.Audio)
            controller.recognizeAndTranslate()
            advanceUntilIdle()
            assertNull(controller.state.value.consentPrompt, "the audio and its text")
            assertEquals("beta", controller.state.value.session.read?.heardBy?.id)

            controller.edits.clear()
            controller.edits.edit("my words")
            controller.selectLanguage(Language.English)
            controller.translate()
            advanceUntilIdle()
            assertNull(controller.state.value.consentPrompt, "a typed text")
            assertEquals("beta", controller.state.value.session.translation?.onlineService)

            controller.edits.clear()
            controller.chooseRecognizer("gamma")
            controller.recognize()
            advanceUntilIdle()
            assertEquals("gamma", controller.state.value.consentPrompt?.service?.id)
        }

    @Test
    fun openingSettingsLooksUpTheKeyOfEveryServiceAlsoOfOnesNotChosen() =
        runTest {
            assertEquals(Outcome.Success(Unit), keys.save("gamma", "secret-key"))
            val controller = controller()

            controller.openSettings()
            advanceUntilIdle()

            val expected = mapOf("alpha" to KeyStatus.Missing, "beta" to KeyStatus.Missing, "gamma" to KeyStatus.Stored)
            assertEquals(expected, controller.state.value.keys)
        }
}
