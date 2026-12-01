package com.glyphdraft.engine.translation

import kotlin.test.Test
import kotlin.test.assertEquals

class CapitalsTest {
    @Test
    fun aSentenceInCapitalsComesInNormalLetterCase() {
        val cases =
            listOf(
                "ПОЖАЛУЙСТА, ВОЗЬМИТЕ С СОБОЙ:" to "Пожалуйста, возьмите с собой:",
                "- САДОВЫЕ ПЕРЧАТКИ" to "- Садовые перчатки",
                "1. CLOSE THE GATE." to "1. Close the gate.",
                "GRÜSSE AUS KÖLN" to "Grüsse aus köln",
                // A misread letter does not stop it.
                "THE MEETING IS ON THURSDAy." to "The meeting is on thursday.",
                "OPEN" to "Open",
            )

        for ((sentence, expected) in cases) {
            assertEquals(expected, Capitals.toNormalCase(sentence), "sentence: $sentence")
        }
    }

    @Test
    fun addressesStayAsTheyAre() {
        val cases =
            listOf(
                "WRITE TO Info@Example.ORG TODAY" to "Write to Info@Example.ORG today",
                "WWW.EXAMPLE.ORG IS OUR SITE" to "WWW.EXAMPLE.ORG is our site",
                // The small letters of the address do not count against the capitals around it.
                "OUR SITE: https://example.org/a/long/path/to/a/page" to "Our site: https://example.org/a/long/path/to/a/page",
            )

        for ((sentence, expected) in cases) {
            assertEquals(expected, Capitals.toNormalCase(sentence), "sentence: $sentence")
        }
    }

    @Test
    fun anythingElseStaysAsItIs() {
        val cases =
            listOf(
                "",
                "Hello world.",
                "The NASA HQ",
                "USA",
                "12:30 - 14:00",
                "שלום עולם",
                "我们在NASA工作",
                "Our site: HTTP://EXAMPLE.ORG",
                "WWW.EXAMPLE.ORG",
            )

        for (sentence in cases) {
            assertEquals(sentence, Capitals.toNormalCase(sentence), "sentence: $sentence")
        }
    }
}
