package com.glyphdraft.engine.ocr

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class MarkRoomTest {
    private fun startOf(box: TextBox): Pair<Double, Double> =
        (box.cx - cos(box.angle) * box.length / 2) to (box.cy - sin(box.angle) * box.length / 2)

    @Test
    fun theAreaBeginsEarlierThanTheBoxAndEndsWhereItEnds() {
        for (angle in listOf(0.0, 0.1, -0.2)) {
            val box = TextBox(cx = 500.0, cy = 300.0, length = 400.0, thickness = 30.0, angle = angle)

            val area = MarkRoom.readingArea(box, before = null)

            assertEquals(436.0, area.length, 1e-9, "angle $angle")
            val (boxX, boxY) = startOf(box)
            val (areaX, areaY) = startOf(area)
            assertEquals(36.0, kotlin.math.hypot(boxX - areaX, boxY - areaY), 1e-9, "angle $angle")
            val boxEnd = box.cx + cos(angle) * box.length / 2
            assertEquals(boxEnd, area.cx + cos(angle) * area.length / 2, 1e-9, "angle $angle")
            assertEquals(box.thickness, area.thickness)
        }
    }

    @Test
    fun theRoomNeverReachesIntoTheBoxBefore() {
        val before = TextBox(cx = 100.0, cy = 300.0, length = 160.0, thickness = 30.0, angle = 0.0)
        // (gap, room): the box starts at 480 - 200; the box before ends at 180.
        val cases = listOf(100.0 to 36.0, 20.0 to 10.0, 0.0 to 0.0, -15.0 to 0.0)
        for ((gap, room) in cases) {
            val box = TextBox(cx = 180.0 + gap + 150.0, cy = 300.0, length = 300.0, thickness = 30.0, angle = 0.0)

            val area = MarkRoom.readingArea(box, before)

            assertEquals(300.0 + room, area.length, 1e-9, "gap $gap")
            if (room == 0.0) {
                assertSame(box, area, "gap $gap")
            }
        }
    }

    @Test
    fun theWiderReadingIsTakenOnlyWhenItAddsOneListMark() {
        val cases =
            listOf(
                Triple("a watering can", "- a watering can", "- a watering can"),
                Triple("a watering can", "—a watering can", "— a watering can"),
                Triple("a watering can", "• a watering can", "• a watering can"),
                // Not a mark, more than one character, a changed text, nothing added: the plain reading stays.
                Triple("a watering can", "ce a watering can", "a watering can"),
                Triple("a watering can", ". a watering can", "a watering can"),
                Triple("a watering can", "- a watering cap", "a watering can"),
                Triple("a watering can", "a watering can", "a watering can"),
            )

        for ((plain, wider, expected) in cases) {
            assertEquals(expected, MarkRoom.withMark(plain, wider), "'$plain' + '$wider'")
        }
    }

    @Test
    fun inkInTheRoomInFrontIsToldFromAnEmptyOne() {
        fun area(ink: Boolean): PixelImage {
            val pixels = IntArray(100 * 20) { PixelImage.WHITE }
            if (ink) {
                // A dash: 12 by 3 pixels at the start of the area, before the 30 pixels of room are over.
                for (y in 9..11) {
                    for (x in 8..19) {
                        pixels[y * 100 + x] = 0x000000
                    }
                }
            }

            return PixelImage(100, 20, pixels)
        }

        assertEquals(true, MarkRoom.hasInkInFront(area(ink = true), room = 30))
        assertEquals(false, MarkRoom.hasInkInFront(area(ink = false), room = 30))
        // The ink of the line itself, past the room, does not count.
        assertEquals(false, MarkRoom.hasInkInFront(area(ink = true), room = 5))
    }
}
