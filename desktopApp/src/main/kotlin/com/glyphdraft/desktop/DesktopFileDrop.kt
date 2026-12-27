package com.glyphdraft.desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.awtTransferable
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.FileDropHost
import com.glyphdraft.ui.batch.ChosenFiles
import com.glyphdraft.ui.state.Source
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.dnd.InvalidDnDOperationException
import java.io.File
import java.io.IOException
import java.nio.file.Path

/** Takes files that were dragged from the file manager, with the same checks as chosen ones. */
@OptIn(ExperimentalComposeUiApi::class)
class DesktopFileDrop(
    private val sources: DesktopSources,
    private val batch: DesktopBatchFiles,
    private val log: FileLog,
) : FileDropHost {
    override fun carriesFiles(event: DragAndDropEvent): Boolean =
        event.awtTransferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor)

    override fun carriesSeveral(event: DragAndDropEvent): Boolean = isSeveral(filesIn(event.awtTransferable))

    internal fun isSeveral(files: Outcome<List<Path>>): Boolean = files is Outcome.Success && files.value.size > 1

    override fun opener(event: DragAndDropEvent): suspend () -> Outcome<Source> {
        val files = filesIn(event.awtTransferable)
        return {
            when (files) {
                is Outcome.Failure -> files
                is Outcome.Success -> open(files.value)
            }
        }
    }

    override fun batchFiles(event: DragAndDropEvent): suspend () -> Outcome<ChosenFiles> {
        val files = filesIn(event.awtTransferable)
        return {
            when (files) {
                is Outcome.Failure -> files
                is Outcome.Success -> Outcome.Success(batch.from(files.value))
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
        return Outcome.Failure(FileProblem.DropFailed(cause.detail), cause)
    }

    internal suspend fun open(files: List<Path>): Outcome<Source> {
        val file = files.singleOrNull() ?: return Outcome.Failure(FileProblem.NotOneDropped)
        val kind = sources.kindOf(file) ?: return Outcome.Failure(unknownKind(file))
        return sources.open(file, kind)
    }
}

private fun unknownKind(file: Path): FileProblem =
    FileProblem.UnknownKind(
        file.fileName.toString(),
        images = DesktopImagePicker.IMAGE_EXTENSIONS.toList(),
        audio = DesktopAudioPicker.AUDIO_EXTENSIONS.toList(),
    )
