package com.glyphdraft.engine.speech

import com.glyphdraft.core.Outcome

/** The neural part of Whisper: an encoder that hears a window, and a decoder that writes what was said in it. */
internal interface WhisperNetwork {
    /** Runs the encoder over the features of one window ([MelSpectrogram]). The caller closes the result. Blocks. */
    fun encode(features: FloatArray): Outcome<EncodedWindow>
}

internal interface EncodedWindow : AutoCloseable {
    /** A decoder over this window that has read nothing yet. The caller closes it before the window. */
    fun decoder(): TokenDecoder
}

internal interface TokenDecoder : AutoCloseable {
    /**
     * Feeds [ids] after those fed before and returns the scores of every id as the next one. The array is the caller's.
     * Blocks.
     */
    fun next(ids: IntArray): Outcome<FloatArray>
}
