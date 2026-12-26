package com.glyphdraft.engine.models

import com.glyphdraft.core.DownloadProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration

class NetworkRetryTest {
    @Test
    fun onlyAProblemThatMayPassIsAskedAgainAndOnlyOnce() {
        // the problem, how often is asked in all
        val cases =
            listOf(
                DownloadProblem.Unreachable to 2,
                DownloadProblem.Failed("a", "Connection reset") to 2,
                DownloadProblem.Refused("a", 429) to 2,
                DownloadProblem.Refused("a", 503) to 2,
                DownloadProblem.Refused("a", 404) to 1,
                DownloadProblem.TooLong("a", 1) to 1,
                DownloadProblem.Incomplete("a", 1, 2) to 1,
                DownloadProblem.WrongChecksum("a") to 1,
            )

        for ((problem, times) in cases) {
            val asked = ArrayList<String>()

            val outcomes = ask(asked, listOf("a")) { problem }

            assertEquals(mapOf("a" to Outcome.Failure(problem)), outcomes, "$problem")
            assertEquals(times, asked.size, "$problem")
        }
    }

    @Test
    fun onlyWhatWasRefusedIsAskedAgainAndTheSecondAnswerCounts() {
        val asked = ArrayList<String>()

        val outcomes = ask(asked, listOf("a", "b", "c")) { if (it == "b" && asked.size <= 3) DownloadProblem.Unreachable else null }

        assertEquals(listOf("a", "b", "c", "b"), asked)
        assertEquals(listOf("a", "b", "c").associateWith { Outcome.Success(it) }, outcomes)
    }

    /**
     * Asks for [items] without a pause and notes each in [asked]; an item without a problem is a success. Nothing is
     * logged: the line would look like a retry of the build.
     */
    private fun ask(asked: MutableList<String>, items: List<String>, problemOf: (String) -> Problem?): Map<String, Outcome<String>> =
        NetworkRetry.outcomesOf(items, Duration.ZERO, log = {}) { item ->
            asked.add(item)
            problemOf(item)?.let { Outcome.Failure(it) } ?: Outcome.Success(item)
        }
}
