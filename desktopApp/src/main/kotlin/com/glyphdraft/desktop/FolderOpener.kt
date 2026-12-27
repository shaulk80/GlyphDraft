package com.glyphdraft.desktop

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.engine.log.FileLog
import java.awt.Desktop
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/** Shows a folder in the file manager of the system. Calls block. */
class FolderOpener(private val log: FileLog) {
    fun open(folder: Path): Outcome<Unit> {
        if (!Files.isDirectory(folder)) {
            return failed(folder, IOException("there is no such folder"))
        }

        try {
            show(folder)
            return Outcome.Success(Unit)
        } catch (e: IOException) {
            return failed(folder, e)
        } catch (e: IllegalArgumentException) {
            // The folder went away meanwhile.
            return failed(folder, e)
        }
    }

    /** Java knows the file managers of some Linux desktops only; `xdg-open` is there on nearly all. */
    private fun show(folder: Path) {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Desktop.getDesktop().open(folder.toFile())
        } else {
            ProcessBuilder("xdg-open", folder.toString()).start()
        }
    }

    private fun failed(folder: Path, cause: Exception): Outcome.Failure {
        log.error("Cannot open the folder $folder", cause)
        return Outcome.Failure(FileProblem.FolderNotOpened(folder.toString(), cause.detail), cause)
    }
}
