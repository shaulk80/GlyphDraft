package com.glyphdraft.engine.speech

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Brings quiet speech up to the level of the rest, for audio that goes to an online service: a service left out a fifth
 * to a third of a recording where quiet and loud speech stood side by side (decision 0050).
 *
 * Each frame of 0.1 s is amplified until the loudest sample near it, [NEIGHBOUR_FRAMES] to each side, reaches
 * [TARGET_PEAK], by [MAX_GAIN] at most; nothing is made quieter. The gain moves evenly from one frame to the next, so it
 * makes no clicks, and no sample that was below the target ends above it.
 */
internal object SpeechLeveller {
    private const val FRAME = SpeechChunk.FRAME

    /** 1 s to each side: a word or a short pause beside loud speech keeps its place under it. */
    private const val NEIGHBOUR_FRAMES = 10

    private const val TARGET_PEAK = 0.7f

    /** 40 dB, which a recording that peaks at -40 dB needs. */
    private const val MAX_GAIN = 100f

    fun level(samples: FloatArray): FloatArray {
        if (samples.isEmpty()) {
            return samples
        }

        val gains = gainsOf(framePeaks(samples))

        return FloatArray(samples.size) { samples[it] * gainAt(gains, it) }
    }

    private fun framePeaks(samples: FloatArray): FloatArray =
        FloatArray((samples.size + FRAME - 1) / FRAME) { frame ->
            var peak = 0f
            for (at in frame * FRAME until min(samples.size, (frame + 1) * FRAME)) {
                peak = max(peak, abs(samples[at]))
            }

            peak
        }

    private fun gainsOf(peaks: FloatArray): FloatArray =
        FloatArray(peaks.size) { frame ->
            var near = 0f
            for (other in max(0, frame - NEIGHBOUR_FRAMES)..min(peaks.lastIndex, frame + NEIGHBOUR_FRAMES)) {
                near = max(near, peaks[other])
            }

            if (near > 0f) {
                (TARGET_PEAK / near).coerceIn(1f, MAX_GAIN)
            } else {
                1f
            }
        }

    /** The gain of the sample [at]: between the gains of the two frames whose middles are around it. */
    private fun gainAt(gains: FloatArray, at: Int): Float {
        val position = (at + 0.5f) / FRAME - 0.5f
        val before = floor(position).toInt()
        val from = gains[before.coerceIn(0, gains.lastIndex)]
        val to = gains[(before + 1).coerceIn(0, gains.lastIndex)]

        return from + (to - from) * (position - before)
    }
}
