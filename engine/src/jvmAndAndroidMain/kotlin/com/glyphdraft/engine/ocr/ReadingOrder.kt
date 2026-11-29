package com.glyphdraft.engine.ocr

import kotlin.math.min

/** Puts detected boxes in reading order: rows from top to bottom, boxes of a row from left to right. */
object ReadingOrder {
    /**
     * Rows are formed as the boxes would lie on a level page ([PageTilt]): on a slanted photo the end of a long line is
     * as high as the start of a neighbouring one. A box belongs to a row when its centre is within half the thickness of
     * the row's centre (the thinner of the two counts, so a tall box does not swallow its neighbours). Rows are found
     * from the top down, so lines that still drift, as on a curved page, are cut apart as long as the drift within one
     * row stays small.
     */
    fun rows(boxes: List<TextBox>): List<List<TextBox>> = rows(boxes) { it }

    /** The same for [items] that each lie in the box [boxOf] gives. */
    fun <T> rows(items: List<T>, boxOf: (T) -> TextBox): List<List<T>> {
        val tilt = PageTilt.of(items.map(boxOf))
        val placed = items.map { it to tilt.level(boxOf(it)) }.sortedBy { (_, level) -> level.cy }
        val rows = ArrayList<MutableList<Pair<T, TextBox>>>()
        for (next in placed) {
            val row = rows.lastOrNull()
            if (row != null && sameRow(row.map { it.second }, next.second)) {
                row.add(next)
            } else {
                rows.add(mutableListOf(next))
            }
        }

        return rows.map { row -> row.sortedBy { (_, level) -> level.cx }.map { it.first } }
    }

    private fun sameRow(row: List<TextBox>, box: TextBox): Boolean {
        val rowCenter = row.sumOf { it.cy } / row.size
        val rowThickness = row.sumOf { it.thickness } / row.size
        val tolerance = min(rowThickness, box.thickness) / 2
        return box.cy - rowCenter < tolerance
    }
}
