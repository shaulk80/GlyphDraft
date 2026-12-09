package com.glyphdraft.engine.online

/**
 * Cuts a long text into the parts that are sent one by one (decision 0045). The cut is for progress and for a retry that
 * costs a part and not the text; quality does not need it. A cut falls only on a blank line, so a paragraph is never
 * split, and joining the parts with a line break gives the text back as it was.
 */
internal object TranslationChunks {
    /** In characters: about 1,500 words of Latin text, and under 4,500 tokens of answer in any language of the spike. */
    const val MAX_CHARACTERS = 9_000

    fun split(text: String): List<String> {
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
