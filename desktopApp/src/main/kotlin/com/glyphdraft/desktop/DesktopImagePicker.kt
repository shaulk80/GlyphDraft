package com.glyphdraft.desktop

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.dialog_open_image
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

/** Lets the user choose an image file and reads it into memory. The dialog and the read run on [dispatcher]. */
class DesktopImagePicker(
    private val chooser: FileChooser,
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> =
        withContext(dispatcher) {
            when (val chosen = chooser.chooseToOpen(getString(Res.string.dialog_open_image), IMAGE_EXTENSIONS)) {
                is Outcome.Failure -> chosen
                is Outcome.Success -> readIfChosen(chosen.value)
            }
        }

    private fun readIfChosen(path: Path?): Outcome<ImageInput?> {
        if (path == null) {
            return Outcome.Success(null)
        }

        return read(path)
    }

    /** Reads the image at [path] without asking for one. */
    suspend fun open(path: Path): Outcome<ImageInput> = withContext(dispatcher) { read(path) }

    private fun read(path: Path): Outcome<ImageInput> {
        try {
            val size = Files.size(path)
            if (size > ImageInput.MAX_BYTES) {
                return Outcome.Failure(FileProblem.TooLarge(path.fileName.toString(), size))
            }

            return Outcome.Success(ImageInput(path.fileName.toString(), Files.readAllBytes(path)))
        } catch (e: IOException) {
            log.error("Cannot read image $path", e)
            return Outcome.Failure(FileProblem.Unreadable(path.fileName.toString(), e.detail), e)
        }
    }

    companion object {
        val IMAGE_EXTENSIONS = setOf("png", "jpg", "jpeg", "bmp", "gif", "webp", "tif", "tiff")
    }
}
