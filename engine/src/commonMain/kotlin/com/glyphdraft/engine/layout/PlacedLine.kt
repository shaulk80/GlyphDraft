package com.glyphdraft.engine.layout

/**
 * One line of text and where it is on a level page, measured in the direction of the writing: [start] and [end] along
 * the line (for Hebrew, which runs to the left, the mirrored edges), [center] down the page and the [height] of the line.
 * [text] is trimmed and not blank.
 */
data class PlacedLine(
    val text: String,
    val start: Double,
    val end: Double,
    val center: Double,
    val height: Double,
)
