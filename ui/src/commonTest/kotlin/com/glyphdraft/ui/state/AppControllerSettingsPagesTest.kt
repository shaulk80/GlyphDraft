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
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.Settings
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val TERMS = "https://example.test/terms"
private val oneModel = OnlineModels(OnlineModel("model", "Model"))
private val readers = listOf("alpha", "beta").map { OnlineReader(it, it, oneModel, TERMS, "data use") }
private val translators = listOf("alpha", "beta").map { OnlineTranslator(it, it, oneModel, TERMS, "data use") }
private val recognizers = listOf("beta", "gamma").map { OnlineRecognizer(it, it, "note", TERMS, "data use") }

/** Everything agreed to, so that a test sees what a withdrawal leaves. */
private val allAgreed =
    Settings(
        onlineReader = "alpha",
        onlineTranslator = "beta",
        onlineRecognizer = "beta",
        onlineConsents = setOf("alpha", "beta"),
        recognitionConsents = setOf("beta", "gamma"),
        translationConsents = setOf("alpha", "beta"),
        audioTranslationConsents = setOf("alpha", "beta"),
        typedTranslationConsents = setOf("alpha", "beta"),
    )

/** The pages of Settings, the consents on them and the keys (M11 task 4, decision 0055). */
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
        val speechPack = ModelPack("speech", "Speech", setOf(Language.English), 1, kind = PackKind.Speech)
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
    fun aWithdrawnConsentIsGoneForThatKindAndServiceOnlyAndIsSaved() =
        runTest {
            // the kind, the service, the settings that are left
            val cases =
                listOf(
                    Triple(SentKind.Images, "alpha", allAgreed.copy(onlineConsents = setOf("beta"))),
                    Triple(SentKind.Audio, "beta", allAgreed.copy(recognitionConsents = setOf("gamma"))),
                    Triple(SentKind.ImageText, "beta", allAgreed.copy(translationConsents = setOf("alpha"))),
                    Triple(SentKind.AudioText, "beta", allAgreed.copy(audioTranslationConsents = setOf("alpha"))),
                    Triple(SentKind.TypedText, "alpha", allAgreed.copy(typedTranslationConsents = setOf("beta"))),
                )
            assertEquals(SentKind.entries, cases.map { it.first })

            for ((kind, service, left) in cases) {
                val controller = controller(stored = allAgreed)

                controller.withdrawConsent(kind, service)
                advanceUntilIdle()

                assertEquals(left, controller.state.value.settings, "$kind")
                assertEquals(left, settingsStore.saves.last(), "$kind")
            }
        }

    @Test
    fun afterAWithdrawalTheNextImageIsAskedForAgainBeforeItIsSent() =
        runTest {
            val controller = controller(stored = allAgreed)
            controller.pickImage()
            advanceUntilIdle()

            controller.withdrawConsent(SentKind.Images, "alpha")
            controller.recognize()
            advanceUntilIdle()

            assertEquals("alpha", controller.state.value.consentPrompt?.id)
            assertEquals(0, online.calls)

            controller.confirmConsent()
            advanceUntilIdle()

            assertEquals(1, online.calls)
            assertEquals(setOf("alpha", "beta"), settingsStore.saves.last().onlineConsents)
        }

    @Test
    fun theConsentsOfAStepNameTheKindAndTheServiceAlsoOfOnesNotChosenNow() =
        runTest {
            val settings = Settings(onlineConsents = setOf("beta", "gone"), translationConsents = setOf("alpha"), typedTranslationConsents = setOf("alpha", "beta"))
            val state = controller(stored = settings).state.value
            val alpha = OnlineService("alpha", "alpha")
            val beta = OnlineService("beta", "beta")

            val expected =
                mapOf(
                    OnlineStep.Reading to listOf(Consent(SentKind.Images, beta)),
                    OnlineStep.Speech to emptyList(),
                    OnlineStep.Translation to
                        listOf(Consent(SentKind.ImageText, alpha), Consent(SentKind.TypedText, alpha), Consent(SentKind.TypedText, beta)),
                )
            for ((step, consents) in expected) {
                assertEquals(consents, state.consentsOf(step), "$step")
            }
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
