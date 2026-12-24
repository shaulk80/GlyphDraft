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
    private const val NO_TEXT_PROMPT = "If the image holds no text, reply with nothing."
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
     * The texts in [answer]; [correct] must be what the [prompt] was made with. A missing corrected text leaves the
     * reading usable ([PageTranscript.corrected]), with a problem that names the [vendor].
     */
    fun transcriptOf(answer: String, correct: Boolean, vendor: String): PageTranscript =
        if (correct) split(answer, vendor) else PageTranscript(answer)

    /** The two texts of [answer], at the first line that is the [CORRECTED_MARK]. */
    private fun split(answer: String, vendor: String): PageTranscript {
        val lines = answer.lines()
        val mark = lines.indexOfFirst(::isCorrectedMark)
        if (mark < 0) {
            return PageTranscript(answer, noCorrection(vendor))
        }

        val written = lines.take(mark).joinToString("\n").trim()
        val corrected = lines.drop(mark + 1).joinToString("\n").trim()
        if (corrected.isEmpty()) {
            return PageTranscript(written, noCorrection(vendor))
        }

        return PageTranscript(written, Outcome.Success(corrected))
    }

    private fun noCorrection(vendor: String): Outcome.Failure =
        Outcome.Failure(OnlineProblem.NoCorrection(vendor))

    /** A model does not always write the spaces of the mark as asked, so they do not count. */
    private fun isCorrectedMark(line: String): Boolean = withoutSpaces(line).equals(withoutSpaces(CORRECTED_MARK), ignoreCase = true)

    private fun withoutSpaces(text: String): String = text.filterNot { it.isWhitespace() }
}
