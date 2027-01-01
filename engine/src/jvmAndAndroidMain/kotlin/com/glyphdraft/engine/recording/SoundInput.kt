package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome

/** Where the sound comes from: the microphone that is the default of the system, or a test. */
interface SoundInput {
    /** Whether there is a microphone that the app may use, as far as it shows without opening it. */
    fun check(): Outcome<Unit>

    /** Opens the microphone for mono little-endian 16 bit samples and starts it; the caller closes it. */
    fun open(sampleRate: Int): Outcome<OpenMicrophone>
}

/** A microphone that hears. It holds what it heard for a second or more, until it is [read]. */
interface OpenMicrophone : AutoCloseable {
    /** The name that the system has for it, or null. */
    val name: String?

    /** Fills [buffer] with what was heard since the last call, as far as it goes; returns the bytes, 0 for none. Never waits. */
    fun read(buffer: ByteArray): Int
}
