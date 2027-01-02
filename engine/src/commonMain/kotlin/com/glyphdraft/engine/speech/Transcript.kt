package com.glyphdraft.engine.speech

import com.glyphdraft.engine.layout.CjkText

/**
 * The texts of the windows put together as one running text: a space between two of them (none between Chinese or
 * Japanese characters), an empty line where a long pause was.
 */
internal class Transcript {
    private val collected = StringBuilder()
    private var paragraphDue = false

    val text: String get() = collected.toString()

    /** Adds the [piece] of one window. A pause before a window that gave no text counts for the next one. */
    fun add(piece: String, afterPause: Boolean) {
        paragraphDue = paragraphDue || afterPause
        if (piece.isEmpty()) {
            return
        }

        collected.append(separatorBefore(piece, paragraphDue))
        collected.append(piece)
        paragraphDue = false
    }

    /** What [text] would be with the [piece] added. */
    fun textWith(piece: String, afterPause: Boolean): String {
        if (piece.isEmpty()) {
            return text
        }

        return text + separatorBefore(piece, paragraphDue || afterPause) + piece
    }

    private fun separatorBefore(piece: String, startsParagraph: Boolean): String {
        if (collected.isEmpty()) {
            return ""
        }

        if (startsParagraph) {
            return "\n\n"
        }

        if (CjkText.isCjk(collected.last()) && CjkText.isCjk(piece.first())) {
            return ""
        }

        return " "
    }
}
