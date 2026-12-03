package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/** An audio file on the device's own file system. */
fun fileAudioInput(file: File): AudioInput =
    AudioInput(file.name, file.takeIf { it.isFile }?.length()) { openFile(file) }

private fun openFile(file: File): Outcome<AudioContent> =
    try {
        Outcome.Success(FileAudioContent(file.name, RandomAccessFile(file, "r")))
    } catch (e: IOException) {
        Outcome.Failure("\"${file.name}\" cannot be opened.", e)
    } catch (e: SecurityException) {
        Outcome.Failure("This app is not allowed to open \"${file.name}\".", e)
    }

private class FileAudioContent(private val name: String, private val file: RandomAccessFile) : AudioContent {
    // Synchronized: a platform decoder may read from a thread of its own.
    @Synchronized
    override fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Outcome<Int> =
        try {
            file.seek(position)
            // RandomAccessFile answers -1 at the end, which is AudioContent.END.
            Outcome.Success(file.read(buffer, offset, length))
        } catch (e: IOException) {
            Outcome.Failure("\"$name\" could not be read.", e)
        }

    @Synchronized
    override fun close() {
        file.close()
    }
}
