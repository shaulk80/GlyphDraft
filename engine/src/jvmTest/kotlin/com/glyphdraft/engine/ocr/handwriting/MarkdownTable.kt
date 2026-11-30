package com.glyphdraft.engine.ocr.handwriting

import java.util.Locale

/** The pieces of the tables of the handwriting reports. */
internal object MarkdownTable {
    fun row(vararg cells: String): String = cells.joinToString(" | ", prefix = "| ", postfix = " |")

    fun cell(value: Enum<*>): String = value.name.lowercase()

    /** One decimal, with a point as the decimal separator on every machine. */
    fun number(value: Double): String = String.format(Locale.ROOT, "%.1f", value)
}
