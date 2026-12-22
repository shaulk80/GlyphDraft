package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The tabs of a phone and its options: what opens and folds them. */
@OptIn(ExperimentalCoroutinesApi::class)
class AppControllerWorkspaceTest {
    private val engine = FakeEngine()
    private val translator = FakeTranslator()
    private val englishToGerman =
        ModelPack("mt-en-de", "English to German", emptySet(), 1, TranslationDirection(Language.English, Language.German))
    private val catalog = StubModelCatalog(StubModelCatalog.defaultPacks() + englishToGerman)

    private fun TestScope.controllerWithImage(): AppController {
        val controller = AppController(this, engine, translator, FakePicker(), FakeSaver(), catalog, FakeInstaller { catalog }, FakeSettingsStore())
        controller.pickImage()
        advanceUntilIdle()
        controller.selectTarget(Language.German)
        return controller
    }

    @Test
    fun aStepOpensTheTabThatItFillsAndFoldsTheOptions() =
        runTest {
            engine.gate = CompletableDeferred()
            translator.gate = CompletableDeferred()
            val controller = controllerWithImage()
            controller.showOptions(true)

            controller.recognizeAndTranslate()
            runCurrent()
            assertEquals(WorkTab.Text, controller.state.value.tab)
            assertFalse(controller.state.value.optionsOpen)

            // The user may look at another tab meanwhile; the next step shows itself.
            controller.showTab(WorkTab.Source)
            engine.gate?.complete(Unit)
            runCurrent()
            assertEquals(Activity.Translating, controller.state.value.activity)
            assertEquals(WorkTab.Translation, controller.state.value.tab)

            translator.gate?.complete(Unit)
            advanceUntilIdle()
            assertEquals(WorkTab.Translation, controller.state.value.tab)
        }

    @Test
    fun aQuestionBeforeAStepLeavesTheTabAndTheOptionsAlone() =
        runTest {
            val controller = controllerWithImage()
            controller.edits.edit("my words")
            controller.showOptions(true)

            controller.recognize()
            advanceUntilIdle()

            assertTrue(controller.state.value.asking)
            assertEquals(WorkTab.Source, controller.state.value.tab)
            assertTrue(controller.state.value.optionsOpen)
        }

    @Test
    fun backFoldsTheOptionsThenGoesToTheSourceThenLeavesTheApp() =
        runTest {
            val controller = controllerWithImage()
            controller.showTab(WorkTab.Translation)
            controller.showOptions(true)

            controller.handleBack()
            assertFalse(controller.state.value.optionsOpen)
            assertEquals(WorkTab.Translation, controller.state.value.tab)

            controller.handleBack()
            assertEquals(WorkTab.Source, controller.state.value.tab)
            assertFalse(controller.state.value.handlesBack)
        }

    @Test
    fun settingsLeadBackToTheTabTheyWereOpenedFrom() =
        runTest {
            val controller = controllerWithImage()
            controller.showTab(WorkTab.Text)

            controller.openSettings()
            controller.handleBack()

            assertEquals(Screen.Home, controller.state.value.screen)
            assertEquals(WorkTab.Text, controller.state.value.tab)
        }
}
