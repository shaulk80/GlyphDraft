package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.LiveSegment
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.engine.speech.SpeechChunk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

class LiveDraftTest {
    private val draft = LiveDraft()
    private val shown: LiveSpeechState get() = draft.shownIn(LiveSpeechState())

    @Test
    fun whatTwoReadingsSayAlikeIsSettled() {
        val cases =
            listOf(
                Triple("", "Hello there", ""),
                Triple("Hello", "Hello there", "Hello"),
                Triple("Hello, the", "Hello there", "Hello"),
                Triple("hello there", "Hello, there.", "Hello, there."),
                Triple("Eight trains", "8 trains", ""),
                Triple("你好吗", "你好。他们", "你好"),
                Triple("Привет, мир", "Привет мир и", "Привет мир"),
                Triple("Hello", "", ""),
            )

        for ((before, now, settled) in cases) {
            assertEquals(settled, now.take(AgreedText.length(before, now)), "'$before', then '$now'")
        }
    }

    @Test
    fun theOpenWindowChangesAndTheFinishedOnesStay() {
        draft.take(task(0, 30), "One")
        assertEquals("One" to 0, shown.text to shown.settledLength)

        draft.take(task(0, 60), "One two")
        assertEquals("One two" to 3, shown.text to shown.settledLength)

        draft.take(task(0, 110, finishes = true), "One, two, three.")
        assertEquals("One, two, three." to 16, shown.text to shown.settledLength)

        draft.take(task(140, 170, afterPause = true), "Four")
        assertEquals("One, two, three.\n\nFour" to 16, shown.text to shown.settledLength)
        draft.take(task(140, 200, afterPause = true), "Four five")
        assertEquals("One, two, three.\n\nFour five" to 22, shown.text to shown.settledLength)

        val segments =
            listOf(
                LiveSegment(0.seconds, 11.seconds, "One, two, three.", isFinished = true),
                LiveSegment(14.seconds, 20.seconds, "Four five", isFinished = false),
            )
        assertEquals(segments, shown.segments)
    }

    @Test
    fun aWindowIsFinishedWithWhatItHas() {
        draft.take(task(0, 30), "One")
        draft.take(task(0, 50, finishes = true))
        // Nothing was understood here.
        draft.take(task(60, 90, finishes = true), "")
        draft.take(task(100, 130), "two")
        draft.take(task(100, 200, finishes = true).copy(isGivenUp = true))

        assertEquals("One two…", shown.text)
        assertEquals(listOf("One", "two…"), shown.segments.map { it.text })
    }

    @Test
    fun aReadingThatHasNotBegunGivesWayToANewerOneOfTheSameWindow() {
        val queue = LiveQueue()
        val asked =
            listOf(
                task(0, 30),
                task(0, 60),
                task(0, 110, finishes = true),
                task(110, 140),
                task(110, 150, finishes = true).copy(chunk = null),
                task(170, 200),
            )

        asked.forEach(queue::add)

        assertEquals(asked.drop(2), waitingIn(queue))
    }

    @Test
    fun aQueueThatIsFarBehindGivesUpWhatWaits() {
        val queue = LiveQueue()
        // Each has 11 s of speech; 60 s may wait.
        repeat(7) { queue.add(task(it * 110, (it + 1) * 110, finishes = true)) }

        val waiting = waitingIn(queue)

        assertEquals(7, waiting.size)
        assertEquals(List(6) { true } + false, waiting.map { it.isGivenUp })
        assertEquals(List(6) { false } + true, waiting.map { it.chunk != null })
    }

    private fun waitingIn(queue: LiveQueue): List<LiveTask> = generateSequence { queue.next() }.toList()

    private fun task(from: Int, to: Int, finishes: Boolean = false, afterPause: Boolean = false): LiveTask {
        val chunk = SpeechChunk(FloatArray(0), afterPause, 0, BooleanArray(to - from))

        return LiveTask(from, to, chunk, finishes, afterPause)
    }
}
