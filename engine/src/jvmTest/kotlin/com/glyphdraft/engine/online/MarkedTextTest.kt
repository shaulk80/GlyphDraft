package com.glyphdraft.engine.online

import com.glyphdraft.core.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class MarkedTextTest {
    @Test
    fun everyLineThatIsNotBlankIsNumberedFromOne() {
        val cases =
            mapOf(
                "one" to "[1] one",
                "one\ntwo" to "[1] one\n[2] two",
                "one\n\n  \ntwo\n" to "[1] one\n\n\n[2] two\n",
                "  indented\n\tlist" to "[1]   indented\n[2] \tlist",
                "[1] Smith" to "[1] [1] Smith",
            )

        for ((text, marked) in cases) {
            assertEquals(marked, MarkedText(text).marked, "text $text")
        }
    }

    @Test
    fun theTranslatedLinesGoBackIntoThePlacesOfTheSourceLines() {
        val text = "one\n\ntwo\nthree\n\n\nfour\n"
        val answer = "[1] eins\n\n[2] zwei\n[3] drei\n\n[4] vier\n"

        val translated = success(MarkedText(text).translated(answer))

        assertEquals("eins\n\nzwei\ndrei\n\n\nvier\n", translated)
    }

    @Test
    fun theMarkerIsTakenOffWithItsOneSpaceAndNoMore() {
        val cases =
            mapOf(
                "[1] eins" to "eins",
                "[1]eins" to "eins",
                "[1]  eins" to " eins",
                "  [1] eins  " to "eins",
                "[1] " to "",
                "[1]" to "",
                "[1] [2] eins" to "[2] eins",
            )

        for ((answer, line) in cases) {
            assertEquals(line, success(MarkedText("one").translated(answer)), "answer $answer")
        }
    }

    @Test
    fun theTagsAModelEchoesAreNotPartOfTheTranslation() {
        val answer = "<text>\n[1] eins\n[2] zwei\n</text>"

        assertEquals("eins\nzwei", success(MarkedText("one\ntwo").translated(answer)))
    }

    @Test
    fun anAnswerThatDoesNotKeepTheLinesIsAFailure() {
        val cases =
            mapOf(
                "the source back" to "one\ntwo",
                "a line without marker" to "[1] eins\nzwei",
                "a remark" to "[1] eins\n[2] zwei\nNote: I kept the numbers.",
                "a line to a marker" to "[1] eins [2] zwei",
                "a marker missing" to "[1] eins",
                "a marker repeated" to "[1] eins\n[1] zwei",
                "out of order" to "[2] zwei\n[1] eins",
                "a marker added" to "[1] eins\n[2] zwei\n[3] drei",
                "starting at zero" to "[0] eins\n[1] zwei",
                "a number too large for an int" to "[99999999999999999999] eins\n[2] zwei",
                "nothing" to "",
            )

        for ((name, answer) in cases) {
            val outcome = MarkedText("one\ntwo").translated(answer)

            assertEquals(MarkedText.WRONG_MARKERS, assertIs<Outcome.Failure>(outcome, name).message, name)
        }
    }

    private fun success(outcome: Outcome<String>): String = assertIs<Outcome.Success<String>>(outcome, "$outcome").value
}
