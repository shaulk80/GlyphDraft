package com.glyphdraft.engine.speech

import kotlin.math.exp
import kotlin.math.ln

/**
 * What may come next when the model writes times between the words, as in OpenAI's Whisper code. The time ids follow
 * [WhisperIds.noTimestamps], one for every 0.02 s. The text starts with a time of the first second; a phrase stands
 * between two times; times never go back; and when all times together are more likely than the best word, a time is due.
 */
internal object TimestampRules {
    /** 1 s. */
    const val LATEST_FIRST_TIME = 50

    /** Sets the scores of the ids that may not follow [written] to negative infinity. */
    fun apply(scores: FloatArray, written: List<Int>, ids: WhisperIds) {
        val firstTime = ids.noTimestamps + 1
        // The special ids above the end, the one that asks for no times among them.
        block(scores, ids.end + 1, firstTime)
        pairTimes(scores, written, ids)
        if (written.isEmpty()) {
            block(scores, 0, firstTime)
            block(scores, firstTime + LATEST_FIRST_TIME + 1, scores.size)
        }

        if (isTimeDue(scores, firstTime)) {
            block(scores, 0, firstTime)
        }
    }

    /** A phrase ends with a time and the next begins with one: after two times a word, after one that closes, a time. */
    private fun pairTimes(scores: FloatArray, written: List<Int>, ids: WhisperIds) {
        val firstTime = ids.noTimestamps + 1
        val latest = written.lastOrNull { it >= firstTime } ?: return
        val endsInTime = written.last() >= firstTime
        val closes = endsInTime && written.size > 1 && written[written.size - 2] < firstTime
        if (endsInTime) {
            if (closes) {
                block(scores, 0, ids.end)
            } else {
                block(scores, firstTime, scores.size)
            }
        }

        // The next phrase may start where the last one ended; every other time is later than the one before.
        block(scores, firstTime, if (closes) latest else latest + 1)
    }

    private fun isTimeDue(scores: FloatArray, firstTime: Int): Boolean {
        var highest = Float.NEGATIVE_INFINITY
        for (score in scores) {
            highest = maxOf(highest, score)
        }

        var times = 0.0
        for (id in firstTime until scores.size) {
            times += exp((scores[id] - highest).toDouble())
        }
        var word = Float.NEGATIVE_INFINITY
        for (id in 0 until minOf(firstTime, scores.size)) {
            word = maxOf(word, scores[id])
        }

        return times > 0 && ln(times) > word - highest
    }

    private fun block(scores: FloatArray, from: Int, to: Int) {
        for (id in from until minOf(to, scores.size)) {
            scores[id] = Float.NEGATIVE_INFINITY
        }
    }
}
