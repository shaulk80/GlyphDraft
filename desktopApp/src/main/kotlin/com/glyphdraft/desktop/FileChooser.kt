package com.glyphdraft.desktop

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.core.map
import com.glyphdraft.engine.log.FileLog
import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitDialogException
import io.github.vinceglb.filekit.dialogs.FileKitDialogParent
import io.github.vinceglb.filekit.dialogs.FileKitDialogSettings
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.openDirectoryPicker
import io.github.vinceglb.filekit.dialogs.openFilePicker
import io.github.vinceglb.filekit.dialogs.openFileSaver
import java.awt.Window
import java.nio.file.Files
import java.nio.file.Path

/** The exception of FileKit for the answer 2 of the XDG portal; the class itself is internal to FileKit. */
private const val PORTAL_RESPONSE = "XdgPortalResponseException"

/**
 * True when the dialog of the XDG portal (Linux) ended without a choice and without "Cancel". The GTK portal before
 * its current version, so that of Ubuntu 24.04, answers so when the user closes the dialog by its X or with Esc.
 */
private fun Throwable?.isClosedPortalDialog(): Boolean = this != null && javaClass.simpleName == PORTAL_RESPONSE

/** Asks the user for files or a folder. Success with null means the user cancelled; failure means no dialog could be shown. */
interface FileChooser {
    suspend fun chooseToOpen(title: String, extensions: Set<String>): Outcome<Path?>

    suspend fun chooseSeveralToOpen(title: String, extensions: Set<String>): Outcome<List<Path>?>

    suspend fun chooseToSave(title: String, suggestedName: String): Outcome<Path?>

    /** The dialog starts in [current], when that folder is there. */
    suspend fun chooseFolder(title: String, current: Path?): Outcome<Path?>
}

/**
 * The operating system's own dialogs through FileKit (Windows common dialog, XDG portal on Linux with an AWT fallback).
 * The dialogs are parented to [parent] and start in the folder of the file chosen before, which [lastFolder] keeps across
 * runs. A folder chosen for results is not kept there: the next files are hardly in it.
 */
class FileKitFileChooser(
    private val parent: Window?,
    private val lastFolder: LastFolder,
    private val log: FileLog,
) : FileChooser {
    override suspend fun chooseToOpen(title: String, extensions: Set<String>): Outcome<Path?> =
        show {
            FileKit.openFilePicker(
                type = FileKitType.File(extensions),
                directory = startFolder(),
                dialogSettings = settings(title),
            )
        }.map(::remembered)

    override suspend fun chooseSeveralToOpen(title: String, extensions: Set<String>): Outcome<List<Path>?> =
        show {
            FileKit.openFilePicker(
                type = FileKitType.File(extensions),
                mode = FileKitMode.Multiple(),
                directory = startFolder(),
                dialogSettings = settings(title),
            )
        }.map { chosen ->
            remembered(chosen?.firstOrNull())
            chosen?.map(::pathOf)
        }

    override suspend fun chooseToSave(title: String, suggestedName: String): Outcome<Path?> =
        show {
            FileKit.openFileSaver(
                suggestedName = suggestedName.substringBeforeLast('.'),
                defaultExtension = suggestedName.substringAfterLast('.', "txt"),
                directory = startFolder(),
                dialogSettings = settings(title),
            )
        }.map(::remembered)

    override suspend fun chooseFolder(title: String, current: Path?): Outcome<Path?> =
        show {
            FileKit.openDirectoryPicker(
                directory = current?.takeIf { Files.isDirectory(it) }?.let { PlatformFile(it.toFile()) } ?: startFolder(),
                dialogSettings = settings(title),
            )
        }.map { it?.let(::pathOf) }

    internal suspend fun <T : Any> show(dialog: suspend () -> T?): Outcome<T?> {
        try {
            return Outcome.Success(dialog())
        } catch (e: FileKitDialogException) {
            if (e.cause.isClosedPortalDialog()) {
                log.info("The file dialog was closed without a choice: ${e.cause?.message}")
                return Outcome.Success(null)
            }

            log.error("Cannot open the file dialog", e)
            return Outcome.Failure(FileProblem.DialogFailed(e.detail), e)
        }
    }

    /** The path of the [chosen] file, whose folder is where the next dialog starts. */
    private fun remembered(chosen: PlatformFile?): Path? {
        val path = chosen?.let(::pathOf)
        val folder = path?.parent
        if (folder != null) {
            lastFolder.save(folder)
        }

        return path
    }

    private fun pathOf(chosen: PlatformFile): Path = chosen.file.toPath()

    private fun startFolder(): PlatformFile? = lastFolder.load()?.let { PlatformFile(it.toFile()) }

    private fun settings(title: String): FileKitDialogSettings =
        if (parent == null) {
            FileKitDialogSettings(title = title)
        } else {
            FileKitDialogSettings(title = title, parent = FileKitDialogParent.awt(parent))
        }
}
