package com.glyphdraft.engine.speech

import kotlin.math.max
import kotlin.math.min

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
    private val buffer = FrameBuffer()
    private val partial = FloatArray(FRAME)
    private var partialSize = 0
    private var hasSound = false
    private var quietRun = 0
    private var afterPause = false
    private var loudest = FrameBuffer.SILENT_DB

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
            chunks.add(emit(buffer.frames))
        }

        return chunks
    }

    private fun takeFrame(): SpeechChunk? {
        val level = FrameBuffer.levelOf(partial, partialSize)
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
            drop(max(0, buffer.frames - LEAD_IN_FRAMES))
            return null
        }

        if (quietRun >= PAUSE_FRAMES) {
            val chunk = emit(buffer.frames - quietRun + LEAD_IN_FRAMES)
            drop(buffer.frames)
            return chunk
        }

        if (buffer.isFull) {
            return cut()
        }

        return null
    }

    private fun append(level: Float, isQuiet: Boolean) {
        buffer.append(partial, partialSize, level, isQuiet)
        position += partialSize
        partialSize = 0
    }

    /** The first [count] frames as a chunk. The buffer is not changed. */
    private fun emit(count: Int): SpeechChunk {
        val samples = buffer.samplesOf(count)

        return SpeechChunk(samples, afterPause, position - (buffer.size - samples.size), buffer.quietOf(count))
    }

    private fun drop(count: Int) {
        buffer.drop(count)
        if (buffer.frames == 0) {
            hasSound = false
        }
    }

    private fun cut(): SpeechChunk {
        val at = buffer.cutPlace()
        val chunk = emit(at)
        drop(at)
        hasSound = buffer.hasSound
        // The speech goes on: no pause stands between the two chunks.
        afterPause = false

        return chunk
    }

    companion object {
        private const val FRAME = SpeechChunk.FRAME
        private const val LEAD_IN_FRAMES = 2

        /** 2 s: a pause that ends a paragraph. */
        private const val PAUSE_FRAMES = 20

        private const val RANGE_DB = 20f
        private const val FLOOR_DB = -55f
        private const val CEILING_DB = -40f
    }
}
