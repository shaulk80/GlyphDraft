package com.glyphdraft.engine.layout

import com.glyphdraft.core.PageText
import com.glyphdraft.engine.translation.SentenceSplitter

/**
 * [PageText] of a text whose lines have no places, as an online reader gives it (decision 0024). The lines are kept as
 * they are, with an empty line where the text has one or more. The running text joins the lines that only wrap a
 * paragraph, which is judged from the characters alone and is therefore rougher than [PageLayout].
 */
internal object UnplacedLayout {
    // In characters: a shorter line is taken as complete. Chinese and Japanese lines hold about half as many.
    private const val MIN_WRAPPED_LENGTH = 20
    private const val MIN_WRAPPED_CJK_LENGTH = 12

    /** A line that would reach this share of the longest line with the next word added had no room for it. */
    private const val FULL_SHARE = 0.75

    private const val COMMAS = ",，、"

    fun compose(text: String): PageText {
        val blocks = blocksOf(text)
        val longest = blocks.flatten().maxOfOrNull { it.length } ?: 0

        return PageText(
            text = blocks.joinToString("\n\n") { it.joinToString("\n") },
            runningText = blocks.joinToString("\n\n") { running(it, longest) },
        )
    }

    /** The lines of [text], trimmed and without the blank ones, in the groups that blank lines separate. */
    private fun blocksOf(text: String): List<List<String>> {
        val blocks = ArrayList<List<String>>()
        var block = ArrayList<String>()
        for (line in text.lines().map { it.trim() } + "") {
            if (line.isNotEmpty()) {
                block.add(line)
            } else if (block.isNotEmpty()) {
                blocks.add(block)
                block = ArrayList()
            }
        }

        return blocks
    }

    private fun running(lines: List<String>, longest: Int): String {
        val result = ArrayList<String>()
        val wrapped = ArrayList<String>()
        lines.forEachIndexed { index, line ->
            wrapped.add(line)
            val next = lines.getOrNull(index + 1)
            if (next == null || !wraps(line, next, longest)) {
                result.add(LineJoiner.join(wrapped))
                wrapped.clear()
            }
        }

        return result.joinToString("\n")
    }

    private fun wraps(line: String, next: String, longest: Int): Boolean =
        when {
            LineBreakRules.keepsBreak(line, next) -> false
            SentenceSplitter.isSentenceEnd(line, next) -> false
            next.first().isLowerCase() || line.last() in COMMAS -> true
            else -> hadNoRoomFor(line, next, longest)
        }

    private fun hadNoRoomFor(line: String, next: String, longest: Int): Boolean {
        val minimum = if (CjkText.isCjk(line.first())) MIN_WRAPPED_CJK_LENGTH else MIN_WRAPPED_LENGTH
        if (line.length < minimum) {
            return false
        }

        return line.length + LineBreakRules.charactersNeededFor(next) > FULL_SHARE * longest
    }
}
