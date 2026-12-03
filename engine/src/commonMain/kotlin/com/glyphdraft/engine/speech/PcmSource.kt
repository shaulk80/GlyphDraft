package com.glyphdraft.engine.speech

import com.glyphdraft.core.Outcome
import kotlin.time.Duration

/** Samples as a platform decoder gives them: between -1 and 1, the [channels] interleaved. */
class PcmBlock(val samples: FloatArray, val sampleRate: Int, val channels: Int)

/**
 * The sound of a file at the rate and with the channels of the file: what a platform decoder produces, before
 * [ResampledSamples] turns it into the sound of the models. Calls block.
 */
interface PcmSource : AutoCloseable {
    val duration: Duration?

    /** The next block, or null when the audio is over. */
    fun read(): Outcome<PcmBlock?>
}
