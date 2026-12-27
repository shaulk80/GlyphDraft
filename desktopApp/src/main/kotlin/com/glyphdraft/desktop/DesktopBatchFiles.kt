package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.batch.BatchFile
import com.glyphdraft.ui.batch.BatchFilePicker
import com.glyphdraft.ui.batch.ChosenFiles
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.dialog_choose_result_folder
import com.glyphdraft.ui.resources.dialog_open_batch_files
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString

/** The files of the batch, from the dialog of the system or from a drop. None of them is opened here. */
class DesktopBatchFiles(
    private val chooser: FileChooser,
    private val sources: DesktopSources,
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val folders: FolderOpener = FolderOpener(log),
) : BatchFilePicker {
    override suspend fun chooseFiles(): Outcome<ChosenFiles?> =
        withContext(dispatcher) {
            chooser.chooseSeveralToOpen(getString(Res.string.dialog_open_batch_files), DesktopSources.EXTENSIONS).map { chosen -> chosen?.let(::sort) }
        }

    override suspend fun chooseFolder(current: String?): Outcome<String?> =
        withContext(dispatcher) {
            chooser.chooseFolder(getString(Res.string.dialog_choose_result_folder), current?.let(Path::of)).map { it?.toString() }
        }

    override suspend fun openFolder(folder: String): Outcome<Unit> = withContext(dispatcher) { folders.open(Path.of(folder)) }

    /** Tells the images and audio files among [paths] from what the batch does not take, such as folders. */
    suspend fun from(paths: List<Path>): ChosenFiles = withContext(dispatcher) { sort(paths) }

    private fun sort(paths: List<Path>): ChosenFiles {
        val files = ArrayList<BatchFile>()
        val leftOut = ArrayList<String>()
        for (path in paths) {
            val file = batchFileAt(path)
            if (file == null) {
                leftOut += nameOf(path)
            } else {
                files += file
            }
        }

        return ChosenFiles(files, leftOut)
    }

    private fun batchFileAt(path: Path): BatchFile? {
        val kind = sources.kindOf(path)
        if (kind == null || Files.isDirectory(path)) {
            return null
        }

        return BatchFile(idOf(path), nameOf(path), kind, sizeOf(path)) { sources.open(path, kind) }
    }

    private fun sizeOf(path: Path): Long? =
        try {
            Files.size(path)
        } catch (e: IOException) {
            log.error("Cannot see the size of $path", e)
            null
        }

    /** The path as the disk writes it, so that a file that is chosen twice is one file, whatever the capitals. */
    private fun idOf(path: Path): String =
        try {
            path.toRealPath(LinkOption.NOFOLLOW_LINKS).toString()
        } catch (e: IOException) {
            // It stays in the list; opening it at its turn says what is wrong with it.
            log.error("Cannot look at $path", e)
            path.toAbsolutePath().normalize().toString()
        }
}

/** The root of a drive has no name of its own. */
private fun nameOf(path: Path): String = (path.fileName ?: path).toString()
