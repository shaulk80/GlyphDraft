package com.glyphdraft.engine.speech

import kotlin.test.Test
import kotlin.test.assertEquals

class RepetitionGuardTest {
    private class Case(val what: String, val ids: List<Int>, val surplus: Int)

    @Test
    fun onlyALongRunOfTheSameGroupCountsAsALoop() {
        val cases =
            listOf(
                Case("nothing", emptyList(), 0),
                Case("plain text", (1..40).toList(), 0),
                Case("a word said thrice", listOf(1, 2, 7, 7, 7), 0),
                Case("one id eleven times", listOf(1) + List(11) { 7 }, 0),
                Case("one id twelve times", listOf(1) + List(12) { 7 }, 11),
                Case("two ids six times", listOf(1) + List(6) { listOf(7, 8) }.flatten(), 10),
                Case("five ids three times", List(3) { listOf(3, 4, 5, 6, 7) }.flatten(), 0),
                Case("five ids four times", listOf(1, 2) + List(4) { listOf(3, 4, 5, 6, 7) }.flatten(), 15),
                Case("a loop that something followed", List(12) { 7 } + 8, 0),
            )

        for (case in cases) {
            assertEquals(case.surplus, RepetitionGuard.surplus(case.ids), case.what)
        }
    }
}
