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

private val reader = OnlineReader("fake", "Fake reader", OnlineModels(OnlineModel("fake-model", "Fake model")), "https://example.test/terms", "The image goes to a fake.")
private val onlineResult = RecognitionResult("read online", Language.English, detected = true)

private val chosenAndAgreed = Settings(onlineReader = reader.id, serviceConsents = setOf(reader.id))
private val chosenOnly = Settings(onlineReader = reader.id)

/** A store whose every call fails, as with a key file that cannot be read or written. */
private class BrokenKeyStore : ApiKeyStore {
    override suspend fun load(readerId: String): Outcome<String?> = Outcome.Failure("Cannot read the stored API key.")

    override suspend fun save(readerId: String, key: String): Outcome<Unit> = Outcome.Failure("Cannot save the API key.")

    override suspend fun remove(readerId: String): Outcome<Unit> = Outcome.Failure("Cannot remove the API key.")
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerOnlineTest {
    private val picker = FakePicker()
    private val onDevice = FakeEngine()
    private val online = FakeEngine(Outcome.Success(onlineResult))
    private val saver = FakeSaver()
    private val catalog = StubModelCatalog(installed = emptySet())
    private val installer = FakeInstaller { catalog }
    private val settingsStore = FakeSettingsStore()
    private var keys: ApiKeyStore = InMemoryApiKeyStore()

    private fun TestScope.controller(stored: Settings, provider: OnlineProvider = OnlineProvider(reader) { online }): AppController {
        settingsStore.stored = stored
        val reading = OnlineReading(listOf(provider), keys)
        val controller = AppController(this, onDevice, FakeTranslator(), picker, saver, catalog, installer, settingsStore, reading)
        controller.pickImage()
        advanceUntilIdle()
        return controller
    }

    @Test
    fun readingOnlineNeedsNoModelsAndReadingOnTheDeviceOffersThem() =
        runTest {
            // settings, whether a download is offered, calls of the online engine
            val cases = listOf(Triple(chosenAndAgreed, false, 1), Triple(Settings(serviceConsents = setOf(reader.id)), true, 0))

            for ((settings, offered, onlineCalls) in cases) {
                online.calls = 0
                val controller = controller(settings)

                controller.recognize()
                advanceUntilIdle()

                assertEquals(offered, controller.state.value.installPrompt != null, "$settings")
                assertEquals(onlineCalls, online.calls, "$settings")
                assertEquals(0, onDevice.calls, "$settings")
                assertNull(controller.state.value.consentPrompt, "$settings")
            }
        }

    @Test
    fun theModelOfTheSettingsReadsTheImage() =
        runTest {
            val big = OnlineModel("big-model", "Big model")
            val twoModels = reader.copy(models = OnlineModels(reader.models.default, listOf(big)))
            // stored model, the model that reads
            val cases = listOf(null to reader.models.default, big.id to big, "gone-model" to reader.models.default)

            for ((stored, expected) in cases) {
                val engines = twoModels.models.all.associateWith { FakeEngine(Outcome.Success(onlineResult)) }
                val provider = OnlineProvider(twoModels) { engines.getValue(it) }
                val controller = controller(chosenAndAgreed.copy(readingModel = stored), provider)

                controller.recognize()
                advanceUntilIdle()

                assertEquals(listOf(expected), engines.filterValues { it.calls > 0 }.keys.toList(), "stored $stored")
            }
        }

    @Test
    fun aReadingModelChosenOnScreenReadsTheNextImageAndIsSaved() =
        runTest {
            val big = OnlineModel("big-model", "Big model")
            val twoModels = reader.copy(models = OnlineModels(reader.models.default, listOf(big)))
            val engines = twoModels.models.all.associateWith { FakeEngine(Outcome.Success(onlineResult)) }
            val controller = controller(chosenAndAgreed, OnlineProvider(twoModels) { engines.getValue(it) })

            controller.chooseReadingModel(big.id)
            controller.recognize()
            advanceUntilIdle()

            assertEquals(listOf(big), engines.filterValues { it.calls > 0 }.keys.toList())
            assertEquals(listOf(chosenAndAgreed.copy(readingModel = big.id)), settingsStore.saves)
        }

    @Test
    fun theFirstReadingAsksAndSendsNothingUntilTheUserAgrees() =
        runTest {
            val controller = controller(chosenOnly)

            controller.recognize()
            advanceUntilIdle()

            val asked = controller.state.value
            assertEquals(reader.id, asked.consentPrompt?.service?.id)
            assertEquals(false, asked.canRecognize)
            assertEquals(Activity.Idle, asked.activity)
            assertEquals(0, online.calls)

            controller.confirmConsent()
            advanceUntilIdle()

            assertNull(controller.state.value.consentPrompt)
            assertEquals(onlineResult, controller.state.value.session.result)
            assertEquals(listOf(chosenAndAgreed), settingsStore.saves)

            controller.back()
            controller.recognize()
            advanceUntilIdle()

            assertNull(controller.state.value.consentPrompt)
            assertEquals(2, online.calls)
            assertEquals(0, onDevice.calls)
        }

    @Test
    fun cancelAndTheBackKeyRefuseSoNothingIsSentAndTheNextReadingAsksAgain() =
        runTest {
            val refusals = listOf<(AppController) -> Unit>({ it.dismissConsent() }, { it.handleBack() })

            for (refuse in refusals) {
                val controller = controller(chosenOnly)
                controller.recognize()
                advanceUntilIdle()
                assertEquals(true, controller.state.value.handlesBack)

                refuse(controller)
                advanceUntilIdle()

                assertNull(controller.state.value.consentPrompt)
                assertEquals(Screen.Home, controller.state.value.screen)

                controller.recognize()
                advanceUntilIdle()

                assertEquals(reader.id, controller.state.value.consentPrompt?.service?.id)
                assertEquals(0, online.calls)
                assertEquals(emptyList(), settingsStore.saves)
            }
        }

    @Test
    fun aFailedOnlineReadingIsReportedWithoutReadingOnTheDevice() =
        runTest {
            online.outcome = Outcome.Failure("The key is not accepted.")
            val controller = controller(chosenAndAgreed)

            controller.recognize()
            advanceUntilIdle()

            assertEquals(Notice("The key is not accepted.", isError = true), controller.state.value.notice)
            assertEquals(0, onDevice.calls)
        }

    @Test
    fun theChoiceOnTheScreenCountsEvenWhenItCannotBeSaved() =
        runTest {
            settingsStore.saveOutcome = Outcome.Failure("disk full")
            val controller = controller(chosenAndAgreed)

            controller.chooseReader(null)
            controller.recognize()
            advanceUntilIdle()

            // Back on the device although the file still names the reader: the image is not sent.
            assertEquals(0, online.calls)
            assertEquals("latin-cjk", controller.state.value.installPrompt?.packs?.singleOrNull()?.id)
        }

    @Test
    fun openingSettingsAndChoosingAReaderShowWhetherAKeyIsStored() =
        runTest {
            // stored key, the settings already name the reader, expected status
            val cases = listOf(null to KeyStatus.Missing, "key-1" to KeyStatus.Stored)

            for ((stored, status) in cases) {
                for (chosenBefore in listOf(true, false)) {
                    keys = InMemoryApiKeyStore().also { store -> stored?.let { store.save(reader.id, it) } }
                    val controller = controller(if (chosenBefore) chosenOnly else Settings())

                    if (chosenBefore) {
                        controller.openSettings()
                    } else {
                        controller.chooseReader(reader.id)
                    }
                    advanceUntilIdle()

                    assertEquals(status, controller.state.value.keys[reader.id], "key $stored, chosen before $chosenBefore")
                }
            }
        }

    @Test
    fun aKeyIsSavedAndRemovedAndNeverReachesTheState() =
        runTest {
            val controller = controller(chosenOnly)
            var cleared = 0

            controller.saveApiKey(reader.id, "secret-key") { cleared++ }
            advanceUntilIdle()

            assertEquals(Outcome.Success("secret-key"), keys.load(reader.id))
            assertEquals(KeyStatus.Stored, controller.state.value.keys[reader.id])
            assertEquals(Notice("API key saved.", isError = false), controller.state.value.notice)
            assertEquals(false, controller.state.value.toString().contains("secret-key"))
            assertEquals(1, cleared)

            controller.removeApiKey(reader.id)
            advanceUntilIdle()

            assertEquals(Outcome.Success(null), keys.load(reader.id))
            assertEquals(KeyStatus.Missing, controller.state.value.keys[reader.id])
        }

    @Test
    fun aBrokenKeyStoreIsShownAndTheTypedKeyIsKept() =
        runTest {
            keys = BrokenKeyStore()
            val controller = controller(chosenOnly)
            var cleared = 0
            controller.openSettings()
            advanceUntilIdle()
            assertEquals(KeyStatus.Unreadable, controller.state.value.keys[reader.id])

            controller.saveApiKey(reader.id, "secret-key") { cleared++ }
            advanceUntilIdle()

            assertEquals(Notice("Cannot save the API key.", isError = true), controller.state.value.notice)
            assertEquals(0, cleared)

            controller.removeApiKey(reader.id)
            advanceUntilIdle()

            assertEquals(Notice("Cannot remove the API key.", isError = true), controller.state.value.notice)
            assertEquals(KeyStatus.Unreadable, controller.state.value.keys[reader.id])
        }

    @Test
    fun thePickersAskForNoDownloadWhenReadingOnline() =
        runTest {
            val cases = listOf(chosenOnly to "Russian", Settings() to "Russian (download needed)")

            for ((settings, label) in cases) {
                val controller = controller(settings)

                assertEquals(label, controller.state.value.labelOf(Language.Russian))
            }
        }
}
