package com.glyphdraft.engine.speech.live

import com.glyphdraft.engine.speech.SpeechChunk
import com.glyphdraft.engine.speech.live.LiveSounds.quiet
import com.glyphdraft.engine.speech.live.LiveSounds.speech
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LiveWindowCutterTest {
    /** A task in short: the frames, whether the window is finished, and whether it is read. */
    private data class Asked(val from: Int, val to: Int, val finishes: Boolean, val reads: Boolean)

    private class Case(val what: String, val sound: List<FloatArray>, val isIdle: Boolean, vararg val asked: Asked)

    private val cutter = LiveWindowCutter(finishAfter = 100)

    @Test
    fun theWindowIsReadByTheRule() {
        val cases =
            listOf(
                Case("no speech", listOf(quiet(40.0)), isIdle = true),
                Case(
                    // From 0.2 s before the speech until 0.2 s after it.
                    "a phrase is read at the pause and finished at a long one",
                    listOf(quiet(1.0), speech(2.0), quiet(3.0)),
                    isIdle = true,
                    Asked(8, 32, finishes = false, reads = true),
                    Asked(8, 50, finishes = true, reads = false),
                ),
                Case(
                    "a second phrase is read with the first, and finished when both are long enough",
                    listOf(speech(6.0), quiet(1.0), speech(4.0), quiet(1.0)),
                    isIdle = false,
                    Asked(0, 62, finishes = false, reads = true),
                    Asked(0, 112, finishes = true, reads = true),
                ),
                Case(
                    "a recognizer that waits for work reads in the middle of a phrase",
                    listOf(speech(7.0)),
                    isIdle = true,
                    Asked(0, 30, finishes = false, reads = true),
                    Asked(0, 60, finishes = false, reads = true),
                ),
                Case("a busy one does not", listOf(speech(7.0)), isIdle = false),
                Case(
                    "the whole phrase is read at the pause also when a draft has just heard all of it",
                    listOf(speech(12.0), quiet(1.0)),
                    isIdle = true,
                    Asked(0, 30, finishes = false, reads = true),
                    Asked(0, 60, finishes = false, reads = true),
                    Asked(0, 90, finishes = false, reads = true),
                    Asked(0, 120, finishes = false, reads = true),
                    Asked(0, 122, finishes = true, reads = true),
                ),
                Case(
                    "a full window is cut in the longest pause of its second half, and the rest is read at once",
                    listOf(speech(20.0), quiet(0.4), speech(10.0)),
                    isIdle = false,
                    Asked(0, 201, finishes = true, reads = true),
                    Asked(201, 300, finishes = false, reads = true),
                ),
            )

        for (case in cases) {
            val cutter = LiveWindowCutter(finishAfter = 100)
            val tasks = LiveSounds.framesOf(*case.sound.toTypedArray()).flatMap { cutter.take(it, case.isIdle) }

            assertEquals(case.asked.toList(), tasks.map { Asked(it.from, it.to, it.finishes, it.chunk != null) }, case.what)
            for (task in tasks.filter { it.chunk != null }) {
                assertEquals((task.to - task.from) * SpeechChunk.FRAME, task.chunk?.samples?.size, case.what)
            }
        }
    }

    @Test
    fun onlyALongPauseStartsAParagraph() {
        val sound = arrayOf(speech(11.0), quiet(1.9), speech(11.0), quiet(2.0), speech(11.0), quiet(0.5))

        val tasks = LiveSounds.framesOf(*sound).flatMap { cutter.take(it, isIdle = false) }

        assertEquals(listOf(false, false, true), tasks.map { it.afterPause })
    }

    @Test
    fun onlyAnOpenWindowCanBeReadAgain() {
        assertNull(cutter.readAgain())

        LiveSounds.framesOf(speech(2.0)).forEach { cutter.take(it, isIdle = false) }
        val task = assertNotNull(cutter.readAgain())

        assertEquals(0 to 20, task.from to task.to)
        assertEquals(false, task.finishes)
    }
}
