package com.glyphdraft.engine.models

import com.glyphdraft.core.Outcome
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

/**
 * Removes the model files of earlier versions from the models folder, so that a replaced model does not stay on disk
 * for good. Only the files named in [paths] (relative to [modelsDirectory]) are deleted, and the folder of each when
 * nothing else is left in it.
 */
class RetiredModelFiles(
    private val modelsDirectory: Path,
    private val paths: List<String>,
) {
    /** The paths that were deleted now. A file that cannot be deleted does not stop the others and makes a failure. */
    fun remove(): Outcome<List<String>> {
        val removed = ArrayList<String>()
        val problems = ArrayList<IOException>()
        for (path in paths) {
            try {
                if (Files.deleteIfExists(modelsDirectory.resolve(path))) {
                    removed.add(path)
                }
            } catch (e: IOException) {
                problems.add(e)
            }
        }

        for (folder in paths.mapNotNull { modelsDirectory.resolve(it).parent }.distinct()) {
            try {
                deleteIfEmpty(folder)
            } catch (e: IOException) {
                problems.add(e)
            }
        }

        val first = problems.firstOrNull() ?: return Outcome.Success(removed)

        return Outcome.Failure("Old model files could not be removed: ${problems.joinToString { it.toString() }}", first)
    }

    private fun deleteIfEmpty(folder: Path) {
        if (Files.isDirectory(folder) && Files.newDirectoryStream(folder).use { !it.iterator().hasNext() }) {
            Files.delete(folder)
        }
    }
}
