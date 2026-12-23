package com.glyphdraft.ui

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.phone.CHOOSE_AUDIO_LABEL
import com.glyphdraft.ui.phone.CHOOSE_IMAGE_LABEL
import com.glyphdraft.ui.phone.STRIP_FOLDED
import com.glyphdraft.ui.phone.STRIP_OPEN
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.FakeEngine
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.state.SpeechInput
import com.glyphdraft.ui.state.WorkTab
import com.glyphdraft.ui.studio.HearsForever
import com.glyphdraft.ui.studio.PicksScan
import com.glyphdraft.ui.studio.PicksTalk
import com.glyphdraft.ui.studio.TwoColours
import com.glyphdraft.ui.studio.scanDescription
import com.glyphdraft.ui.studio.waitForPicture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test

/** The chosen file above the text of the phone, or beside it on its side. */
@OptIn(ExperimentalTestApi::class)
class PhoneStripTest {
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
            speech = SpeechInput(PicksTalk(), HearsForever()),
        )

    /** A tall phone, a small one, and one on its side. */
    private val sizes = listOf(Size(380f, 800f), Size(360f, 500f), Size(780f, 340f))

    private fun ComposeUiTest.picture() = onNodeWithContentDescription(scanDescription)

    private fun ComposeUiTest.chooseImage() {
        click(CHOOSE_IMAGE_LABEL)
        waitForPicture()
    }

    @Test
    fun thePictureShowsWithTheTextAndFoldsAway() {
        for (size in sizes) {
            controller.showTab(WorkTab.Source)
            controller.showStrip(true)
            runSkikoComposeUiTest(size = size) {
                setContent { App(controller, "test", previews = TwoColours()) }
                chooseImage()
                openTab(WorkTab.Text)

                waitForPicture()
                picture().assertIsDisplayed()
                onNode(hasSetTextAction()).assertIsDisplayed()
                onNode(hasStateDescription(STRIP_OPEN)).performClick()

                picture().assertDoesNotExist()
                onNodeWithText("scan.png").assertIsDisplayed()
                onNode(hasStateDescription(STRIP_FOLDED)).performClick()
                picture().assertIsDisplayed()
            }
        }
    }

    @Test
    fun theAudioPlaysAboveTheText() {
        val player = FakePlayer()
        runSkikoComposeUiTest(size = Size(360f, 500f)) {
            setContent { App(controller, "test", player = player) }
            click(AUDIO_CHOICE)
            click(CHOOSE_AUDIO_LABEL)
            openTab(WorkTab.Text)
            waitForText("2:05")

            onNodeWithContentDescription(PLAY_LABEL).assertIsDisplayed().performClick()
            waitUntil(timeoutMillis = WAIT_MILLIS) { player.state.value.isPlaying }
        }
    }

    @Test
    fun foldingTheStripLeavesTheCursorInTheText() =
        runSkikoComposeUiTest(size = Size(380f, 700f)) {
            setContent { App(controller, "test", previews = TwoColours()) }
            chooseImage()
            openTab(WorkTab.Text)
            onNode(hasSetTextAction()).performTextInput("my words")

            // Not by a click: with a mouse, other than with a finger, that takes the cursor to the fold line.
            controller.showStrip(false)
            waitForIdle()

            onNode(hasSetTextAction()).assertIsFocused()
        }

    @Test
    fun aTextOfAnotherFileHasNoStrip() =
        runSkikoComposeUiTest(size = Size(380f, 700f)) {
            setContent { App(controller, "test", previews = TwoColours(), player = FakePlayer()) }
            chooseImage()
            controller.recognize()
            waitUntil(timeoutMillis = WAIT_MILLIS) { controller.state.value.session.read != null }
            onNode(hasStateDescription(STRIP_OPEN)).assertExists()

            openTab(WorkTab.Source)
            click(AUDIO_CHOICE)
            click(CHOOSE_AUDIO_LABEL)
            openTab(WorkTab.Text)

            onNode(hasStateDescription(STRIP_OPEN)).assertDoesNotExist()
        }
}
