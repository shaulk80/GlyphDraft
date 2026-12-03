package com.glyphdraft.engine.speech

import kotlin.test.Test
import kotlin.test.assertEquals

class TimestampRulesTest {
    private class Case(
        val name: String,
        val written: List<Int>,
        val allowed: List<Int>,
        /** The score of every time id; the words have 0. */
        val timeScore: Float = -10f,
    )

    private val ids = FakeWhisper.vocabulary.ids

    /** The ids 0 to the end are words and the end; after "no times" come the times 0, 1, 2 and so on. */
    private val first = ids.noTimestamps + 1
    private val times = (0..59).map { first + it }
    private val words = (0 until ids.end).toList()
    private val wordsAndEnd = words + ids.end

    @Test
    fun onlyTheIdsThatMayFollowAreLeft() {
        val cases =
            listOf(
                Case("the start is a time of the first second", emptyList(), times.take(TimestampRules.LATEST_FIRST_TIME + 1)),
                Case("after the first time, a word", listOf(first), wordsAndEnd),
                Case("among words, a later time or a word", listOf(first + 2, 0), wordsAndEnd + times.drop(3)),
                Case("after a closing time, the next start or the end", listOf(first, 0, first + 5), listOf(ids.end) + times.drop(5)),
                Case("after a start, a word", listOf(first, 0, first + 5, first + 5), wordsAndEnd),
                Case("times more likely than any word", listOf(first, 0), times.drop(1), timeScore = 0f),
            )

        for (case in cases) {
            val scores = FloatArray(first + times.size) { if (it >= first) case.timeScore else 0f }

            TimestampRules.apply(scores, case.written, ids)

            val allowed = scores.indices.filter { scores[it] != Float.NEGATIVE_INFINITY }
            assertEquals(case.allowed.sorted(), allowed, case.name)
        }
    }
}
