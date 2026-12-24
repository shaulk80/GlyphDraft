package com.glyphdraft.core

import kotlin.time.Duration

/** There is no API key to work with, or it could not be stored. None of these holds the key. */
sealed interface ApiKeyProblem : Problem {
    /** No key is stored for [step]; [keyName] is what the user calls it. */
    data class Missing(val keyName: String, val step: OnlineStep) : ApiKeyProblem

    /** The key holds characters that no key has. */
    data class Malformed(val keyName: String) : ApiKeyProblem

    data object Empty : ApiKeyProblem

    data object Unreadable : ApiKeyProblem

    data object NotSaved : ApiKeyProblem

    data object NotRemoved : ApiKeyProblem
}

/**
 * An online service gave no result. A service is named as the user knows it; `said` is its own words, null when it said
 * nothing. The user's key must be taken out of them before.
 */
sealed interface OnlineProblem : Problem {
    data class NoAnswer(val step: OnlineStep) : OnlineProblem

    data class RequestFailed(val step: OnlineStep, val detail: String) : OnlineProblem

    data class KeyRefused(val service: String) : OnlineProblem

    data class Billing(val service: String, val said: String?) : OnlineProblem

    data class NoCredit(val service: String) : OnlineProblem

    data class TooManyRequests(val service: String, val said: String?) : OnlineProblem

    data class DailyLimit(val service: String) : OnlineProblem

    data class Busy(val service: String, val status: Int) : OnlineProblem

    data class Rejected(val service: String, val status: Int, val said: String?) : OnlineProblem

    data class AnswerUnreadable(val service: String) : OnlineProblem

    data class ImageNotRead(val service: String, val end: AnswerEnd) : OnlineProblem

    data class TextNotTranslated(val service: String, val end: AnswerEnd) : OnlineProblem

    /** The service refused a piece of the audio; [reason] is its own word for it. */
    data class PieceRefused(val service: String, val reason: String) : OnlineProblem

    data class PieceNotFinished(val service: String, val reason: String?) : OnlineProblem

    /** The translation does not have the lines of the text. */
    data class LinesNotKept(val service: String) : OnlineProblem

    /** The text was read, but the corrected one that was asked for did not come with it. */
    data class NoCorrection(val service: String) : OnlineProblem

    /** The [problem] came at [part] (from 1) of a text that was sent in several [parts]. */
    data class InPart(val problem: Problem, val part: Int, val parts: Int) : OnlineProblem

    /** The [problem] came when the audio was written down up to [done]. */
    data class StoppedAfter(val problem: Problem, val done: Duration) : OnlineProblem
}

/** Why an answer is not a finished one. Each service says it in its own words; the user is told the same. */
sealed interface AnswerEnd {
    data object Declined : AnswerEnd

    data object TooLong : AnswerEnd

    /** Stopped because the answer repeated a published text too closely. */
    data object Recited : AnswerEnd

    /** [reason] is the service's own word for it, null when it gave none. */
    data class Other(val reason: String?) : AnswerEnd
}
