package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/** An audio file on the device's own file system. */
fun fileAudioInput(file: File): AudioInput =
    AudioInput(file.name, file.takeIf { it.isFile }?.length()) { openFile(file) }

private fun openFile(file: File): Outcome<AudioContent> =
    try {
        // Unlike a RandomAccessFile this lets the user delete or rename the file on Windows while it is open in the player.
        val channel = FileChannel.open(file.toPath(), StandardOpenOption.READ)
        Outcome.Success(channelAudioContent(file.name, channel, channel))
    } catch (e: IOException) {
        Outcome.Failure(FileProblem.NotOpened(file.name), e)
    } catch (e: SecurityException) {
        Outcome.Failure(FileProblem.NotAllowed(file.name), e)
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
            Outcome.Failure(FileProblem.Unreadable(name, e.detail), e)
        }

    override fun close() {
        owner.close()
    }
}
