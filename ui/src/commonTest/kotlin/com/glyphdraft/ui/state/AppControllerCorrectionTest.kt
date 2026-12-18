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
        if (target == null) controller.recognize() else controller.recognizeAndTranslate()
        advanceUntilIdle()
        return controller
    }

    private fun TestScope.saved(save: () -> Unit): String? {
        save()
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
    fun theShownTextIsTranslatedAndSavedAndAChangeOfTextOutdatesTheTranslation() =
        runTest {
            val controller = controllerAfterReading()

            assertEquals(mended, controller.state.value.session.read?.shown)
            assertEquals(mended.runningText, translator.calls.last().first)
            assertEquals(mended.runningText, saved(controller::saveText))

            // asWritten, the text that is then shown
            for ((asWritten, shown) in listOf(true to written, false to mended)) {
                controller.showAsWritten(asWritten)

                assertEquals(shown, controller.state.value.session.read?.shown, "as written $asWritten")
                assertEquals(true, controller.state.value.session.isOutdated, "as written $asWritten")
                assertEquals(shown.runningText, saved(controller::saveText), "as written $asWritten")

                controller.translate()
                advanceUntilIdle()

                assertEquals(shown.runningText, translator.calls.last().first, "as written $asWritten")
                assertEquals("[de] ${shown.runningText}", saved(controller::saveTranslation), "as written $asWritten")
                assertEquals(false, controller.state.value.session.isOutdated, "as written $asWritten")
            }
        }

    @Test
    fun choosingTheShownTextAgainKeepsTheTranslation() =
        runTest {
            val controller = controllerAfterReading()

            controller.showAsWritten(false)

            assertNotNull(controller.state.value.session.translation)
            assertEquals(false, controller.state.value.session.isOutdated)
        }

    @Test
    fun withoutACorrectedTextTheTextAsWrittenIsShownTranslatedAndSaved() =
        runTest {
            for (corrected in listOf(null, Outcome.Failure("No corrected text."))) {
                engine.outcome = Outcome.Success(reading(corrected))

                val controller = controllerAfterReading()

                assertNull(controller.state.value.session.read?.corrected, "$corrected")
                assertEquals(written, controller.state.value.session.read?.shown, "$corrected")
                assertEquals(written.runningText, translator.calls.last().first, "$corrected")
                assertEquals(written.runningText, saved(controller::saveText), "$corrected")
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

            assertEquals(mended, controller.state.value.session.read?.shown)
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

            assertEquals(mended, controller.state.value.session.read?.shown)
        }
}
