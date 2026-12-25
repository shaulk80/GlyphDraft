package com.glyphdraft.desktop

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.speech.fileAudioInput
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.dialog_open_audio
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

/** Lets the user choose an audio file; it is not read here, the engine does that piece by piece. Runs on [dispatcher]. */
class DesktopAudioPicker(
    private val chooser: FileChooser,
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> =
        withContext(dispatcher) {
            chooser.chooseToOpen(getString(Res.string.dialog_open_audio), AUDIO_EXTENSIONS).flatMap(::inputOf)
        }

    /** The audio at [path], without asking for one. */
    suspend fun open(path: Path): Outcome<AudioInput> = withContext(dispatcher) { inputAt(path) }

    private fun inputOf(path: Path?): Outcome<AudioInput?> {
        if (path == null) {
            return Outcome.Success(null)
        }

        return inputAt(path)
    }

    private fun inputAt(path: Path): Outcome<AudioInput> {
        if (!Files.isRegularFile(path)) {
            log.info("Not a file: $path")
            return Outcome.Failure(FileProblem.Missing(path.fileName.toString()))
        }

        return Outcome.Success(fileAudioInput(path.toFile()))
    }

    companion object {
        /** What the desktop decoder reads (decision 0034). */
        val AUDIO_EXTENSIONS = setOf("wav", "mp3")
    }
}
