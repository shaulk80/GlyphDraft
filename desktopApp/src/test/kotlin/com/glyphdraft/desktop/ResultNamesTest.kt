package com.glyphdraft.desktop

import com.glyphdraft.core.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ResultNamesTest {
    @Test
    fun aResultIsNamedAfterItsFileWithoutWhatASystemDoesNotAllow() {
        val cases =
            mapOf(
                "scan.jpg" to "scan",
                "scan.2026.tar.png" to "scan.2026.tar",
                "Страница 3.jpg" to "Страница 3",
                "a:b?*\"<c>|d\\e/f\n.jpg" to "a_b____c__d_e_f_",
                "scan. .jpg" to "scan",
                ".jpg" to "texts",
                "CON.png" to "_CON",
                "lpt1.old.png" to "_lpt1.old",
                "console.png" to "console",
            )

        assertEquals(cases.values.toList(), cases.keys.map(::baseNameFor))
    }

    @Test
    fun theJoinedFileIsNamedAsTheUserTypedIt() {
        val cases = mapOf("book" to "book", " book.TXT " to "book", "my.book" to "my.book", "" to "texts", "  " to "texts", ".txt" to "texts")

        assertEquals(cases.values.toList(), cases.keys.map(::joinedBaseName))
    }

    @Test
    fun aLongNameIsCutBetweenTwoCharacters() {
        // letters of 1, 2 and 4 bytes; the last takes two places in a string
        for (letter in listOf("a", "ж", "😀")) {
            val name = baseNameFor("x" + letter.repeat(200) + ".jpg")

            assertTrue(name.toByteArray().size in 177..180, name)
            assertEquals("x" + letter.repeat((name.length - 1) / letter.length), name)
        }
    }

    @Test
    fun theTranslationIsNamedAfterTheText() {
        assertEquals("scan (2).de.txt", translationName("scan (2).txt", Language.German))
        assertEquals(listOf("scan", "scan (2)", "scan (3)"), numbered("scan").take(3).toList())
    }
}
