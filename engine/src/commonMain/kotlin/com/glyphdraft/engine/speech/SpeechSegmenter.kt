package com.glyphdraft.engine.speech

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

/**
 * One piece of audio for one window of the model: at most 30 s that hold some sound. [afterPause] is true when a long
 * pause stands before it; [endSample] is where it ends, counted from the start of the whole audio.
 */
internal class SpeechChunk(
    val samples: FloatArray,
    val afterPause: Boolean,
    val endSample: Long,
)

/**
 * Cuts audio that arrives piece by piece into [SpeechChunk]s. The sound is looked at in frames of 0.1 s. A frame is
 * quiet when it is [RANGE_DB] below the loudest frame so far (the limit stays between [FLOOR_DB] and [CEILING_DB]).
 *
 * - A pause of [PAUSE_FRAMES] ends the chunk; the pause itself is not given to the model.
 * - A chunk that reaches 30 s is cut in the longest pause of its second half, or at its quietest place there when there is
 *   no pause.
 * - Audio that never rises above the quiet limit gives no chunk at all, so the model is not asked about plain silence.
 */
internal class SpeechSegmenter {
    private val buffer = FloatArray(MelSpectrogram.WINDOW_SAMPLES)
    private val levels = FloatArray(MAX_FRAMES)
    private val quiet = BooleanArray(MAX_FRAMES)
    private val partial = FloatArray(FRAME)
    private var partialSize = 0
    private var size = 0
    private var frames = 0
    private var hasSound = false
    private var quietRun = 0
    private var afterPause = false
    private var loudest = SILENT_DB

    /** How many samples of the audio have been looked at. */
    var position = 0L
        private set

    /** Takes the next [samples] and returns the chunks that are complete now. */
    fun add(samples: FloatArray): List<SpeechChunk> {
        val chunks = ArrayList<SpeechChunk>()
        var from = 0
        while (from < samples.size) {
            val count = min(FRAME - partialSize, samples.size - from)
            samples.copyInto(partial, partialSize, from, from + count)
            partialSize += count
            from += count
            if (partialSize == FRAME) {
                takeFrame()?.let { chunks.add(it) }
            }
        }

        return chunks
    }

    /** The audio is over: what is still held. */
    fun finish(): List<SpeechChunk> {
        val chunks = ArrayList<SpeechChunk>()
        if (partialSize > 0) {
            takeFrame()?.let { chunks.add(it) }
        }

        if (hasSound) {
            chunks.add(emit(frames))
        }

        return chunks
    }

    private fun takeFrame(): SpeechChunk? {
        val level = levelOf(partial, partialSize)
        loudest = max(loudest, level)
        val isQuiet = level < (loudest - RANGE_DB).coerceIn(FLOOR_DB, CEILING_DB)
        if (!isQuiet && !hasSound) {
            hasSound = true
            afterPause = quietRun >= PAUSE_FRAMES
        }
        quietRun = if (isQuiet) quietRun + 1 else 0
        append(level, isQuiet)

        if (!hasSound) {
            // Only a little of the quiet before the sound is kept.
            drop(max(0, frames - LEAD_IN_FRAMES))
            return null
        }

        if (quietRun >= PAUSE_FRAMES) {
            val chunk = emit(frames - quietRun + LEAD_IN_FRAMES)
            drop(frames)
            return chunk
        }

        if (frames == MAX_FRAMES) {
            return cut()
        }

        return null
    }

    private fun append(level: Float, isQuiet: Boolean) {
        partial.copyInto(buffer, size, 0, partialSize)
        size += partialSize
        position += partialSize
        partialSize = 0
        levels[frames] = level
        quiet[frames] = isQuiet
        frames++
    }

    /** The first [count] frames as a chunk. The buffer is not changed. */
    private fun emit(count: Int): SpeechChunk {
        val length = min(size, count * FRAME)

        return SpeechChunk(buffer.copyOfRange(0, length), afterPause, position - (size - length))
    }

    private fun drop(count: Int) {
        val length = min(size, count * FRAME)
        buffer.copyInto(buffer, 0, length, size)
        levels.copyInto(levels, 0, count, frames)
        quiet.copyInto(quiet, 0, count, frames)
        size -= length
        frames -= count
        if (frames == 0) {
            hasSound = false
        }
    }

    private fun cut(): SpeechChunk {
        val at = longestPause() ?: quietestFrame()
        val chunk = emit(at)
        drop(at)
        hasSound = (0 until frames).any { !quiet[it] }
        // The speech goes on: no pause stands between the two chunks.
        afterPause = false

        return chunk
    }

    /**
     * The middle of the longest run of quiet frames in the second half, of equals the last; null when none is as long as
     * [MIN_PAUSE_FRAMES]. The longest one is the likeliest end of a sentence: a window that starts in the middle of one
     * often gets only that rest written down, and what follows it is left out.
     */
    private fun longestPause(): Int? {
        var length = 0
        var best = MIN_PAUSE_FRAMES
        var middle: Int? = null
        for (frame in MIN_CUT_FRAMES until MAX_FRAMES) {
            length = if (quiet[frame]) length + 1 else 0
            if (length >= best) {
                best = length
                middle = frame - length / 2
            }
        }

        return middle
    }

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

    /** The loudness of the frame in decibels below full scale (root mean square). */
    private fun levelOf(samples: FloatArray, count: Int): Float {
        var sum = 0.0
        for (i in 0 until count) {
            sum += samples[i] * samples[i]
        }

        return max(SILENT_DB.toDouble(), 10 * log10(sum / count)).toFloat()
    }

    companion object {
        private const val FRAME = AudioSamples.SAMPLE_RATE / 10
        private const val MAX_FRAMES = MelSpectrogram.WINDOW_SAMPLES / FRAME
        private const val MIN_CUT_FRAMES = MAX_FRAMES / 2
        private const val LEAD_IN_FRAMES = 2

        /** 0.3 s: shorter quiet is part of a word or of the flow of a sentence. */
        private const val MIN_PAUSE_FRAMES = 3

        /** 2 s: a pause that ends a paragraph. */
        private const val PAUSE_FRAMES = 20

        private const val RANGE_DB = 20f
        private const val FLOOR_DB = -55f
        private const val CEILING_DB = -40f
        private const val SILENT_DB = -100f
    }
}
