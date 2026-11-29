package com.glyphdraft.engine.layout

import com.glyphdraft.core.PageText
import kotlin.test.Test
import kotlin.test.assertEquals

class UnplacedLayoutTest {
    /** A text as an online reader gives it, and the running text expected of it. */
    private val cases =
        listOf(
            // The next line goes on in lower case.
            "We are always glad to see new members,\nno experience is needed." to
                "We are always glad to see new members, no experience is needed.",
            // A comma at the end, and a next line that starts with a capital.
            "Milk, bread rolls,\nApples and cheese." to "Milk, bread rolls, Apples and cheese.",
            // A full line without any other sign: Hebrew has no capitals. The short last line stays on its own.
            "בקיץ שעבר חשבון המים שלנו\nעלה בחדות כדי לחסוך קנינו\nשתי חביות" to
                "בקיץ שעבר חשבון המים שלנו עלה בחדות כדי לחסוך קנינו שתי חביות",
            // Chinese lines are joined without a space.
            "我们每个星期六早上都在花园里\n见面，欢迎你来。" to "我们每个星期六早上都在花园里见面，欢迎你来。",
            // A hyphenated word.
            "Please send the informa-\ntion today." to "Please send the information today.",
            // Short lines are complete, however they begin.
            "Buy fresh milk\nCall the bank\nWater plants" to "Buy fresh milk\nCall the bank\nWater plants",
            // A line much shorter than the longest one had room for the next word.
            "A heading of the letter\nThe first paragraph of the letter is much longer than that" to
                "A heading of the letter\nThe first paragraph of the letter is much longer than that",
            // A list, a colon and a sentence end keep their breaks, whatever follows.
            "Please bring the following:\n- gloves and strong shoes\n- a watering can" to
                "Please bring the following:\n- gloves and strong shoes\n- a watering can",
            "-gardening gloves and strong shoes\n-a watering can, if you have one" to
                "-gardening gloves and strong shoes\n-a watering can, if you have one",
            "The first month is free of charge.\nAfter that it costs ten." to
                "The first month is free of charge.\nAfter that it costs ten.",
        )

    @Test
    fun theRunningTextJoinsOnlyTheWrappedLines() {
        for ((read, running) in cases) {
            assertEquals(running, UnplacedLayout.compose(read).runningText, "text $read")
        }
    }

    @Test
    fun theTextKeepsItsLinesAndOneEmptyLineBetweenBlocks() {
        val page = UnplacedLayout.compose("\n  Dear friend,  \nhow are you?\n\n\n\nyours\n")

        assertEquals(PageText("Dear friend,\nhow are you?\n\nyours", "Dear friend, how are you?\n\nyours"), page)
    }

    @Test
    fun anEmptyTextStaysEmpty() {
        assertEquals(PageText("", ""), UnplacedLayout.compose(" \n "))
    }
}
