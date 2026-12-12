package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import kotlin.time.Duration

/** Reads an audio file as the sound the speech models take. Each platform has its own implementation (decision 0032). */
fun interface AudioDecoder {
    /**
     * Opens [audio] for reading; the caller closes what it gets. A file that cannot be opened, a format the platform does
     * not read and a damaged file are an [Outcome.Failure] with a message for the user. Blocks.
     */
    fun open(audio: AudioInput): Outcome<AudioSamples>
}

/**
 * The sound of one file as mono samples at [SAMPLE_RATE], between -1 and 1, given piece by piece, so that a long file is
 * never in memory as a whole. Calls block.
 */
interface AudioSamples : AutoCloseable {
    /** The length of the whole audio as the file declares it (an estimate for some files), or null while unknown. */
    val duration: Duration?

    /** The next piece, of a few seconds at most; an empty array when the audio is over. */
    fun read(): Outcome<FloatArray>

    companion object {
        const val SAMPLE_RATE = 16_000
    }
}
