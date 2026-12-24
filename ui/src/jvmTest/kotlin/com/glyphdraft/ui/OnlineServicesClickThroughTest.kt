package com.glyphdraft.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.Settings
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubOcrEngine
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.consent_your_images
import com.glyphdraft.ui.resources.consent_your_text
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ConsentRequest
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.OnlineService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

private fun readerOf(id: String, name: String, dataUse: ServiceFact, note: ServiceFact? = null, conditions: List<ServiceFact> = emptyList()) =
    OnlineReader(id, name, OnlineModels(OnlineModel("$id-model", "$name model")), "https://example.test/$id", dataUse, note, conditions)

private fun translatorOf(id: String, name: String, dataUse: ServiceFact, note: ServiceFact? = null, conditions: List<ServiceFact> = emptyList()) =
    OnlineTranslator(id, name, OnlineModels(OnlineModel("$id-text", "$name text")), "https://example.test/$id", dataUse, note, conditions)

/** Said in both steps of a service, so the consent has to say it once. */
private val sharedConditions = listOf(ServiceFact.GoogleAudience)

private val alphaReader = readerOf("alpha", "Alpha", ServiceFact.OpenAiGetsImage)
private val betaReader = readerOf("beta", "Beta", ServiceFact.GoogleGetsImage, ServiceFact.GoogleReadingPrice, sharedConditions)
private val alphaTranslator = translatorOf("alpha", "Alpha", ServiceFact.OpenAiGetsText)
private val betaTranslator = translatorOf("beta", "Beta", ServiceFact.GoogleGetsText, ServiceFact.GoogleTranslationPrice, sharedConditions)

private class PicksNothingAtAll : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> = Outcome.Success(null)
}

private class SavesNowhere : TextSaver {
    override suspend fun save(suggestedName: String, text: String): Outcome<Boolean> = Outcome.Success(false)
}

/** The pages of Settings with two services for reading and translating, on a phone and on a computer. */
@OptIn(ExperimentalTestApi::class)
class OnlineServicesClickThroughTest {
    private val catalog = StubModelCatalog()
    private val settings = InMemorySettingsStore()

    private fun controller(layout: AppLayout) =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            StubOcrEngine(latencyMillis = 0),
            StubTranslator(latencyMillis = 0),
            PicksNothingAtAll(),
            SavesNowhere(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            settings,
            OnlineReading(
                listOf(alphaReader, betaReader).map { reader -> OnlineProvider(reader) { StubOcrEngine(latencyMillis = 0) } },
                InMemoryApiKeyStore(),
            ),
            onlineTranslation =
                OnlineTranslation(
                    listOf(alphaTranslator, betaTranslator).map { translator ->
                        OnlineTranslationProvider(translator) { StubTranslator(latencyMillis = 0) }
                    },
                ),
            layout = layout,
        )

    @Test
    fun onAPhoneAListLeadsToThePagesAndBackToIt() =
        runComposeUiTest {
            setContent { App(controller(AppLayout.Phone), "1.2.3") }
            clickSettings()

            // The list says what is set on each page.
            onNodeWithText("Theme: system, auto-detect → don't translate").assertExists()
            onAllNodes(hasText(ON_DEVICE_LABEL)).assertCountEquals(2)
            onNodeWithText("0 of 2 stored").assertExists()
            onNodeWithText("Version 1.2.3, credits").assertExists()

            click("Translation")
            choose(onlineLabel("Beta"))
            waitForText(keyUseLine("Beta", KeyStatus.Missing))
            click(ENTER_KEY_LABEL)
            enterKey("Beta")
            waitForText(keyLine(KeyStatus.Stored, listOf(OnlineStep.Translation)))

            // Back to the page that asked for the key, then to the list, then to Home.
            click("← Back")
            waitForText(keyUseLine("Beta", KeyStatus.Stored))
            click("← Back")
            waitForText(onlineLabel("Beta"))
            onNodeWithText("1 of 2 stored").assertExists()
            click("← Back")
            waitForText(CHOOSE_IMAGE_LABEL)
        }

    @Test
    fun onAComputerTheTabsStayBesideThePageAndBackLeavesSettings() =
        runComposeUiTest {
            setContent { App(controller(AppLayout.Pc), "1.2.3") }
            clickSettings()
            waitForText(START_LANGUAGES_TITLE)

            choose("Reading")
            onNode(hasText("Reading") and hasClickAction()).assertIsSelected()
            choose(onlineLabel("Alpha"))
            waitForText(leavesDeviceNote(OnlineStep.Reading, "Alpha"))
            choose("About")
            waitForText("GlyphDraft 1.2.3")
            onNodeWithText(READING_CREDITS).assertExists()
            onNodeWithText(leavesDeviceNote(OnlineStep.Reading, "Alpha")).assertDoesNotExist()

            click("Back")
            waitForText(OPEN_IMAGE_LABEL)
        }

