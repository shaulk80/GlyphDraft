package com.glyphdraft.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.glyphdraft.core.stub.InMemorySettingsStore
import com.glyphdraft.core.stub.StubModelCatalog
import com.glyphdraft.core.stub.StubModelInstaller
import com.glyphdraft.core.stub.StubTranslator
import com.glyphdraft.ui.phone.CHOOSE_IMAGE_LABEL
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.FakeEngine
import com.glyphdraft.ui.state.FakeSaver
import com.glyphdraft.ui.studio.PicksScan
import com.glyphdraft.ui.studio.RECOGNIZE_LABEL
import com.glyphdraft.ui.studio.TwoColours
import com.glyphdraft.ui.studio.scanDescription
import com.glyphdraft.ui.studio.waitForPicture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The chosen image in the Source tab of the phone, where the middle scrolls while the options are unfolded. */
@OptIn(ExperimentalTestApi::class)
class PhonePreviewTest {
    private val catalog = StubModelCatalog()
    private val engine = FakeEngine()
    private val controller =
        AppController(
            CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            engine,
            StubTranslator(latencyMillis = 0),
            PicksScan(),
            FakeSaver(),
            catalog,
            StubModelInstaller(catalog, steps = 2, stepMillis = 0),
            InMemorySettingsStore(),
        )

    private fun ComposeUiTest.picture(): SemanticsNodeInteraction = onNodeWithContentDescription(scanDescription)

    private fun SemanticsNodeInteraction.top(): Float = fetchSemanticsNode().positionInRoot.y

    private fun SemanticsNodeInteraction.dragUp() =
        performTouchInput {
            down(center)
            repeat(5) { moveBy(Offset(0f, -20f)) }
            up()
        }

    @Test
    fun withTheOptionsUnfoldedAFingerScrollsTheScreenUntilThePictureIsZoomed() =
        runSkikoComposeUiTest(size = Size(380f, 640f)) {
            setContent { App(controller, "test", previews = TwoColours()) }
            click(CHOOSE_IMAGE_LABEL)
            waitForPicture()
            openOptions()

            val before = picture().top()
            picture().dragUp()
            waitForIdle()
            val scrolled = picture().top()
            assertTrue(scrolled < before, "$before to $scrolled")

            repeat(5) { onNodeWithContentDescription(ZOOM_IN_LABEL).performScrollTo().performClick() }
            waitForText("305 %")
            val zoomed = picture().top()
            picture().dragUp()
            waitForIdle()
            assertEquals(zoomed, picture().top())
        }

    @Test
    fun theImageIsReadAsItWasTurned() =
        runSkikoComposeUiTest(size = Size(380f, 640f)) {
            setContent { App(controller, "test", previews = TwoColours()) }
            click(CHOOSE_IMAGE_LABEL)
            waitForPicture()
            onNodeWithContentDescription(TURN_ITEM).performClick()
            onNodeWithText(RECOGNIZE_LABEL).performClick()

            waitUntil(timeoutMillis = WAIT_MILLIS) { engine.calls == 1 }
            assertEquals(1, engine.lastImage?.quarterTurns)
        }
}
