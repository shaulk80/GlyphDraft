package com.glyphdraft.engine.online

import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.Outcome

/**
 * The texts of one page in an answer: [written] as on the page, and [corrected] with the writer's mistakes corrected,
 * which is null when that was not asked for.
 */
internal class PageTranscript(
    val written: String,
    val corrected: Outcome<String>? = null,
)

/** What a model is asked in order to read a page, and how its answer splits into the texts. The same for every service. */
internal object ReadingPrompts {
    private const val SYSTEM_PROMPT = "You transcribe images of text."

    /**
     * The line that stands for a page without text. Claude does not keep to "reply with nothing" and says in a sentence
     * that there is no text, which would be taken for the text (decision 0073).
     */
    private const val NO_TEXT_MARK = "=== no text ==="

    private const val NO_TEXT_PROMPT =
        "If the image holds no text, or not one word of it can be read, reply with only the line " + NO_TEXT_MARK +
            " and nothing else: no description and no explanation."
    private const val PROMPT =
        "Transcribe all the text in this image, handwritten or printed, exactly as written, keeping the line breaks. " +
            "Do not correct spelling or grammar, do not add, drop or reorder words. Reply with the text only. " +
            NO_TEXT_PROMPT

    /** The line between the two texts; a page is unlikely to hold it, unlike a plain row of signs. */
    private const val CORRECTED_MARK = "=== corrected ==="

    private const val CORRECTING_PROMPT =
        "First transcribe all the text in this image, handwritten or printed, exactly as written, keeping the line " +
            "breaks, mistakes included. Then write a line containing only " + CORRECTED_MARK + " and after it the same " +
            "text with obvious spelling, grammar and missing-letter mistakes of the writer corrected. In the second " +
            "text change nothing else: keep every sentence, its order, its line and its meaning. Reply with the two " +
            "texts only. " + NO_TEXT_PROMPT

    /** With [correct], the one request asks for both texts (decision 0026). */
    fun prompt(correct: Boolean): ModelPrompt = ModelPrompt(SYSTEM_PROMPT, if (correct) CORRECTING_PROMPT else PROMPT)

    /**
     * The texts in [answer]; [correct] must be what the [prompt] was made with. A text is empty when the answer says that
     * the page has none. A missing corrected text leaves the reading usable ([PageTranscript.corrected]), with a problem
     * that names the [vendor].
     */
    fun transcriptOf(answer: String, correct: Boolean, vendor: String): PageTranscript =
        if (correct) split(answer, vendor) else PageTranscript(textOf(answer.lines()))

    /** The two texts of [answer], at the first line that is the [CORRECTED_MARK]. */
    private fun split(answer: String, vendor: String): PageTranscript {
        val lines = answer.lines()
        val mark = lines.indexOfFirst { isMark(it, CORRECTED_MARK) }
        if (mark < 0) {
            return PageTranscript(textOf(lines), noCorrection(vendor))
        }

        val written = textOf(lines.take(mark))
        val corrected = textOf(lines.drop(mark + 1))
        if (corrected.isEmpty()) {
            return PageTranscript(written, noCorrection(vendor))
        }

        return PageTranscript(written, Outcome.Success(corrected))
    }

    /** The text of [lines]; empty when one of them is the [NO_TEXT_MARK], whatever the model says around it. */
    private fun textOf(lines: List<String>): String {
        if (lines.any { isMark(it, NO_TEXT_MARK) }) {
            return ""
        }

        return lines.joinToString("\n").trim()
    }

    private fun noCorrection(vendor: String): Outcome.Failure =
        Outcome.Failure(OnlineProblem.NoCorrection(vendor))

    /** A model does not always write the spaces of a [mark] as asked, so they do not count. */
    private fun isMark(line: String, mark: String): Boolean = withoutSpaces(line).equals(withoutSpaces(mark), ignoreCase = true)

    private fun withoutSpaces(text: String): String = text.filterNot { it.isWhitespace() }
}
