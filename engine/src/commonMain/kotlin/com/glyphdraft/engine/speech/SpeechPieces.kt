package com.glyphdraft.engine.speech

import kotlin.math.abs
import kotlin.math.min

/**
 * One piece of audio for one request to an online service. [samples] are levelled by [SpeechLeveller]; [endSample] is
 * where the piece ends, counted from the start of the whole audio. [audible] is false for a piece that is too short or
 * too silent to hold a word, which is not worth sending.
 */
internal class SpeechPiece(val samples: FloatArray, val endSample: Long, val audible: Boolean)

/**
 * Cuts audio that arrives piece by piece into [SpeechPiece]s of [maxSamples] at most (decision 0050), each cut at the
 * quietest place in the second half of its length. Unlike [SpeechSegmenter] it leaves nothing out: what is quiet beside
 * loud speech may be speech.
 */
internal class SpeechPieces(private val maxSamples: Int = MAX_SAMPLES) {
    private val buffer = FloatArray(maxSamples)
    private var size = 0
    private var emitted = 0L

    /** How many samples of the audio have been taken. */
    val position: Long get() = emitted + size

    /** Takes the next [samples] and returns the pieces that are complete now. */
    fun add(samples: FloatArray): List<SpeechPiece> {
        val pieces = ArrayList<SpeechPiece>()
        var from = 0
        while (from < samples.size) {
            // Cut only when more audio comes, so that audio of just the longest length stays whole.
            if (size == maxSamples) {
                pieces.add(take(quietestPlace()))
            }

            val count = min(maxSamples - size, samples.size - from)
            samples.copyInto(buffer, size, from, from + count)
            size += count
            from += count
        }

        return pieces
    }

    /** The audio is over: what is still held. */
    fun finish(): List<SpeechPiece> {
        if (size == 0) {
            return emptyList()
        }

        return listOf(take(size))
    }

    private fun take(count: Int): SpeechPiece {
        val samples = buffer.copyOfRange(0, count)
        buffer.copyInto(buffer, 0, count, size)
        size -= count
        emitted += count

        val audible = count >= MIN_SAMPLES && samples.any { abs(it) >= SILENT_PEAK }

        return SpeechPiece(SpeechLeveller.level(samples), emitted, audible)
    }

    /** The middle of the quietest stretch of [CUT_FRAMES] in the second half of the buffer; of equals, the last. */
    private fun quietestPlace(): Int {
        var best = maxSamples
        var lowest = Double.MAX_VALUE
        var from = maxSamples / 2
        while (from + CUT_FRAMES * FRAME <= maxSamples) {
            var energy = 0.0
            for (at in from until from + CUT_FRAMES * FRAME) {
                energy += buffer[at] * buffer[at]
            }

            if (energy <= lowest) {
                lowest = energy
                best = from + CUT_FRAMES * FRAME / 2
            }
            from += FRAME
        }

        return best
    }

    private companion object {
        const val FRAME = SpeechChunk.FRAME

        /** 60 s: 1.9 MB as 16 bit WAV, far below what the services accept. */
        const val MAX_SAMPLES = 60 * AudioSamples.SAMPLE_RATE

        /** 0.3 s, as for a pause. */
        const val CUT_FRAMES = 3

        /** 0.1 s; a shorter file is refused by OpenAI. */
        const val MIN_SAMPLES = FRAME

        /** -60 dB below full scale: nothing as quiet as this is heard, even after levelling. */
        const val SILENT_PEAK = 0.001f
    }
}
