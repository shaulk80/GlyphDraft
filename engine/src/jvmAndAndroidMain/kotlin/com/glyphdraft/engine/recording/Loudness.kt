package com.glyphdraft.engine.recording

import kotlin.math.abs
import kotlin.math.log10

/** The quietest sound that the meter shows, in dB below the loudest there can be. */
private const val QUIETEST_DB = -60f
private const val DB_PER_DECADE = 20f

/** The loudest of the samples, from 0 to 1. */
internal fun peakOf(samples: FloatArray): Float = samples.maxOfOrNull { abs(it) } ?: 0f

/** What a meter shows for a [peak]: 0 to 1, evenly in dB, as the ear hears it. */
internal fun loudnessOf(peak: Float): Float {
    if (peak <= 0f) {
        return 0f
    }

    return (1 - DB_PER_DECADE * log10(peak) / QUIETEST_DB).coerceIn(0f, 1f)
}
