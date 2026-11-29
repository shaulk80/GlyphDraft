package com.glyphdraft.engine.ocr

import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals

class ReadingOrderTest {
    private fun box(cx: Double, cy: Double, thickness: Double = 20.0) = TextBox(cx, cy, 100.0, thickness, 0.0)

    @Test
    fun rowsRunTopToBottomAndLeftToRight() {
        val a = box(50.0, 20.0)
        val b = box(250.0, 24.0)
        val c = box(100.0, 60.0)
        val d = box(300.0, 100.0)

        val rows = ReadingOrder.rows(listOf(d, b, c, a))

        assertEquals(listOf(listOf(a, b), listOf(c), listOf(d)), rows)
    }

    @Test
    fun aBoxJoinsARowOnlyWithinHalfTheThinnerThickness() {
        val thick = box(50.0, 20.0, thickness = 40.0)
        val thinNear = box(250.0, 22.0, thickness = 6.0)
        val thinFar = box(450.0, 28.0, thickness = 6.0)

        val rows = ReadingOrder.rows(listOf(thick, thinNear, thinFar))

        assertEquals(listOf(listOf(thick, thinNear), listOf(thinFar)), rows)
    }

    /** On a slanted page the end of a long line is as high on the photo as the start of a neighbouring line (#63). */
    @Test
    fun theLinesOfASlantedPageStayWhole() {
        for (degrees in listOf(-15.0, -8.0, 5.0, 15.0)) {
            val radians = Math.toRadians(degrees)

            // A box [along] and [down] the level page, turned with it.
            fun slanted(along: Double, down: Double): TextBox =
                TextBox(
                    cx = along * cos(radians) - down * sin(radians),
                    cy = along * sin(radians) + down * cos(radians),
                    length = 300.0,
                    thickness = 20.0,
                    angle = radians,
                )

            val lines = listOf(100.0, 140.0, 180.0).map { down -> listOf(slanted(200.0, down), slanted(560.0, down)) }

            val rows = ReadingOrder.rows(lines.flatten().reversed())

            assertEquals(lines, rows, "$degrees degrees")
        }
    }

    @Test
    fun noBoxesNoRows() {
        assertEquals(emptyList(), ReadingOrder.rows(emptyList()))
    }
}
