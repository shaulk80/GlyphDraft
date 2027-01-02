package com.glyphdraft.desktop

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioSaver
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.dialog_save_recording
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

/** Lets the user choose where to save an audio file, and copies it there. */
class DesktopAudioSaver(
    private val chooser: FileChooser,
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AudioSaver {
    override suspend fun save(suggestedName: String, audio: AudioInput): Outcome<Boolean> =
        withContext(dispatcher) {
            chooser.chooseToSave(getString(Res.string.dialog_save_recording), suggestedName).flatMap { copyIfChosen(audio, it) }
        }

    private fun copyIfChosen(audio: AudioInput, target: Path?): Outcome<Boolean> {
        if (target == null) {
            return Outcome.Success(false)
        }

        return audio.open().flatMap { content -> content.use { copy(it, target) } }.map { true }
    }

    /** Through a file beside the [target], so that a full disk costs nobody the file that was there before. */
    private fun copy(content: AudioContent, target: Path): Outcome<Unit> {
        val beside = target.resolveSibling("${target.fileName}.${UUID.randomUUID()}.tmp")
        try {
            val copied = Files.newOutputStream(beside).use { write(content, it) }
            if (copied is Outcome.Success) {
                Files.move(beside, target, StandardCopyOption.REPLACE_EXISTING)
            }
            return copied
        } catch (e: IOException) {
            log.error("Cannot write $target", e)
            return Outcome.Failure(FileProblem.NotSaved(target.fileName.toString(), e.detail), e)
        } finally {
            remove(beside)
        }
    }

    private fun write(content: AudioContent, output: OutputStream): Outcome<Unit> {
        val buffer = ByteArray(BUFFER_BYTES)
        var position = 0L
        while (true) {
            val length =
                when (val read = content.read(position, buffer, 0, buffer.size)) {
                    is Outcome.Failure -> return read
                    is Outcome.Success -> read.value
                }
            if (length == AudioContent.END) {
                return Outcome.Success(Unit)
            }

            output.write(buffer, 0, length)
            position += length
        }
    }

    /** What is left of a copy that failed; nothing after one that went well. */
    private fun remove(partial: Path) {
        try {
            Files.deleteIfExists(partial)
        } catch (e: IOException) {
            log.error("Cannot delete $partial", e)
        }
    }

    private companion object {
        const val BUFFER_BYTES = 64 * 1024
    }
}
