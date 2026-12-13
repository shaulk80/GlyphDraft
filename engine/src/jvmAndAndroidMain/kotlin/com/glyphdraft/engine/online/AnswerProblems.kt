package com.glyphdraft.engine.online

import com.glyphdraft.core.Outcome

/** Why an answer is not a finished one. Each service says it in its own words; the user is told the same. */
internal sealed interface AnswerEnd {
    data object Declined : AnswerEnd

    data object TooLong : AnswerEnd

    /** Stopped because the answer repeated a published text too closely. */
    data object Recited : AnswerEnd

    /** [reason] is the service's own word for it, null when it gave none. */
    data class Other(val reason: String?) : AnswerEnd
}

internal fun readingProblem(vendor: String, end: AnswerEnd): String =
    when (end) {
        AnswerEnd.Declined -> "$vendor declined to read this image."
        AnswerEnd.TooLong -> "The page holds more text than the online reader returns at once."
        AnswerEnd.Recited -> "$vendor stopped reading this image because its text is close to a published work."
        is AnswerEnd.Other -> "$vendor did not finish reading the image (stop reason: ${end.reason})."
    }

internal fun translationProblem(vendor: String, end: AnswerEnd): String =
    when (end) {
        AnswerEnd.Declined -> "$vendor declined to translate this text."
        AnswerEnd.TooLong -> "The text is longer than the online translator returns at once."
        AnswerEnd.Recited -> "$vendor stopped translating this text because it is close to a published work."
        is AnswerEnd.Other -> "$vendor did not finish translating the text (stop reason: ${end.reason})."
    }

internal fun unreadableAnswer(vendor: String, cause: Throwable? = null): Outcome.Failure =
    Outcome.Failure("The answer of $vendor could not be read.", cause)
