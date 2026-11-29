package com.glyphdraft.core

/**
 * The text of a page twice, both with an empty line where the page has a gap between blocks: [text] line for line as on
 * the page, [runningText] with the lines that the page wrapped joined.
 */
data class PageText(val text: String, val runningText: String)
