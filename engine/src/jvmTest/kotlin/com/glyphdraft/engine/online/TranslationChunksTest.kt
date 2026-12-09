package com.glyphdraft.engine.online

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TranslationChunksTest {
    private val limit = TranslationChunks.MAX_CHARACTERS

    @Test
    fun aTextThatFitsIsOnePart() {
        val cases = listOf("one", "one\ntwo\n\nthree", "\n\none\n\n\n", "x".repeat(limit - 1))

        for (text in cases) {
            assertEquals(listOf(text), TranslationChunks.split(text), "text of ${text.length} characters")
        }
    }

    @Test
    fun aLongTextIsCutAtBlankLinesAndJoinsBackAsItWas() {
        val paragraph = "word ".repeat(1000).trim()
        val text = listOf(paragraph, paragraph, "", paragraph, paragraph, paragraph).joinToString("\n\n")

        val parts = TranslationChunks.split(text)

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

        assertEquals(listOf(text), TranslationChunks.split(text))
    }

    @Test
    fun theBlankLinesAfterAParagraphStayWithIt() {
        val paragraph = "x".repeat(limit - 10)
        val text = "$paragraph\n\n\n$paragraph"

        assertEquals(listOf("$paragraph\n\n", paragraph), TranslationChunks.split(text))
    }
}
