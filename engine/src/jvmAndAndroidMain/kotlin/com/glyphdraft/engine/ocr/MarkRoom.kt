package com.glyphdraft.engine.ocr

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The detector sometimes starts the box of a line past a small mark in front of it, such as the dash of a list item
 * (#54: with some fonts the box begins 15 px right of the dash, and the recognizer never sees it). So when there is ink
 * in the room before a box, the line is read a second time from an area that begins a little earlier, and that reading
 * is taken only if it adds a list mark and nothing else. A wider area for every line was tried first and made the
 * reading of handwriting worse (more stray characters at the start). The box itself, which the layout of the page uses,
 * stays as the detector found it. The room never reaches into the box of the line before in the same row.
 */
internal object MarkRoom {
    /** In line thicknesses: a dash and the space behind it take about this much in the fonts that were measured. */
    private const val ROOM = 1.2

    private const val MARKS = "-–—•·*●▪‣"
    private const val INK_CONTRAST = 40
    private const val INK_SHARE = 0.004
    private const val RED = 299
    private const val GREEN = 587
    private const val BLUE = 114
    private const val PERMILLE = 1000

    /** The part of the page to read for [box]; [before] is the box left of it in the same row, if any. */
    fun readingArea(box: TextBox, before: TextBox?): TextBox {
        val room = roomFor(box, before)
        if (room <= 0.0) {
            return box
        }

        // Moving the centre back by half of the room makes the box longer at its beginning only.
        return box.copy(cx = box.cx - cos(box.angle) * room / 2, cy = box.cy - sin(box.angle) * room / 2, length = box.length + room)
    }

    /** Whether the first [room] columns of the upright [area] hold ink: pixels clearly darker than the strip's own background. */
    fun hasInkInFront(area: PixelImage, room: Int): Boolean {
        val columns = min(room, area.width)
        if (columns <= 0) {
            return false
        }

        val brightness = IntArray(columns * area.height)
        var count = 0
        for (y in 0 until area.height) {
            for (x in 0 until columns) {
                val index = y * area.width + x
                brightness[count++] = (area.red(index) * RED + area.green(index) * GREEN + area.blue(index) * BLUE) / PERMILLE
            }
        }

        val background = brightness.sorted()[brightness.size / 2]
        val dark = brightness.count { it < background - INK_CONTRAST }
        return dark >= INK_SHARE * brightness.size
    }

    /**
     * The text of the wider reading when it is the text of the [plain] one with a list mark in front, else [plain]. Spaces
     * are not compared: a wider crop can change them.
     */
    fun withMark(plain: String, wider: String): String {
        val kept = plain.filterNot { it.isWhitespace() }
        val all = wider.filterNot { it.isWhitespace() }
        if (kept.isEmpty() || !all.endsWith(kept)) {
            return plain
        }

        val front = all.dropLast(kept.length)
        if (front.length != 1 || front[0] !in MARKS) {
            return plain
        }

        return "${front[0]} ${plain.trim()}"
    }

    private fun roomFor(box: TextBox, before: TextBox?): Double {
        val wanted = ROOM * box.thickness
        if (before == null) {
            return wanted
        }

        val along = (box.cx - before.cx) * cos(box.angle) + (box.cy - before.cy) * sin(box.angle)
        val gap = along - (box.length + before.length) / 2
        return min(wanted, max(0.0, gap) / 2)
    }
}
