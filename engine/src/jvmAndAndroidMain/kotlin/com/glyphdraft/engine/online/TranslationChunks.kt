package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.engine.translation.SentenceLimiter
import com.glyphdraft.engine.translation.SentenceSplitter
import com.glyphdraft.engine.translation.sentenceSeparator

/** The text of one request. [endsInsideLine] when the next part goes on in the same line. */
internal data class TranslationChunk(
    val text: String,
    val endsInsideLine: Boolean = false,
)

/**
 * Cuts a long text into the parts that are sent one by one (decision 0045). The cut is for progress and for a retry that
 * costs a part and not the text; quality does not need it. A cut falls on a blank line, so a paragraph is not split.
 * The one exception is a line that is too long for one request by itself, as the text of long speech without a long pause
 * is (decision 0051): it is cut at sentence ends. [join] puts the translated parts together as the text was.
 */
internal object TranslationChunks {
    /** In characters: about 1,500 words of Latin text, and under 4,500 tokens of answer in any language of the spike. */
    const val MAX_CHARACTERS = 9_000

    fun split(text: String, from: Language): List<TranslationChunk> = groupsOfParagraphs(text).flatMap { cutLongLine(it, from) }

    /** The [translated] texts of [chunks], in their order, as one text in the language [to]. */
    fun join(chunks: List<TranslationChunk>, translated: List<String>, to: Language): String =
        buildString {
            for ((index, part) in translated.withIndex()) {
                append(part)
                if (index < translated.lastIndex) {
                    append(if (chunks[index].endsInsideLine) to.sentenceSeparator else "\n")
                }
            }
        }

    private fun groupsOfParagraphs(text: String): List<String> {
        val chunks = ArrayList<String>()
        var chunk = ArrayList<String>()
        var size = 0
        for (paragraph in paragraphsOf(text.lines())) {
            val length = paragraph.sumOf { it.length + 1 }
            if (chunk.isNotEmpty() && size + length > MAX_CHARACTERS) {
                chunks.add(chunk.joinToString("\n"))
                chunk = ArrayList()
                size = 0
            }
            chunk.addAll(paragraph)
            size += length
        }
        if (chunk.isNotEmpty()) {
            chunks.add(chunk.joinToString("\n"))
        }

        return chunks
    }

    /** [chunk] as it is, unless it is a single line (with the blank lines after it) that one request cannot take. */
    private fun cutLongLine(chunk: String, from: Language): List<TranslationChunk> {
        val line = chunk.trimEnd('\n')
        if (line.length <= MAX_CHARACTERS || '\n' in line) {
            return listOf(TranslationChunk(chunk))
        }

        val pieces = piecesOf(line, from.sentenceSeparator)
        val cut = pieces.dropLast(1).map { TranslationChunk(it, endsInsideLine = true) }
        return cut + TranslationChunk(pieces.last() + chunk.removePrefix(line))
    }

    /** Whole sentences of [line] put together while they fit; a sentence that is too long is cut as for the device. */
    private fun piecesOf(line: String, separator: String): List<String> {
        val limiter = SentenceLimiter(MAX_CHARACTERS)
        val pieces = ArrayList<String>()
        val piece = StringBuilder()
        for (sentence in SentenceSplitter.split(line).flatMap(limiter::limit)) {
            if (piece.isNotEmpty() && piece.length + separator.length + sentence.length > MAX_CHARACTERS) {
                pieces.add(piece.toString())
                piece.clear()
            }
            if (piece.isNotEmpty()) {
                piece.append(separator)
            }
            piece.append(sentence)
        }
        pieces.add(piece.toString())

        return pieces
    }

    /** The lines in groups that each hold the lines of one paragraph and the blank lines after it. */
    private fun paragraphsOf(lines: List<String>): List<List<String>> {
        val paragraphs = ArrayList<List<String>>()
        var paragraph = ArrayList<String>()
        var inGap = false
        for (line in lines) {
            val blank = line.isBlank()
            if (inGap && !blank) {
                paragraphs.add(paragraph)
                paragraph = ArrayList()
            }
            inGap = blank
            paragraph.add(line)
        }
        if (paragraph.isNotEmpty()) {
            paragraphs.add(paragraph)
        }

        return paragraphs
    }
}
