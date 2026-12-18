package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.TranslationDirection
import com.glyphdraft.core.stub.StubModelCatalog
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

private val written = PageText("I has\na dog.", "I has a dog.")
private val mended = PageText("I have\na dog.", "I have a dog.")

private fun reading(corrected: Outcome<PageText>?) =
    RecognitionResult(written.text, Language.English, detected = true, runningText = written.runningText, corrected = corrected)

private val englishToGerman =
    ModelPack("mt-en-de", "English to German", emptySet(), 1L, TranslationDirection(Language.English, Language.German))

@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerCorrectionTest {
    private val picker = FakePicker()
    private val engine = FakeEngine(Outcome.Success(reading(Outcome.Success(mended))))
    private val translator = FakeTranslator()
    private val saver = FakeSaver()
    private val catalog =
        (StubModelCatalog.defaultPacks() + englishToGerman).let { packs -> StubModelCatalog(packs, packs.map { it.id }.toSet()) }
    private val installer = FakeInstaller { catalog }
    private val settingsStore = FakeSettingsStore()

    private fun TestScope.controllerAfterReading(target: Language? = Language.German): AppController {
        val controller = AppController(this, engine, translator, picker, saver, catalog, installer, settingsStore)
        controller.pickImage()
        advanceUntilIdle()
        controller.selectTarget(target)
        controller.recognize()
        advanceUntilIdle()
        return controller
    }

    private fun TestScope.saved(controller: AppController, translated: Boolean = false): String? {
        controller.saveResult(translated)
        advanceUntilIdle()
        return saver.savedText
    }

    @Test
    fun theSwitchIsHandedToTheEngineAndKept() =
        runTest {
            for (correct in listOf(false, true)) {
                val controller = AppController(this, engine, translator, picker, saver, catalog, installer, settingsStore)
                controller.pickImage()
                advanceUntilIdle()

                controller.setCorrection(correct)
                controller.recognize()
                advanceUntilIdle()

                assertEquals(correct, engine.lastCorrect, "switch $correct")
                assertEquals(correct, settingsStore.saves.last().correctMistakes, "switch $correct")
            }
        }

    @Test
    fun theShownTextIsTranslatedAndSavedAndAChangeOfTextDropsTheTranslation() =
        runTest {
            val controller = controllerAfterReading()

            assertEquals(mended, controller.state.value.session.text?.shown)
            assertEquals(mended.runningText, translator.calls.last().first)
            assertEquals(mended.text, saved(controller))

            // asWritten, the text that is then shown
            for ((asWritten, shown) in listOf(true to written, false to mended)) {
                controller.showAsWritten(asWritten)

                assertEquals(shown, controller.state.value.session.text?.shown, "as written $asWritten")
                assertNull(controller.state.value.session.translation, "as written $asWritten")
                assertEquals(shown.text, saved(controller, translated = true), "as written $asWritten")

                controller.translate()
                advanceUntilIdle()

                assertEquals(shown.runningText, translator.calls.last().first, "as written $asWritten")
                assertEquals("[de] ${shown.runningText}", saved(controller, translated = true), "as written $asWritten")
            }
        }

    @Test
    fun choosingTheShownTextAgainKeepsTheTranslation() =
        runTest {
            val controller = controllerAfterReading()

            controller.showAsWritten(false)

            assertNotNull(controller.state.value.session.translation)
        }

    @Test
    fun withoutACorrectedTextTheTextAsWrittenIsShownTranslatedAndSaved() =
        runTest {
            for (corrected in listOf(null, Outcome.Failure("No corrected text."))) {
                engine.outcome = Outcome.Success(reading(corrected))

                val controller = controllerAfterReading()

                assertNull(controller.state.value.session.text?.corrected, "$corrected")
                assertEquals(written, controller.state.value.session.text?.shown, "$corrected")
                assertEquals(written.runningText, translator.calls.last().first, "$corrected")
                assertEquals(written.text, saved(controller), "$corrected")
            }
        }

    @Test
    fun theTextCannotBeChangedWhileItIsTranslated() =
        runTest {
            translator.gate = CompletableDeferred()
            val controller = controllerAfterReading(target = null)
            controller.selectTarget(Language.German)
            controller.translate()
            runCurrent()

            controller.showAsWritten(true)

            assertEquals(mended, controller.state.value.session.text?.shown)
            translator.gate?.complete(Unit)
            advanceUntilIdle()
            assertEquals("[de] ${mended.runningText}", controller.state.value.session.translation?.text)
        }

    @Test
    fun aNewReadingShowsTheCorrectedTextAgain() =
        runTest {
            val controller = controllerAfterReading()
            controller.showAsWritten(true)

            controller.back()
            controller.recognize()
            advanceUntilIdle()

            assertEquals(mended, controller.state.value.session.text?.shown)
        }
}
