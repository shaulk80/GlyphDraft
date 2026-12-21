package com.glyphdraft.desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.awtTransferable
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.FileDropHost
import com.glyphdraft.ui.state.Source
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.InvalidDnDOperationException
import java.io.File
import java.io.IOException
import java.nio.file.Path
import kotlin.io.path.extension

internal const val ONE_FILE_MESSAGE = "Drop one file at a time."

/** Opens a file that was dragged from the file manager, with the same checks as a chosen one. */
@OptIn(ExperimentalComposeUiApi::class)
class DesktopFileDrop(
    private val images: DesktopImagePicker,
    private val audio: DesktopAudioPicker,
    private val log: FileLog,
) : FileDropHost {
    override fun carriesFiles(event: DragAndDropEvent): Boolean =
        event.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)

    override fun opener(event: DragAndDropEvent): suspend () -> Outcome<Source> {
        val files = filesIn(event.awtTransferable)
        return {
            when (files) {
                is Outcome.Failure -> files
                is Outcome.Success -> open(files.value)
            }
        }
    }

    internal fun filesIn(dropped: Transferable): Outcome<List<Path>> =
        try {
            val files = dropped.getTransferData(DataFlavor.javaFileListFlavor) as? List<*>
            Outcome.Success(files.orEmpty().filterIsInstance<File>().map { it.toPath() })
        } catch (e: UnsupportedFlavorException) {
            failed(e)
        } catch (e: IOException) {
            failed(e)
        } catch (e: InvalidDnDOperationException) {
            failed(e)
        }

    private fun failed(cause: Exception): Outcome.Failure {
        log.error("Cannot take the dropped file", cause)
        return Outcome.Failure("Cannot take the dropped file: ${cause.message}", cause)
    }

    /** The kind of input follows from the name of the file, as in the file dialogs. */
    internal suspend fun open(files: List<Path>): Outcome<Source> {
        val file = files.singleOrNull() ?: return Outcome.Failure(ONE_FILE_MESSAGE)
        return when (file.extension.lowercase()) {
            in DesktopImagePicker.IMAGE_EXTENSIONS -> images.open(file).map { Source.Image(it) }
            in DesktopAudioPicker.AUDIO_EXTENSIONS -> audio.open(file).map { Source.Audio(it) }
            else -> Outcome.Failure(unknownKindMessage(file))
        }
    }
}

internal fun unknownKindMessage(file: Path): String {
    val images = DesktopImagePicker.IMAGE_EXTENSIONS.joinToString()
    val audio = DesktopAudioPicker.AUDIO_EXTENSIONS.joinToString()
    return "Cannot open ${file.fileName}. GlyphDraft takes images ($images) and audio ($audio)."
}
