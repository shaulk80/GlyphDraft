package com.glyphdraft.core

/**
 * An audio file handed to an engine. Unlike [ImageInput] it carries no bytes: an hour of audio is hundreds of megabytes,
 * so the engine [open]s the file and reads it piece by piece. [sizeBytes] is null when the platform does not tell it.
 */
class AudioInput(
    val name: String,
    val sizeBytes: Long?,
    private val opener: () -> Outcome<AudioContent>,
) {
    /**
     * Opens the file; the caller closes what it gets. A file that is gone or may not be read is an [Outcome.Failure].
     * Blocks, so it belongs off the main thread.
     */
    fun open(): Outcome<AudioContent> = opener()

    override fun toString(): String = "AudioInput(name=$name, size=$sizeBytes)"
}

/**
 * An opened audio file. It is read by position, because the decoder of a platform may jump back and forth in a file;
 * one that reads from the start passes the positions in order. Calls block, so they belong off the main thread.
 */
interface AudioContent : AutoCloseable {
    /**
     * Copies up to [length] bytes, starting at [position] of the file, into [buffer] from [offset] on. Success with the
     * number of bytes copied (at least one when [length] is, but it may be fewer than asked for) or [END] at or past the
     * end of the file; failure when the file cannot be read.
     */
    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Outcome<Int>

    companion object {
        const val END = -1
    }
}
