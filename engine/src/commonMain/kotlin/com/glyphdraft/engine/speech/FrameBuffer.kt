package com.glyphdraft.engine.speech

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * The sound that may become the next window of the model, in frames of [SpeechChunk.FRAME] samples, with the loudness of
 * each and whether it is quiet. It holds [MAX_FRAMES] at most.
 */
internal class FrameBuffer {
    private val samples = FloatArray(MelSpectrogram.WINDOW_SAMPLES)
    private val levels = FloatArray(MAX_FRAMES)
    private val quiet = BooleanArray(MAX_FRAMES)

    /** The samples held: fewer than the frames say when the last one is not full. */
    var size = 0
        private set
    var frames = 0
        private set

    val isFull: Boolean get() = frames == MAX_FRAMES
    val hasSound: Boolean get() = (0 until frames).any { !quiet[it] }

    /** Adds the first [count] samples of [frame]. The caller makes room before. */
    fun append(frame: FloatArray, count: Int, level: Float, isQuiet: Boolean) {
        frame.copyInto(samples, size, 0, count)
        size += count
        levels[frames] = level
        quiet[frames] = isQuiet
        frames++
    }

    /** The samples of the first [count] frames. */
    fun samplesOf(count: Int): FloatArray = samples.copyOfRange(0, min(size, count * FRAME))

    /** For each of the first [count] frames whether it is quiet. */
    fun quietOf(count: Int): BooleanArray = quiet.copyOfRange(0, min(count, frames))

    fun drop(count: Int) {
        val length = min(size, count * FRAME)
        samples.copyInto(samples, 0, length, size)
        levels.copyInto(levels, 0, count, frames)
        quiet.copyInto(quiet, 0, count, frames)
        size -= length
        frames -= count
    }

    /** Where a full buffer is best cut: the longest pause of its second half, or its quietest place there. */
    fun cutPlace(): Int = SpeechChunk.middleOfLongestPause(quiet, MIN_CUT_FRAMES, MAX_FRAMES) ?: quietestFrame()

    /** The frame in the second half whose surroundings of 0.3 s are the quietest; of equals, the last. */
    private fun quietestFrame(): Int {
        var best = MIN_CUT_FRAMES
        var lowest = Float.MAX_VALUE
        for (centre in MIN_CUT_FRAMES until MAX_FRAMES - 1) {
            val around = levels[centre - 1] + levels[centre] + levels[centre + 1]
            if (around <= lowest) {
                lowest = around
                best = centre
            }
        }

        return best
    }

    companion object {
        const val MAX_FRAMES = MelSpectrogram.WINDOW_SAMPLES / SpeechChunk.FRAME
        const val SILENT_DB = -100f
        private const val FRAME = SpeechChunk.FRAME
        private const val MIN_CUT_FRAMES = MAX_FRAMES / 2

        /** The loudness of the first [count] samples in decibels below full scale (root mean square). */
        fun levelOf(samples: FloatArray, count: Int): Float {
            var sum = 0.0
            for (i in 0 until count) {
                sum += samples[i] * samples[i]
            }

            return max(SILENT_DB.toDouble(), 10 * log10(sum / count)).toFloat()
        }
    }
}
