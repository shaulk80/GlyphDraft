package com.glyphdraft.engine.ocr

import kotlin.test.Test
import kotlin.test.assertEquals

class LatinWordsTest {
    /** A word on the one line of these tests, 40 pixels high, from [left] to [right]. */
    private fun word(text: String, confidence: Int, left: Int, right: Int, hyphen: Int? = null): ReadWord =
        ReadWord(text, confidence.toFloat(), WordBox(left, 100, right, 140), hyphen)

    /** The line Tesseract read with `heb`: [words] from right to left, as it lists them. */
    private fun line(vararg words: ReadWord): ReadLine = ReadLine(words.joinToString(" ") { it.text }, WordBox(0, 100, 1000, 140), words.toList())

    /** [line] restored when `eng` reads [texts] in its spots, in their order, with [confidence]. */
    private fun restored(line: ReadLine, texts: List<String>, confidence: Int): String {
        val spots = LatinWords.spots(line)
        assertEquals(texts.size, spots.size, "spots of ${line.text}")
        return LatinWords.restore(line, spots.zip(texts.map { AreaText(it, confidence.toFloat()) }))
    }

    private val hebrew = word("קבוצה", 91, 800, 990)

    @Test
    fun doubtfulWordsThatFollowEachOtherAreOneSpotWithAMargin() {
        val line = line(hebrew, word("\\/", 78, 700, 760), word("1860008", 95, 500, 690), word("שבע", 92, 400, 480), word("ג", 70, 300, 350))

        assertEquals(
            listOf(LatinSpot(1..2, WordBox(490, 87, 770, 153)), LatinSpot(4..4, WordBox(290, 87, 360, 153))),
            LatinWords.spots(line),
        )
    }

    @Test
    fun aPrefixStartsASpotOfItsOwnAndStaysOutsideItsArea() {
        val line = line(hebrew, word("6", 93, 700, 760), word("ב-פ/צ", 0, 500, 690, hyphen = 660), word("11", 91, 400, 480))

        assertEquals(
            listOf(LatinSpot(1..1, WordBox(690, 87, 770, 153)), LatinSpot(2..3, WordBox(390, 87, 660, 153))),
            LatinWords.spots(line),
        )
    }

    @Test
    fun aPrefixedWordIsTrustedOrNotByWhatFollowsThePrefix() {
        val cases = listOf("ל-12" to 1, "ו-6" to 1, "תל-אביב" to 0)

        for ((text, spots) in cases) {
            assertEquals(spots, LatinWords.spots(line(word(text, 92, 500, 600, hyphen = 560))).size, text)
        }
    }

    private class Case(val name: String, val line: ReadLine, val read: String, val confidence: Int, val expected: String)

    @Test
    fun theEnglishReadingIsTakenWhenItIsWorthMore() {
        val doubtful = word("ג", 70, 700, 760)
        val cases =
            listOf(
                Case("a symbol", line(hebrew, word("\\/", 78, 700, 760)), "A", 90, "קבוצה A"),
                Case("doubtful Hebrew", line(hebrew, doubtful), "A", 90, "קבוצה A"),
                Case("a doubtful English reading", line(hebrew, doubtful), "ona", 46, "קבוצה ג"),
                Case("noise over Hebrew that cannot be read", line(hebrew, word("קיףץ", 3, 600, 760)), "=o & GE", 36, "קבוצה קיףץ"),
                Case("an e-mail address", line(hebrew, word("800!6", 0, 400, 760)), "anna.k@example.com", 9, "קבוצה anna.k@example.com"),
                Case("a web address", line(hebrew, word("800!6", 0, 400, 760)), "www.example.com", 9, "קבוצה www.example.com"),
                Case("no Latin letter", line(hebrew, word("12", 91, 700, 760)), "12", 96, "קבוצה 12"),
                Case("nothing read", line(hebrew, doubtful), "", 0, "קבוצה ג"),
                Case("a prefix", line(hebrew, word("ב-1860", 0, 400, 760, hyphen = 700)), "Windows", 95, "קבוצה ב-Windows"),
                Case("two words", line(hebrew, word("]א", 42, 600, 760), word("=", 60, 450, 550)), "New York", 93, "קבוצה New York"),
                Case("a lone letter read twice", line(hebrew, word("6", 90, 700, 730)), "Cc", 76, "קבוצה C"),
                Case("two letters that fit the width", line(hebrew, word("66", 90, 700, 770)), "Cc", 76, "קבוצה Cc"),
            )

        for (case in cases) {
            assertEquals(case.expected, restored(case.line, listOf(case.read), case.confidence), case.name)
        }
    }

    @Test
    fun theMarkThatEndsTheSentenceGoesToTheEnd() {
        val cases =
            listOf(
                Triple("800!6", ".Windows", "קבוצה Windows."),
                Triple("800!6", ",Visual Studio", "קבוצה Visual Studio,"),
                Triple("800!6", ", Visual Studio", "קבוצה Visual Studio,"),
                Triple("800!6.", "-anna.k@example.com", "קבוצה anna.k@example.com."),
                // No mark in the Hebrew reading: the hyphen is part of what was written.
                Triple("800!6", "-v", "קבוצה -v"),
            )

        for ((junk, read, expected) in cases) {
            assertEquals(expected, restored(line(hebrew, word(junk, 0, 400, 760)), listOf(read), 77), read)
        }
    }

    @Test
    fun aLineWithNothingToRestoreKeepsItsTextAsItWas() {
        val read = ReadLine("שלום  עולם", WordBox(0, 100, 1000, 140), listOf(word("שלום", 92, 600, 900), word("עולם", 92, 300, 550)))

        assertEquals("שלום  עולם", restored(read, emptyList(), 0))
    }
}
