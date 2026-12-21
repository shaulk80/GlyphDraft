package com.glyphdraft.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals

class ImagePlacementTest {
    /** The page fits by its width: 400 of 800 pixels, 200 high in a pane of 320. */
    private val frame = ImageFrame(pane = Size(420f, 320f), page = Size(800f, 400f), margin = 10f)

    @Test
    fun thePageFitsWithItsMarginByTheSideThatIsShort() {
        val cases =
            listOf(
                frame to 0.5f,
                frame.copy(page = Size(400f, 800f)) to 0.375f,
                frame.copy(page = Size(40f, 20f)) to 10f,
                frame.copy(page = Size.Zero) to 0f,
                frame.copy(pane = Size.Zero) to 0f,
                frame.copy(pane = Size(15f, 15f)) to 0f,
            )

        for ((case, expected) in cases) {
            assertEquals(expected, case.fit, "$case")
        }
    }

    @Test
    fun theZoomStaysBetweenItsLimits() {
        val cases = listOf(1f to 1f, 1.25f to 1.25f, 100f to LARGEST_ZOOM, 0.01f to LEAST_ZOOM)

        for ((factor, expected) in cases) {
            assertEquals(expected, ImagePlacement().zoomedBy(factor, Offset.Zero, frame).zoom, "$factor")
        }
    }

    @Test
    fun thePointUnderTheMouseStaysWhereItIs() {
        val mouse = Offset(100f, 40f)

        val closer = ImagePlacement().zoomedBy(4f, mouse, frame)

        // The point lay 100 right of and 40 below the middle of the page; 4 times as far now.
        assertEquals(mouse, closer.offset + mouse * 4f)
    }

    @Test
    fun thePageCannotBeLostOutsideThePane() {
        val far = Offset(5000f, -5000f)
        val cases =
            listOf(
                // Whole: nothing to move.
                ImagePlacement() to Offset.Zero,
                // 800 by 400 with a margin of 10 on each side, in 420 by 320.
                ImagePlacement(zoom = 2f) to Offset(200f, -50f),
                // Wider than the pane only.
                ImagePlacement(zoom = 1.25f) to Offset(50f, 0f),
                ImagePlacement(zoom = 0.5f) to Offset.Zero,
            )

        for ((placement, expected) in cases) {
            val offset = placement.movedBy(far, frame).offset

            assertEquals(expected.x, offset.x, "$placement")
            assertEquals(expected.y, offset.y, absoluteTolerance = 0f, "$placement")
        }
    }

    @Test
    fun aPaneThatLeavesNoRoomPullsThePageBackToTheMiddle() {
        val atTheEdge = ImagePlacement(zoom = 2f).movedBy(Offset(5000f, 0f), frame)

        // Now the page fits by its height, so twice that is no wider than the pane.
        val lower = atTheEdge.within(frame.copy(pane = Size(420f, 120f)))

        assertEquals(200f, atTheEdge.offset.x)
        assertEquals(0f, lower.offset.x)
    }
}
