package com.glyphdraft.ui.studio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.AUDIO_CHOICE
import com.glyphdraft.ui.FIT_LABEL
import com.glyphdraft.ui.PreviewDecoder
import com.glyphdraft.ui.START_LANGUAGES_TITLE
import com.glyphdraft.ui.TURN_ITEM
import com.glyphdraft.ui.WAIT_MILLIS
import com.glyphdraft.ui.ZOOM_IN_LABEL
import com.glyphdraft.ui.ZOOM_OUT_LABEL
import com.glyphdraft.ui.click
import com.glyphdraft.ui.previewDescription
import com.glyphdraft.ui.waitForText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal val scanDescription = previewDescription(ImageInput("scan.png", ByteArray(0)))

/** A picture twice as wide as high: red on the left, blue on the right. */
internal class TwoColours : PreviewDecoder {
    var calls = 0

    override suspend fun decode(image: ImageInput): Outcome<ImageBitmap> {
        calls++
        val bitmap = ImageBitmap(400, 200)
        val canvas = Canvas(bitmap)
        canvas.drawRect(0f, 0f, 200f, 200f, Paint().apply { color = Color.Red })
        canvas.drawRect(200f, 0f, 400f, 200f, Paint().apply { color = Color.Blue })
        return Outcome.Success(bitmap)
    }
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.waitForPicture() {
    waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasContentDescription(scanDescription)).fetchSemanticsNodes().isNotEmpty() }
}

/** The picture in the source pane: its zoom, its place and its turn, by every way there is to change them. */
@OptIn(ExperimentalTestApi::class)
internal class ImagePreviewTest : StudioTest() {
    private val previews = TwoColours()

    private fun ComposeUiTest.openPicture() {
        showStudio(previews = previews)
        click(OPEN_IMAGE_LABEL)
        waitForPicture()
    }

    private fun ComposeUiTest.picture() = onNodeWithContentDescription(scanDescription)

    /** The colour at this part of the width and of the height of the pane. */
    private fun ComposeUiTest.colourAt(x: Float, y: Float): Color {
        val pixels = picture().captureToImage().toPixelMap()
        return pixels[(pixels.width * x).toInt(), (pixels.height * y).toInt()]
    }

    @Test
    fun thePictureShowsAndEveryTurnMovesItClockwise() =
        runComposeUiTest {
            openPicture()
            onNodeWithText("scan.png (3 bytes)").assertExists()
            // Left and right of the middle, then above and below it.
            assertEquals(Color.Red to Color.Blue, colourAt(0.4f, 0.5f) to colourAt(0.6f, 0.5f))

            val turned = listOf(Color.Red to Color.Blue, Color.Blue to Color.Red)
            onNodeWithContentDescription(TURN_ITEM).performClick()
            assertEquals(turned[0], colourAt(0.5f, 0.4f) to colourAt(0.5f, 0.6f))
            menu("Action", TURN_ITEM)
            assertEquals(turned[1], colourAt(0.4f, 0.5f) to colourAt(0.6f, 0.5f))
            onNodeWithContentDescription(TURN_ITEM).performClick()
            assertEquals(turned[1], colourAt(0.5f, 0.4f) to colourAt(0.5f, 0.6f))
            assertEquals(1, previews.calls)
        }

    @Test
    fun theButtonsTheMenuAndTheKeysZoom() =
        runComposeUiTest {
            openPicture()
            onNodeWithContentDescription(ZOOM_IN_LABEL).performClick()
            waitForText("125 %")
            menu("Action", ZOOM_IN_LABEL)
            waitForText("156 %")
            pressWithCtrl(Key.Minus)
            waitForText("125 %")
            pressWithCtrl(Key.Equals, shift = true)
            waitForText("156 %")
            for ((key, zoom) in listOf(Key.Equals to 195, Key.NumPadAdd to 244, Key.NumPadSubtract to 195, Key.NumPad0 to 100)) {
                pressWithCtrl(key)
                waitForText("$zoom %")
            }

            onNodeWithContentDescription(ZOOM_OUT_LABEL).performClick()
            waitForText("80 %")
            onNodeWithContentDescription(FIT_LABEL).performClick()
            waitForText("100 %")
            // A turned picture shows whole again.
            pressWithCtrl(Key.Equals)
            onNodeWithContentDescription(TURN_ITEM).performClick()
            waitForText("100 %")
        }

    @Test
    fun theWheelZoomsAtTheMouseAndTheMouseDragsThePicture() =
        runComposeUiTest {
            openPicture()
            // At the middle of the red half, which comes to fill the pane.
            repeat(6) {
                picture().performMouseInput {
                    moveTo(Offset(width * 0.3f, height * 0.5f))
                    scroll(-1f)
                }
            }
            waitForText("381 %")
            assertEquals(Color.Red to Color.Red, colourAt(0.1f, 0.5f) to colourAt(0.6f, 0.5f))

            picture().performMouseInput {
                moveTo(Offset(width * 0.9f, height * 0.5f))
                press()
                moveBy(Offset(-width * 0.4f, 0f))
                moveBy(Offset(-width * 0.4f, 0f))
                release()
            }
            waitForIdle()
            assertEquals(Color.Blue, colourAt(0.6f, 0.5f))
            onNodeWithText("381 %").assertExists()

            picture().performMouseInput { scroll(1f) }
            waitForText("305 %")
        }

    /** With Ctrl the wheel is a gesture of the system's own size, which must not come on top of the step of the wheel. */
    @Test
    fun theWheelWithCtrlZoomsOnce() =
        runComposeUiTest {
            openPicture()
            picture().performMouseInput { moveTo(center) }
            holdingCtrl { picture().performMouseInput { scroll(-1f) } }
            val zoom = (100..200).single { onAllNodes(hasText("$it %")).fetchSemanticsNodes().isNotEmpty() }
            assertTrue(zoom in 120..130, "$zoom %")
        }

    @Test
    fun twoFingersZoom() =
        runComposeUiTest {
            openPicture()
            picture().performTouchInput {
                pinch(center - Offset(20f, 0f), center - Offset(80f, 0f), center + Offset(20f, 0f), center + Offset(80f, 0f))
            }
            waitForIdle()
            onNodeWithText("100 %").assertDoesNotExist()
            assertNotEquals(Color.Red, colourAt(0.6f, 0.5f))
        }

    @Test
    fun aVisitToSettingsAndToAudioKeepsThePictureAndItsZoom() =
        runComposeUiTest {
            openPicture()
            pressWithCtrl(Key.Equals)
            pressWithCtrl(Key.Comma)
            waitForText(START_LANGUAGES_TITLE)
            // In Settings the keys of the picture do nothing.
            pressWithCtrl(Key.Equals)
            press(Key.Escape)
            waitForText("125 %")

            click(AUDIO_CHOICE)
            onNodeWithContentDescription(ZOOM_IN_LABEL).assertDoesNotExist()
            pressWithCtrl(Key.Equals)
            click("Image")
            waitForText("125 %")
            assertEquals(1, previews.calls)
        }

    @Test
    fun aFileThatIsNoImageSaysSoInItsPlace() =
        runComposeUiTest {
            showStudio(previews = { Outcome.Failure("The file is not an image.") })
            click(OPEN_IMAGE_LABEL)
            waitForText("The file is not an image.")

            onNodeWithText("scan.png (3 bytes)").assertExists()
            onNodeWithContentDescription(ZOOM_IN_LABEL).assertIsNotEnabled()
            onNodeWithContentDescription(TURN_ITEM).assertIsEnabled()
        }
}
