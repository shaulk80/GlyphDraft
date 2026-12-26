package com.glyphdraft.desktop

import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.batch.SavedFiles
import java.io.IOException
import java.nio.file.AccessDeniedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.InvalidPathException
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.UUID

/** What is to be written: a text, and its translation as soon as there is one. */
internal data class ResultTexts(
    val text: String,
    /** Null as long as there is none. */
    val translation: String?,
    /** The language of the translation, also of one that is still to come: its name must be free, too. */
    val target: Language?,
)

/**
 * The folder that the user chose for the results. A file that is in it already is never written over, unless it is one of
 * the batch's own; a new one gets a number then, and a text and its translation the same (decision 0070). Calls block.
 */
internal class ResultFolder(private val folder: Path, private val log: FileLog) {
    /**
     * Goes on in the files [own], which hold an earlier state of the same result, or makes new ones by the name [base].
     * With [joined] the texts in the files are replaced; else what is in a file is final and only a missing one is added.
     */
    fun write(texts: ResultTexts, own: SavedFiles?, base: String, joined: Boolean): Outcome<SavedFiles> {
        try {
            val continued = own?.let { goOnIn(it, texts) }
            return Outcome.Success(continued ?: createNew(texts, base, joined))
        } catch (e: IOException) {
            return failed(e, own?.text ?: (base + TEXT_SUFFIX))
        } catch (e: InvalidPathException) {
            // On Linux when the language of the system has no such letters.
            return failed(e, base + TEXT_SUFFIX)
        }
    }

    private fun failed(cause: Exception, name: String): Outcome.Failure {
        log.error("Cannot write the result $name to $folder", cause)
        return Outcome.Failure(problemOf(cause, name), cause)
    }

    private fun problemOf(cause: Exception, name: String): FileProblem =
        when {
            cause is AccessDeniedException || cause is NoSuchFileException -> FileProblem.FolderNotWritable(folder.toString())
            else -> FileProblem.NotSaved(name, cause.detail)
        }

    /** Null when somebody else took the name of the translation meanwhile. The result then gets new files altogether. */
    private fun goOnIn(own: SavedFiles, texts: ResultTexts): SavedFiles? {
        val name = texts.target?.let { translationName(own.text, it) }
        val translation = texts.translation
        if (own.joined) {
            replace(own.text, texts.text)
        }
        if (name == null || translation == null) {
            return own
        }

        if (name != own.translation) {
            return own.copy(translation = name).takeIf { create(name, translation) }
        }

        if (own.joined) {
            replace(name, translation)
        }

        return own
    }

    private fun createNew(texts: ResultTexts, base: String, joined: Boolean): SavedFiles =
        numbered(base).firstNotNullOf { createPair(texts, it + TEXT_SUFFIX, joined) }

    /** Null when one of the two names is taken; then nothing is left behind. */
    private fun createPair(texts: ResultTexts, name: String, joined: Boolean): SavedFiles? {
        val translationName = texts.target?.let { translationName(name, it) }
        if (translationName != null && Files.exists(folder.resolve(translationName), LinkOption.NOFOLLOW_LINKS)) {
            return null
        }

        if (!create(name, texts.text)) {
            return null
        }

        if (translationName == null || texts.translation == null) {
            return SavedFiles(folder.toString(), name, joined = joined)
        }

        var complete = false
        try {
            complete = create(translationName, texts.translation)
        } finally {
            if (!complete) {
                remove(folder.resolve(name))
            }
        }

        return SavedFiles(folder.toString(), name, translationName, joined).takeIf { complete }
    }

    /** False when there is a file of this name already. A file that cannot be written to its end is removed again. */
    private fun create(name: String, text: String): Boolean {
        val file = folder.resolve(name)
        try {
            Files.createFile(file)
        } catch (e: FileAlreadyExistsException) {
            log.info("There is a file ${e.file} already")
            return false
        }

        writeOrRemove(file, text)
        return true
    }

    /** Written beside the old file first, so that a full disk does not cost what was saved before. */
    private fun replace(name: String, text: String) {
        val temporary = folder.resolve("$name.${UUID.randomUUID()}.tmp")
        Files.createFile(temporary)
        writeOrRemove(temporary, text)
        try {
            Files.move(temporary, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            remove(temporary)
            throw e
        }
    }

    private fun writeOrRemove(file: Path, text: String) {
        try {
            Files.write(file, text.toByteArray())
        } catch (e: IOException) {
            remove(file)
            throw e
        }
    }

    private fun remove(file: Path) {
        try {
            Files.deleteIfExists(file)
        } catch (e: IOException) {
            log.error("Cannot remove the unfinished $file", e)
        }
    }
}
