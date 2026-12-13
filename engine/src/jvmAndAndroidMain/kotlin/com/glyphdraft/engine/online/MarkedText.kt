package com.glyphdraft.engine.online

/**
 * A text with a marker `[n]` before every line that is not blank (decision 0045). A model that is asked for a plain
 * translation sometimes returns the source, merges or splits lines, or adds a remark; with the markers each of these
 * shows at once. [translated] checks the answer and puts the lines back into the places of the source lines, blank lines
 * included, so the layout is the text's and not the model's.
 */
internal class MarkedText(text: String) {
    private val lines = text.split("\n")
    private val count = lines.count { it.isNotBlank() }

    /** The text as it is sent: the non-blank lines numbered from 1. */
    val marked: String
        get() {
            var number = 0
            return lines.joinToString("\n") { if (it.isBlank()) "" else "[${++number}] $it" }
        }

    /** The translation that [answer] holds; null when a marker is missing, repeated or out of order, or a line has none. */
    fun translated(answer: String): String? {
        val found = ArrayList<String>()
        for (line in answer.split("\n").map { it.trim() }.filter { it.isNotEmpty() && it !in TAGS }) {
            val marker = MARKER.matchEntire(line) ?: return null
            if (marker.groupValues[1].toIntOrNull() != found.size + 1) {
                return null
            }
            found.add(marker.groupValues[2])
        }
        if (found.size != count) {
            return null
        }

        val translated = found.iterator()
        return lines.joinToString("\n") { if (it.isBlank()) "" else translated.next() }
    }

    private companion object {
        /** The lines a model may echo around its answer. */
        val TAGS = setOf("<text>", "</text>")

        val MARKER = Regex("""\[(\d+)] ?(.*)""")
    }
}
