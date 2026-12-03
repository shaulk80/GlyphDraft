package com.glyphdraft.engine.speech

import kotlin.test.Test
import kotlin.test.assertEquals

class TranscriptTest {
    private class Case(val what: String, val pieces: List<Pair<String, Boolean>>, val expected: String)

    @Test
    fun windowsAreJoinedByWhatStandsBetweenThem() {
        val cases =
            listOf(
                Case("one window", listOf("Hello." to false), "Hello."),
                Case("a space", listOf("We met" to false, "at noon." to false), "We met at noon."),
                Case("a long pause", listOf("One." to false, "Two." to true), "One.\n\nTwo."),
                Case("a pause before the first text", listOf("One." to true), "One."),
                Case("an empty window", listOf("One." to false, "" to false, "Two." to false), "One. Two."),
                Case("a pause before an empty window", listOf("One." to false, "" to true, "Two." to false), "One.\n\nTwo."),
                Case("Japanese", listOf("駅で。" to false, "また明日。" to false), "駅で。また明日。"),
                Case("Chinese before Latin", listOf("我们用" to false, "GlyphDraft" to false), "我们用 GlyphDraft"),
            )

        for (case in cases) {
            val transcript = Transcript()
            case.pieces.forEach { (piece, afterPause) -> transcript.add(piece, afterPause) }

            assertEquals(case.expected, transcript.text, case.what)
        }
    }
}
