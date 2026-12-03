package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/** An audio file on the device's own file system. */
fun fileAudioInput(file: File): AudioInput =
    AudioInput(file.name, file.takeIf { it.isFile }?.length()) { openFile(file) }

private fun openFile(file: File): Outcome<AudioContent> =
    try {
        val opened = RandomAccessFile(file, "r")
        Outcome.Success(channelAudioContent(file.name, opened.channel, opened))
    } catch (e: IOException) {
        Outcome.Failure("\"${file.name}\" cannot be opened.", e)
    } catch (e: SecurityException) {
        Outcome.Failure("This app is not allowed to open \"${file.name}\".", e)
    }

/**
 * The content of an opened file called [name], read through its [channel]. Closing it closes [owner], which holds the
 * channel (a file, or what a platform's picker gave).
 */
fun channelAudioContent(name: String, channel: FileChannel, owner: Closeable): AudioContent =
    ChannelAudioContent(name, channel, owner)

/** Reads by position, so a platform decoder may read from a thread of its own. */
private class ChannelAudioContent(
    private val name: String,
    private val channel: FileChannel,
    private val owner: Closeable,
) : AudioContent {
    override fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Outcome<Int> =
        try {
            // The channel answers -1 at and past the end, which is AudioContent.END.
            Outcome.Success(channel.read(ByteBuffer.wrap(buffer, offset, length), position))
        } catch (e: IOException) {
            Outcome.Failure("\"$name\" could not be read.", e)
        }

    override fun close() {
        owner.close()
    }
}
