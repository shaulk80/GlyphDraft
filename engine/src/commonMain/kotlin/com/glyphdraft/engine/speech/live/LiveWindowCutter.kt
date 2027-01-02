package com.glyphdraft.engine.speech.live

import com.glyphdraft.engine.speech.FrameBuffer
import com.glyphdraft.engine.speech.SpeechChunk
import kotlin.math.max
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Follows speech frame by frame and says when to read the open window, by the rule of decision 0076:
 *
 * - at a pause of [PAUSE]; when the window then has [finishAfter] frames or more it is finished, else the next phrase is
 *   read together with it;
 * - in the middle of a phrase after every [DRAFT_EVERY] of new speech, when the recognizer has nothing else to do;
 * - a pause of [LONG_PAUSE] finishes the window in any case and starts a paragraph;
 * - a window that is as long as the model can take is cut in two.
 *
 * Without speech no window is open and nothing is read.
 */
internal class LiveWindowCutter(var finishAfter: Int) {
    private val buffer = FrameBuffer()
    private var from = 0
    private var isOpen = false
    private var afterPause = false
    private var quietRun = 0
    private var unread = 0

    /** How many frames were heard. */
    val position: Int get() = from + buffer.frames

    /** Takes the next [frame] and returns what is to be done now. [isIdle] when the recognizer waits for work. */
    fun take(frame: HeardFrame, isIdle: Boolean): List<LiveTask> {
        append(frame)
        if (!isOpen && !frame.isSpeech) {
            // Only a little of the quiet before the speech is kept.
            drop(max(0, buffer.frames - LEAD_IN_FRAMES))
            quietRun++
            return emptyList()
        }

        if (!isOpen) {
            isOpen = true
            afterPause = quietRun >= LONG_PAUSE.frames
            unread = 0
        }
        if (frame.isSpeech) {
            quietRun = 0
            unread++
        } else {
            quietRun++
        }

        return tasks(isIdle)
    }

    /** The open window to be read again, for example in another language; null when there is none. */
    fun readAgain(): LiveTask? {
        if (!isOpen) {
            return null
        }

        return read(buffer.frames)
    }

    private fun tasks(isIdle: Boolean): List<LiveTask> =
        when {
            // Also when a draft has just heard all of it: only the reading of a whole phrase notices words left out (#92).
            quietRun == PAUSE.frames -> listOf(endPhrase())
            quietRun == LONG_PAUSE.frames -> listOf(finishAsItIs())
            buffer.isFull -> cut()
            unread >= DRAFT_EVERY.frames && isIdle -> listOf(read(buffer.frames))
            else -> emptyList()
        }

    private fun endPhrase(): LiveTask {
        val finishes = buffer.frames >= finishAfter
        // Of the pause only a little is given to the model.
        val task = read(buffer.frames - quietRun + LEAD_IN_FRAMES).copy(finishes = finishes, isWholePhrase = true)
        if (finishes) {
            close()
        }

        return task
    }

    private fun finishAsItIs(): LiveTask {
        val task = LiveTask(from, position, chunk = null, finishes = true, afterPause)
        close()

        return task
    }

    private fun cut(): List<LiveTask> {
        val at = buffer.cutPlace()
        val first = read(at).copy(finishes = true, isWholePhrase = true, isFollowed = true)
        drop(at)
        // The speech goes on: no pause stands between the two.
        afterPause = false

        return listOf(first, read(buffer.frames))
    }

    /** The first [count] frames of the window, to be read as a draft. */
    private fun read(count: Int): LiveTask {
        unread = 0
        val samples = buffer.samplesOf(count)
        val end = (from + count).toLong() * SpeechChunk.FRAME

        return LiveTask(from, from + count, SpeechChunk(samples, afterPause, end, buffer.quietOf(count)), finishes = false, afterPause)
    }

    private fun append(frame: HeardFrame) {
        val level = FrameBuffer.levelOf(frame.samples, frame.samples.size)
        buffer.append(frame.samples, frame.samples.size, level, isQuiet = !frame.isSpeech)
    }

    private fun close() {
        drop(buffer.frames)
        isOpen = false
    }

    private fun drop(count: Int) {
        buffer.drop(count)
        from += count
    }

    private companion object {
        const val LEAD_IN_FRAMES = 2
        val PAUSE = 500.milliseconds
        val LONG_PAUSE = 2.seconds
        val DRAFT_EVERY = 3.seconds
    }
}
