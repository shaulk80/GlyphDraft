package com.glyphdraft.ui.state

import com.glyphdraft.core.ApiKeyStore
import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val hintReader = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", ServiceFact.OpenAiGetsImage)
private val doubted = RecognitionResult("garbage", Language.Hebrew, detected = false, lowQuality = true)
private val readOnline = RecognitionResult("read online", Language.Hebrew, detected = false)

/** A store that cannot read its key, as with a damaged key file. */
private class UnreadableKeyStore : ApiKeyStore {
    override suspend fun load(readerId: String): Outcome<String?> = Outcome.Failure("Cannot read the stored API key.")

    override suspend fun save(readerId: String, key: String): Outcome<Unit> = Outcome.Failure("Cannot save the API key.")

    override suspend fun remove(readerId: String): Outcome<Unit> = Outcome.Failure("Cannot remove the API key.")
}

/** The hint of a doubted reading on the device offers one reading by the first online reader, and changes no setting. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerOnlineHintTest {
    private val onDevice = FakeEngine(Outcome.Success(doubted))
    private val online = FakeEngine(Outcome.Success(readOnline))
    private val settingsStore = FakeSettingsStore()
    private val catalog = StubModelCatalog(installed = setOf("latin-cjk", "eslav", "hebrew"))
    private var keys: ApiKeyStore = InMemoryApiKeyStore()

    /** An app that has read the image on the device already. */
    private fun TestScope.controllerAfterReading(settings: Settings = Settings(serviceConsents = setOf(hintReader.id)), readers: Boolean = true): AppController {
        settingsStore.stored = settings
        val reading = if (readers) OnlineReading(listOf(OnlineProvider(hintReader) { online }), keys) else OnlineReading.None
        val controller = AppController(this, onDevice, FakeTranslator(), FakePicker(), FakeSaver(), catalog, FakeInstaller { catalog }, settingsStore, reading)
        controller.pickImage()
        advanceUntilIdle()
        controller.recognize()
        advanceUntilIdle()
        return controller
    }

    private suspend fun storeKey() {
        keys.save(hintReader.id, "secret-key")
    }

    @Test
    fun aDoubtedReadingIsReadOnceOnlineAndTheSettingsStayOnTheDevice() =
        runTest {
            storeKey()
            val controller = controllerAfterReading()
            assertTrue(controller.state.value.canReadOnline)

            controller.readOnline()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(readOnline, state.session.result)
            assertEquals(1, online.calls)
            assertEquals(1, onDevice.calls)
            assertNull(state.settings.onlineReader)
            assertNull(state.onceReader)
            assertEquals(listOf(Screen.Home), state.backStack)
            assertEquals(WorkTab.Text, state.tab)
            assertFalse(state.canReadOnline)
            assertEquals(emptyList(), settingsStore.saves)

            // The next image is read on the device again.
            controller.pickImage()
            advanceUntilIdle()
            controller.recognize()
            advanceUntilIdle()

            assertEquals(1, online.calls)
            assertEquals(2, onDevice.calls)
        }

    @Test
    fun withoutAUsableKeySettingsOpenAndNothingIsSent() =
        runTest {
            // the key store, expected status, expected notice
            val cases: List<Triple<ApiKeyStore, KeyStatus, Message>> =
                listOf(
                    Triple(InMemoryApiKeyStore(), KeyStatus.Missing, Message.KeyNeeded(hintReader.name)),
                    Triple(UnreadableKeyStore(), KeyStatus.Unreadable, Message.KeyToEnterAgain(hintReader.name)),
                )

            for ((store, status, message) in cases) {
                online.calls = 0
                keys = store
                val controller = controllerAfterReading()

                controller.readOnline()
                advanceUntilIdle()

                val state = controller.state.value
                assertEquals(Screen.Settings, state.screen, "$status")
                assertEquals(status, state.keys[hintReader.id], "$status")
                assertEquals(Notice(message), state.notice, "$status")
                assertEquals(0, online.calls, "$status")
                assertEquals(doubted, state.session.result, "$status")
                assertEquals(Activity.Idle, state.activity, "$status")
            }
        }

    @Test
    fun withoutConsentTheUsualQuestionComesFirstAndAgreeingReadsOnce() =
        runTest {
            storeKey()
            val controller = controllerAfterReading(Settings())

            controller.readOnline()
            advanceUntilIdle()

            assertEquals(hintReader.id, controller.state.value.consentPrompt?.service?.id)
            assertEquals(0, online.calls)

            controller.confirmConsent()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(1, online.calls)
            assertEquals(readOnline, state.session.result)
            assertNull(state.settings.onlineReader)
            assertEquals(setOf(hintReader.id), state.settings.serviceConsents)
            // No model download is offered on the way: the online reader needs none.
            assertNull(state.installPrompt)
        }

    @Test
    fun refusingTheConsentSendsNothingAndForgetsTheOneTimeReading() =
        runTest {
            storeKey()
            val controller = controllerAfterReading(Settings())
            controller.readOnline()
            advanceUntilIdle()

            controller.dismissConsent()
            advanceUntilIdle()

            val state = controller.state.value
            assertNull(state.consentPrompt)
            assertNull(state.onceReader)
            assertEquals(0, online.calls)

            // A reading on the device that follows is not sent online.
            controller.recognize()
            advanceUntilIdle()

            assertEquals(0, online.calls)
            assertEquals(2, onDevice.calls)
        }

    @Test
    fun theHintReadsWithTheReaderThatHasAKeyAndAsksForItsOwnConsent() =
        runTest {
            val other = hintReader.copy(id = "other", name = "Other reader")
            val otherEngine = FakeEngine(Outcome.Success(readOnline))
            keys.save(other.id, "secret-key")
            settingsStore.stored = Settings(serviceConsents = setOf(hintReader.id))
            val reading = OnlineReading(listOf(OnlineProvider(hintReader) { online }, OnlineProvider(other) { otherEngine }), keys)
            val controller = AppController(this, onDevice, FakeTranslator(), FakePicker(), FakeSaver(), catalog, FakeInstaller { catalog }, settingsStore, reading)
            controller.pickImage()
            advanceUntilIdle()

            controller.recognize()
            advanceUntilIdle()

            // The keys are looked up with the doubted result, before Settings was ever opened.
            assertEquals(other, controller.state.value.hintReader)

            controller.readOnline()
            advanceUntilIdle()

            assertEquals(other.id, controller.state.value.consentPrompt?.service?.id)

            controller.confirmConsent()
            advanceUntilIdle()

            assertEquals(1, otherEngine.calls)
            assertEquals(0, online.calls)
            assertEquals(other, controller.state.value.session.read?.readBy)
        }

    @Test
    fun aFailedOnlineReadingKeepsTheReadingOfTheDevice() =
        runTest {
            storeKey()
            online.outcome = Outcome.Failure("The key is not accepted.")
            val controller = controllerAfterReading()

            controller.readOnline()
            advanceUntilIdle()

            val state = controller.state.value
            assertEquals(failed("The key is not accepted."), state.notice)
            assertEquals(doubted, state.session.result)
            assertNull(state.onceReader)
            assertTrue(state.canReadOnline)
        }

    @Test
    fun theHintIsNotOfferedWhereItDoesNotApply() =
        runTest {
            storeKey()
            // name, the result of the device, whether the app has online readers
            val cases =
                listOf(
                    Triple("the reading is good", doubted.copy(lowQuality = false), true),
                    Triple("no online reader in this app", doubted, false),
                )

            for ((name, result, readers) in cases) {
                onDevice.outcome = Outcome.Success(result)
                online.calls = 0
                val controller = controllerAfterReading(readers = readers)

                assertFalse(controller.state.value.canReadOnline, name)
                controller.readOnline()
                advanceUntilIdle()

                assertEquals(0, online.calls, name)
                assertEquals(result, controller.state.value.session.result, name)
            }
        }

    @Test
    fun whenImagesAreReadOnlineAlreadyThereIsNoHint() =
        runTest {
            storeKey()
            val controller = controllerAfterReading(Settings(onlineReader = hintReader.id, serviceConsents = setOf(hintReader.id)))
            online.outcome = Outcome.Success(readOnline.copy(lowQuality = true))
            controller.recognize()
            advanceUntilIdle()

            assertEquals(true, controller.state.value.session.result?.lowQuality)
            assertFalse(controller.state.value.canReadOnline)
        }
}
