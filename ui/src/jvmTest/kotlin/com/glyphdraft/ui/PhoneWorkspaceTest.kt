package com.glyphdraft.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.phone.NO_IMAGE_HINT
import com.glyphdraft.ui.phone.OPTIONS_FOLDED
import com.glyphdraft.ui.phone.OPTIONS_OPEN
import com.glyphdraft.ui.phone.SETTINGS_LABEL
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.FakeEngine
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.state.WorkTab
import com.glyphdraft.ui.studio.PageLines
import com.glyphdraft.ui.studio.PicksScan
import com.glyphdraft.ui.studio.RECOGNIZE_LABEL
import com.glyphdraft.ui.studio.STAYS_NOTE
import com.glyphdraft.ui.studio.TextPane
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals

/** What stays in view on the small screen of a phone. */
@OptIn(ExperimentalTestApi::class)
class PhoneWorkspaceTest {
    private val catalog = StubModelCatalog()
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            FakeEngine(),
            StubTranslator(latencyMillis = 0),
            PicksScan(),
            FakeSaver(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(),
        )

    private fun ComposeUiTest.topOf(tab: WorkTab): Float = onNodeWithText(tab.name).fetchSemanticsNode().positionInRoot.y

    @Test
    fun uprightAndOnItsSideThePhoneShowsTheTabsTheLanguagesAndTheButtons() {
        for (size in listOf(Size(360f, 640f), Size(780f, 340f))) {
            runSkikoComposeUiTest(size = size) {
                setContent { App(controller, "test") }

                for (tab in WorkTab.entries) {
                    onNodeWithText(tab.name).assertIsDisplayed()
                }
                onNodeWithContentDescription(SETTINGS_LABEL).assertIsDisplayed()
                onNodeWithText(NO_IMAGE_HINT).assertIsDisplayed()
                onNodeWithText(RECOGNIZE_LABEL).assertIsDisplayed()

                onNode(hasStateDescription(OPTIONS_FOLDED)).performClick()
                onNodeWithText(STAYS_NOTE).assertIsDisplayed()
                onNodeWithText(RECOGNIZE_LABEL).assertIsDisplayed()
                onNode(hasStateDescription(OPTIONS_OPEN)).performClick()
                onNodeWithText(STAYS_NOTE).assertDoesNotExist()
            }
        }
    }

    @Test
    fun theTabsStopAtTheTopWhileTheOptionsScrollAway() =
        runSkikoComposeUiTest(size = Size(360f, 640f)) {
            setContent { App(controller, "test") }
            openOptions()
            val before = topOf(WorkTab.Source)

            onNodeWithText(NO_IMAGE_HINT).performTouchInput {
                down(center)
                repeat(20) { moveBy(Offset(0f, -30f)) }
                up()
            }
            waitForIdle()

            onNode(hasStateDescription(OPTIONS_OPEN)).assertExists()
            for (tab in WorkTab.entries) {
                onNodeWithText(tab.name).assertIsDisplayed()
            }
            // The tabs moved up with the options and still take a click.
            assertEquals(true, topOf(WorkTab.Source) < before)
            openTab(WorkTab.Text)
            assertEquals(WorkTab.Text, controller.state.value.tab)
        }

    @Test
    fun unfoldingTheOptionsLeavesTheCursorInTheText() =
        runSkikoComposeUiTest(size = Size(360f, 640f)) {
            setContent { App(controller, "test") }
            openTab(WorkTab.Text)
            onNode(hasSetTextAction()).performTextInput("my words")

            // Not by a click: with a mouse, other than with a finger, that takes the cursor to the language line.
            controller.showOptions(true)
            waitForText(STAYS_NOTE)

            onNode(hasSetTextAction()).assertIsFocused()
        }

    @Test
    fun whileTypingOnlyTheTextShows() =
        runSkikoComposeUiTest(size = Size(360f, 300f)) {
            controller.edits.edit("my words")
            setContent { TextPane(controller.state.value, controller, PageLines(), Modifier, typing = true) }

            onNode(hasText("my words")).assertIsDisplayed()
            onNodeWithText(OWN_TEXT_LINE).assertDoesNotExist()
        }
}
