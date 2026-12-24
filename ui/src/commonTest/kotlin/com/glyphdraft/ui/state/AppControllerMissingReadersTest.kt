package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.PackName
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The hint of a doubted auto-detect reading offers the reading packs that are missing (#51). */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerMissingReadersTest {
    private val doubted = RecognitionResult(", . 4", Language.English, detected = true, lowQuality = true)
    private val engine = FakeEngine(Outcome.Success(doubted))
    private val installer = FakeInstaller { catalog }
    private val catalog = StubModelCatalog(installed = setOf("latin-cjk"))

    private fun TestScope.readImage(language: Language? = null): AppController {
        val controller = AppController(this, engine, FakeTranslator(), FakePicker(), FakeSaver(), catalog, installer, FakeSettingsStore())
        controller.pickImage()
        advanceUntilIdle()
        controller.selectLanguage(language)
        controller.recognize()
        advanceUntilIdle()
        return controller
    }

    @Test
    fun theMissingReadingPacksAreOfferedAndTheImageIsReadAgainOnceTheyAreInstalled() =
        runTest {
            val controller = readImage()
            assertTrue(controller.state.value.canInstallMissingReaders)

            controller.installMissingReaders()

            val prompt = assertNotNull(controller.state.value.installPrompt)
            assertEquals(listOf("eslav", "hebrew"), prompt.packs.map { it.id })
            assertEquals(AfterInstall.Recognize, prompt.then)

            engine.outcome = Outcome.Success(RecognitionResult("Привет", Language.Russian, detected = true))
            controller.confirmInstall()
            advanceUntilIdle()

            assertEquals(listOf("eslav", "hebrew"), installer.installed)
            assertEquals(Language.Russian, controller.state.value.session.result?.language)
            assertEquals(2, engine.calls)
            assertFalse(controller.state.value.canInstallMissingReaders)
        }

    @Test
    fun aSpeechPackIsNeitherAReaderNorAMissingOne() =
        runTest {
            val speech = ModelPack("speech", PackName.SmallerSpeech, Language.Supported.toSet(), 1L, kind = PackKind.Speech)
            val reading = StubModelCatalog.defaultPacks()
            val cases =
                listOf(
                    // With the speech model installed and no reading model, reading still needs a download.
                    Triple(setOf("speech"), Language.English, listOf("latin-cjk")),
                    Triple(setOf("speech"), null, listOf("latin-cjk")),
                    Triple(setOf("latin-cjk"), Language.Russian, listOf("eslav")),
                )

            for ((installed, language, offered) in cases) {
                // Listed first, so that "the first pack" would find it.
                val withSpeech = StubModelCatalog(listOf(speech) + reading, installed)
                val controller = AppController(this, engine, FakeTranslator(), FakePicker(), FakeSaver(), withSpeech, FakeInstaller { withSpeech }, FakeSettingsStore())
                controller.pickImage()
                advanceUntilIdle()
                controller.selectLanguage(language)

                controller.recognize()

                val state = controller.state.value
                val case = "installed $installed, language $language"
                assertEquals(offered, state.installPrompt?.packs?.map { it.id }, case)
                assertTrue(speech !in state.missingReadingPacks, case)
                assertEquals(Language.Supported.toSet(), state.languages.toSet(), case)
                assertTrue(state.needsDownload(Language.Russian), case)
            }
        }

    @Test
    fun nothingIsOfferedWhereTheLanguageWasChosenTheReadingIsGoodOrNoPackIsMissing() =
        runTest {
            val cases =
                listOf(
                    "a language was chosen" to Triple(Language.English, doubted, setOf("latin-cjk")),
                    "the reading is good" to Triple(null, doubted.copy(lowQuality = false), setOf("latin-cjk")),
                    "every pack is installed" to Triple(null, doubted, setOf("latin-cjk", "eslav", "hebrew")),
                )

            for ((name, case) in cases) {
                val (language, result, installed) = case
                engine.outcome = Outcome.Success(result)
                val reading = StubModelCatalog(installed = installed)
                val controller = AppController(this, engine, FakeTranslator(), FakePicker(), FakeSaver(), reading, FakeInstaller { reading }, FakeSettingsStore())
                controller.pickImage()
                advanceUntilIdle()
                controller.selectLanguage(language)
                controller.recognize()
                advanceUntilIdle()

                assertFalse(controller.state.value.canInstallMissingReaders, name)
                controller.installMissingReaders()
                assertNull(controller.state.value.installPrompt, name)
            }
        }
}
