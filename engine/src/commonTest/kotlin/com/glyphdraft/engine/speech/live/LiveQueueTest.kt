package com.glyphdraft.engine.speech.live

import com.glyphdraft.engine.speech.SpeechChunk
import kotlin.test.Test
import kotlin.test.assertEquals

class LiveQueueTest {
    private val queue = LiveQueue()

    @Test
    fun aNewerReadingOfTheSameWindowTakesThePlaceOfAWaitingOne() {
        queue.add(reading(from = 0, to = 30))
        queue.add(reading(from = 0, to = 60))
        queue.add(reading(from = 60, to = 90))

        assertEquals(listOf(0 to 60, 60 to 90), rest().map { it.from to it.to })
    }

    /** The first window is in the hands of the recognizer: only its end waits, and its text is whole. */
    @Test
    fun onlyAWindowThatWaitsToBeReadIsGivenUp() {
        queue.add(reading(from = 0, to = 250))
        queue.next()
        queue.add(end(from = 0, to = 270))
        for (from in listOf(300, 600, 900)) {
            queue.add(reading(from, to = from + 250))
            queue.add(end(from, to = from + 270))
        }
        queue.add(reading(from = 1200, to = 1230))

        assertEquals(
            listOf(0 to false, 300 to true, 600 to true, 900 to true, 1200 to false),
            rest().map { it.from to it.isGivenUp },
        )
    }

    @Test
    fun whatIsGivenUpStaysSo() {
        repeat(2) { round ->
            for (number in 0 until 3) {
                val from = (round * 3 + number) * 300
                queue.add(reading(from, to = from + 250))
                queue.add(end(from, to = from + 270))
            }
        }
        queue.add(reading(from = 1800, to = 1830))

        assertEquals(List(6) { true } + false, rest().map { it.isGivenUp })
    }

    private fun rest(): List<LiveTask> = generateSequence { queue.next() }.toList()

    private fun reading(from: Int, to: Int): LiveTask {
        val frames = to - from
        val samples = FloatArray(frames * SpeechChunk.FRAME)
        val chunk = SpeechChunk(samples, afterPause = false, to.toLong() * SpeechChunk.FRAME, BooleanArray(frames))

        return LiveTask(from, to, chunk, finishes = false, afterPause = false)
    }

    private fun end(from: Int, to: Int) = LiveTask(from, to, chunk = null, finishes = true, afterPause = false)
}