    @Test
    fun oneKeyServesEveryStepOfAServiceAndThePageSaysWhich() =
        runComposeUiTest {
            setContent { App(controller(AppLayout.Pc), "test") }
            clickSettings()
            choose("Reading")
            choose(onlineLabel("Beta"))
            choose("Translation")
            choose(onlineLabel("Beta"))

            choose("API keys")
            waitForText(keyLine(KeyStatus.Missing, listOf(OnlineStep.Reading, OnlineStep.Translation)))
            onNodeWithText(keyLine(KeyStatus.Missing, emptyList())).assertExists()
            enterKey("Beta")
            waitForText(keyLine(KeyStatus.Stored, listOf(OnlineStep.Reading, OnlineStep.Translation)))

            for (page in listOf("Reading", "Translation")) {
                choose(page)
                waitForText(keyUseLine("Beta", KeyStatus.Stored))
            }
        }

    @Test
    fun theTermsOfAServiceAreFoldedUnlessItHasConditions() =
        runComposeUiTest {
            setContent { App(controller(AppLayout.Pc), "test") }
            clickSettings()
            choose("Translation")

            choose(onlineLabel("Alpha"))
            waitForText(termsTitle(OnlineStep.Translation, "Alpha"))
            onNodeWithText(english(alphaTranslator.dataUse)).assertDoesNotExist()
            choose(termsTitle(OnlineStep.Translation, "Alpha"))
            waitForText(english(alphaTranslator.dataUse))
            onNodeWithText("Model: alpha-text").assertExists()
            onNodeWithText("Terms: ${alphaTranslator.termsUrl}").assertExists()

            choose(onlineLabel("Beta"))
            waitForText(english(betaTranslator.conditions.single()))
            onNodeWithText(english(ServiceFact.GoogleTranslationPrice)).assertExists()
            choose(termsTitle(OnlineStep.Translation, "Beta"))
            onNodeWithText(english(betaTranslator.conditions.single())).assertDoesNotExist()
        }

    @Test
    fun theConsentForAServiceShowsOnThePagesOfItsStepsAndIsWithdrawnBesideItsKey() =
        runComposeUiTest {
            val stored = Settings(onlineReader = "beta", onlineTranslator = "beta", serviceConsents = setOf("alpha", "beta"))
            runBlocking { settings.save(stored) }
            setContent { App(controller(AppLayout.Pc), "test") }
            clickSettings()
            for (page in listOf("Reading", "Translation")) {
                choose(page)
                waitForText(consentLine("Beta", agreed = true))
            }

            choose("API keys")
            waitForText(WITHDRAWN_NOTE)
            onNodeWithContentDescription(withdrawDescription("Beta")).performScrollTo().performClick()
            waitForText(consentLine("Beta", agreed = false))
            onNodeWithText(agreedLine("Beta")).assertDoesNotExist()
            onNodeWithText(agreedLine("Alpha")).assertExists()
            assertEquals(stored.copy(serviceConsents = setOf("alpha")), runBlocking { settings.load() })

            for (page in listOf("Reading", "Translation")) {
                choose(page)
                waitForText(consentLine("Beta", agreed = false))
            }
        }

    @Test
    fun theQuestionSaysWhatTheServiceDoesInEveryStepAndRepeatsNothing() =
        runComposeUiTest {
            val state =
                AppState(
                    onlineReaders = listOf(alphaReader, betaReader),
                    onlineTranslators = listOf(alphaTranslator, betaTranslator),
                    consentPrompt = ConsentRequest(OnlineService("beta", "Beta"), OnlineStep.Translation),
                )
            setContent { ConsentDialog(state, controller(AppLayout.Pc)) }

            onNodeWithText(consentTitle("Beta")).assertExists()
            onNodeWithText(consentScope("Beta", Res.string.consent_your_images, Res.string.consent_your_text)).assertExists()
            val once =
                listOf(
                    english(ServiceFact.GoogleTranslationPrice),
                    english(betaTranslator.dataUse),
                    english(ServiceFact.GoogleReadingPrice),
                    english(betaReader.dataUse),
                    english(betaReader.conditions.single()),
                    "Terms: ${betaReader.termsUrl}",
                    ASKED_ONCE_NOTE,
                )
            for (text in once) {
                onAllNodes(hasText(text)).assertCountEquals(1)
            }
            onNodeWithText(english(alphaReader.dataUse)).assertDoesNotExist()
        }

    /** What is below the edge of the page is scrolled to first; the tabs are always in view. */
    private fun ComposeUiTest.choose(option: String) {
        // The menu bar of a computer has an "About" of its own.
        val isMenu = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList)
        onNode(hasText(option) and hasClickAction() and !isMenu).performScrollTo().performClick()
    }
}
