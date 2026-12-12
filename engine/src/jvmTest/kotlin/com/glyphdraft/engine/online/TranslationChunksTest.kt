package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TranslationChunksTest {
    private val limit = TranslationChunks.MAX_CHARACTERS

    @Test
    fun aTextThatFitsIsOnePart() {
        val cases = listOf("one", "one\ntwo\n\nthree", "\n\none\n\n\n", "x".repeat(limit - 1))

        for (text in cases) {
            assertEquals(listOf(text), textsOf(text), "text of ${text.length} characters")
        }
    }

    @Test
    fun aLongTextIsCutAtBlankLinesAndJoinsBackAsItWas() {
        val paragraph = "word ".repeat(1000).trim()
        val text = listOf(paragraph, paragraph, "", paragraph, paragraph, paragraph).joinToString("\n\n")

        val parts = textsOf(text)

        assertEquals(text, parts.joinToString("\n"))
        assertTrue(parts.size > 1, "parts: ${parts.size}")
        for (part in parts) {
            assertTrue(part.length <= limit, "part of ${part.length} characters")
        }
    }

    @Test
    fun aParagraphIsNeverSplit() {
        val lines = List(5) { "x".repeat(limit / 2) }
        val text = lines.joinToString("\n")

        assertEquals(listOf(text), textsOf(text))
    }

    @Test
    fun theBlankLinesAfterAParagraphStayWithIt() {
        val paragraph = "x".repeat(limit - 10)
        val text = "$paragraph\n\n\n$paragraph"

        assertEquals(listOf("$paragraph\n\n", paragraph), textsOf(text))
    }

    @Test
    fun aLineThatIsTooLongIsCutAtSentenceEndsAndJoinsBackAsOneLine() {
        // the language, one sentence, what stands between two sentences
        val cases =
            listOf(
                Triple(Language.English, "This is one sentence of a long talk.", " "),
                Triple(Language.Japanese, "これは長い話の一つの文です。", ""),
            )

        for ((language, sentence, separator) in cases) {
            val line = List(2 * limit / sentence.length) { sentence }.joinToString(separator)
            val text = "$line\n\nThe end."

            val chunks = TranslationChunks.split(text, language)

            assertTrue(chunks.size > 2, "$language parts: ${chunks.size}")
            for (chunk in chunks) {
                assertTrue(chunk.text.length <= limit, "$language part of ${chunk.text.length} characters")
            }
            // The last part is the paragraph after the long line.
            for (chunk in chunks.dropLast(1)) {
                assertTrue(chunk.text.trimEnd().endsWith(sentence.last()), "$language part does not end a sentence")
            }
            assertEquals(text, TranslationChunks.join(chunks, chunks.map { it.text }, language), "$language")
        }
    }

    @Test
    fun aLongLineWithoutAnyPunctuationIsCutBetweenWords() {
        val line = "word ".repeat(limit / 2).trim()

        val chunks = TranslationChunks.split(line, Language.English)

        assertTrue(chunks.size > 1, "parts: ${chunks.size}")
        assertTrue(chunks.all { it.text.length <= limit && it.text.split(" ").all { word -> word == "word" } })
        assertEquals(line, TranslationChunks.join(chunks, chunks.map { it.text }, Language.English))
    }

    @Test
    fun thePartsOfALineAreJoinedAsTheTargetLanguageWritesSentences() {
        val chunks = listOf(TranslationChunk("a", endsInsideLine = true), TranslationChunk("b"), TranslationChunk("c"))
        val cases = mapOf(Language.German to "A B\nC", Language.Japanese to "AB\nC", Language.Chinese to "AB\nC")

        for ((language, expected) in cases) {
            assertEquals(expected, TranslationChunks.join(chunks, listOf("A", "B", "C"), language), "$language")
        }
    }

    private fun textsOf(text: String): List<String> = TranslationChunks.split(text, Language.English).map { it.text }
}
