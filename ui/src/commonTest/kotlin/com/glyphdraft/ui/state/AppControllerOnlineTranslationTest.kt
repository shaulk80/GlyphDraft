package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Settings
import com.glyphdraft.core.stub.InMemoryApiKeyStore
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal val translatorInfo = OnlineTranslator("fake", "Fake translator", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "The text goes to a fake.")
private val readerInfo = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "The image goes to a fake.")

private val chosenOnly = Settings(onlineTranslator = translatorInfo.id)
private val chosenAndAgreed = Settings(onlineTranslator = translatorInfo.id, translationConsents = setOf(translatorInfo.id))

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerOnlineTranslationTest {
    private val picker = FakePicker()
    private val reading = FakeEngine()
    private val onDevice = FakeTranslator()
    private val online = FakeTranslator()
    private val saver = FakeSaver()
    private val catalog = StubModelCatalog(StubModelCatalog.defaultPacks(), StubModelCatalog.defaultPacks().map { it.id }.toSet())
    private val installer = FakeInstaller { catalog }
    private val settingsStore = FakeSettingsStore()

    private fun TestScope.controller(
        stored: Settings,
        target: Language? = Language.German,
        provider: OnlineTranslationProvider = OnlineTranslationProvider(translatorInfo) { online },
    ): AppController {
        settingsStore.stored = stored
        val translation = OnlineTranslation(listOf(provider))
        val controller =
            AppController(this, reading, onDevice, picker, saver, catalog, installer, settingsStore, onlineTranslation = translation)
        controller.pickImage()
        advanceUntilIdle()
        controller.selectTarget(target)
        return controller
    }

    @Test
    fun theFirstTranslationAsksAndSendsNothingUntilTheUserAgrees() =
        runTest {
            val controller = controller(chosenOnly)

            controller.recognizeAndTranslate()
            advanceUntilIdle()

            val asked = controller.state.value
            assertEquals(translatorInfo, asked.translationConsentPrompt)
            assertEquals(sample, asked.session.result)
            assertEquals(false, asked.canTranslate)
            assertEquals(Activity.Idle, asked.activity)
            assertEquals(0, online.calls.size)
            assertEquals(0, onDevice.calls.size)

            controller.confirmTranslationConsent()
            advanceUntilIdle()

            val done = controller.state.value
            assertNull(done.translationConsentPrompt)
            assertEquals(listOf(Triple("hello", Language.English, Language.German)), online.calls)
            assertEquals(translatorInfo.id, done.session.translation?.onlineService)
            assertEquals(translatorInfo, done.translatedBy)
            assertEquals(setOf(translatorInfo.id), settingsStore.saves.last().translationConsents)
            assertEquals(0, onDevice.calls.size)
        }

    @Test
    fun theModelOfTheSettingsTranslatesTheText() =
        runTest {
            val big = OnlineModel("big-model", "Big model")
            val twoModels = translatorInfo.copy(models = OnlineModels(translatorInfo.models.default, listOf(big)))
            // stored model, the model that translates
            val cases = listOf(null to translatorInfo.models.default, big.id to big, "gone-model" to translatorInfo.models.default)

            for ((stored, expected) in cases) {
                val engines = twoModels.models.all.associateWith { FakeTranslator() }
                val provider = OnlineTranslationProvider(twoModels) { engines.getValue(it) }
                val controller = controller(chosenAndAgreed.copy(translationModel = stored), provider = provider)

                controller.recognizeAndTranslate()
                advanceUntilIdle()

                assertEquals(listOf(expected), engines.filterValues { it.calls.isNotEmpty() }.keys.toList(), "stored $stored")
            }
        }

    @Test
    fun aTranslationModelChosenOnScreenTranslatesTheNextTextAndIsSaved() =
        runTest {
            val big = OnlineModel("big-model", "Big model")
            val twoModels = translatorInfo.copy(models = OnlineModels(translatorInfo.models.default, listOf(big)))
            val engines = twoModels.models.all.associateWith { FakeTranslator() }
            val controller = controller(chosenAndAgreed, provider = OnlineTranslationProvider(twoModels) { engines.getValue(it) })

            controller.chooseTranslationModel(big.id)
            controller.recognizeAndTranslate()
            advanceUntilIdle()

            assertEquals(listOf(big), engines.filterValues { it.calls.isNotEmpty() }.keys.toList())
            assertEquals(listOf(chosenAndAgreed.copy(translationModel = big.id)), settingsStore.saves)
        }

    @Test
    fun anAgreedTranslatorIsNotAskedAgain() =
        runTest {
            val controller = controller(chosenAndAgreed)

            controller.recognizeAndTranslate()
            advanceUntilIdle()

            assertNull(controller.state.value.translationConsentPrompt)
            assertEquals(1, online.calls.size)
        }

    @Test
    fun withoutTheUsersAnswerNothingIsSentAndTheNextTranslationAsksAgain() =
        runTest {
            val controller = controller(chosenOnly)
            controller.recognizeAndTranslate()
            advanceUntilIdle()

            controller.dismissTranslationConsent()

            val dismissed = controller.state.value
            assertNull(dismissed.translationConsentPrompt)
            assertNull(dismissed.session.translation)
            assertEquals(emptySet(), dismissed.settings.translationConsents)
            assertEquals(false, dismissed.notice?.isError)
            assertEquals(0, online.calls.size)

            controller.translate()
            advanceUntilIdle()

            assertEquals(translatorInfo, controller.state.value.translationConsentPrompt)
            assertEquals(0, online.calls.size)
        }

    @Test
    fun theBackKeyAnswersTheQuestionWithNo() =
        runTest {
            val controller = controller(chosenOnly)
            controller.recognizeAndTranslate()
            advanceUntilIdle()

            controller.handleBack()

            assertNull(controller.state.value.translationConsentPrompt)
            assertEquals(Screen.Result, controller.state.value.screen)
            assertEquals(0, online.calls.size)
        }

    @Test
    fun anOnlineTranslationNeedsNoModelsAndTakesAPairTheModelsCannotDo() =
        runTest {
            // The default catalog has no translation model at all.
            val controller = controller(chosenAndAgreed, target = Language.Japanese)

            controller.recognizeAndTranslate()
            advanceUntilIdle()

            val state = controller.state.value
            assertNull(state.installPrompt)
            assertEquals(listOf(Triple("hello", Language.English, Language.Japanese)), online.calls)
            assertEquals("[ja] hello", state.session.translation?.text)
        }

    @Test
    fun aFailedOnlineTranslationIsReportedAndTheDeviceDoesNotTranslateInstead() =
        runTest {
            online.failure = "The online service did not answer."
            val controller = controller(chosenAndAgreed)

            controller.recognizeAndTranslate()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(Notice("The online service did not answer.", isError = true), state.notice)
            assertNull(state.session.translation)
            assertEquals(0, onDevice.calls.size)
        }

    @Test
    fun theTargetsFollowWhereTheNextTextIsTranslated() =
        runTest {
            val controller = controller(Settings())
            val onTheDevice = controller.state.value.targets

            controller.chooseTranslator(translatorInfo.id)
            val online = controller.state.value
            controller.chooseTranslator(null)

            assertEquals(emptyList(), onTheDevice)
            assertEquals(online.languages, online.targets)
            assertTrue(Language.Japanese in online.targets)
            assertEquals(emptyList(), controller.state.value.targets)
        }

    @Test
    fun choosingATranslatorIsSavedAndLooksUpItsKey() =
        runTest {
            val controller = controller(Settings())

            controller.chooseTranslator(translatorInfo.id)
            advanceUntilIdle()

            assertEquals(translatorInfo.id, settingsStore.saves.last().onlineTranslator)
            assertEquals(translatorInfo, controller.state.value.chosenTranslator)
        }

    @Test
    fun theResultSaysWhichServiceReadTheImage() =
        runTest {
            // chosen reader, expected reader of the result
            val cases = listOf(readerInfo.id to readerInfo, null to null)

            for ((chosen, expected) in cases) {
                settingsStore.stored = Settings(onlineReader = chosen, onlineConsents = setOf(readerInfo.id))
                val reader = OnlineReading(listOf(OnlineProvider(readerInfo) { FakeEngine() }), InMemoryApiKeyStore())
                val controller = AppController(this, reading, onDevice, picker, saver, catalog, installer, settingsStore, reader)
                controller.pickImage()
                advanceUntilIdle()

                controller.recognize()
                advanceUntilIdle()

                assertEquals(expected, controller.state.value.session.read?.readBy, "reader $chosen")
            }
        }
}
