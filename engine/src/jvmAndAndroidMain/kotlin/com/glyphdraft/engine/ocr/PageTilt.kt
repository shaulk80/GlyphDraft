package com.glyphdraft.engine.ocr

import com.glyphdraft.engine.layout.PlacedLine
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The tilt of a page, taken out of the places of its boxes so that their rows, edges and distances compare: on a photo
 * turned by a few degrees the far end of a line sits a whole line lower than its beginning.
 */
internal class PageTilt(private val radians: Double) {
    /** [box] where it would lie on a level page: its centre and its angle turned back by the tilt. */
    fun level(box: TextBox): TextBox =
        box.copy(
            cx = box.cx * cos(radians) + box.cy * sin(radians),
            cy = -box.cx * sin(radians) + box.cy * cos(radians),
            angle = box.angle - radians,
        )

    /** [row] (boxes of one line from left to right, and their [text]) as it would lie on a level page. */
    fun place(row: List<TextBox>, text: String): PlacedLine {
        val level = row.map(::level)
        return PlacedLine(
            text = text,
            start = level.minOf { it.cx - it.length / 2 },
            end = level.maxOf { it.cx + it.length / 2 },
            center = level.map { it.cy }.average(),
            height = level.map { it.thickness }.average(),
        )
    }

    companion object {
        /** Boxes shorter than this many times their thickness do not tell a direction. */
        private const val MIN_ELONGATION = 3.0

        /** The median angle of the long, roughly horizontal boxes; level when there is none. */
        fun of(boxes: List<TextBox>): PageTilt {
            val angles =
                boxes
                    .filter { it.length >= MIN_ELONGATION * it.thickness && abs(it.angle) < PI / 4 }
                    .map { it.angle }
                    .sorted()

            return PageTilt(angles.getOrElse(angles.size / 2) { 0.0 })
        }
    }
}
