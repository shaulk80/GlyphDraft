package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.ui.batch.BatchEntry
import com.glyphdraft.ui.batch.BatchResults
import com.glyphdraft.ui.batch.ResultPlace
import com.glyphdraft.ui.batch.SavedFiles
import java.nio.file.Path
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes the results as text files in UTF-8: one for each input, or one that joins them all, and the same for the
 * translations. It keeps nothing itself; which files are its own the list tells ([BatchEntry.saved]). A result goes on in
 * its files only in the folder it was begun in: after a change of the folder it is written there anew, and complete.
 */
class DesktopBatchResults(
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : BatchResults {
    override suspend fun save(entry: BatchEntry, all: List<BatchEntry>, place: ResultPlace): Outcome<SavedFiles?> =
        withContext(dispatcher) {
            val folder = ResultFolder(Path.of(place.folder), log)
            val joinedName = place.joinedName
            if (joinedName == null) {
                saveSeparate(entry, folder, place)
            } else {
                saveJoined(entry, all, folder, place, joinedName)
            }
        }

    private fun saveSeparate(entry: BatchEntry, folder: ResultFolder, place: ResultPlace): Outcome<SavedFiles?> {
        val text = entry.text ?: return Outcome.Success(entry.saved)
        val own = entry.saved?.takeIf { it.isIn(place) }
        val target = entry.target.takeIf { it != text.result.language }
        return folder.write(ResultTexts(text.working, entry.translation?.text, target), own, baseNameFor(entry.file.name), joined = false)
    }

    /** Every file of the list that was worked on names the joined files as its own, so any of them tells which they are. */
    private suspend fun saveJoined(
        entry: BatchEntry,
        all: List<BatchEntry>,
        folder: ResultFolder,
        place: ResultPlace,
        name: String,
    ): Outcome<SavedFiles?> {
        val own = all.mapNotNull { it.saved }.firstOrNull { it.isIn(place) }
        return folder.write(joinedTexts(all, entry.target), own, joinedBaseName(name), joined = true)
    }

    private fun SavedFiles.isIn(place: ResultPlace): Boolean = folder == place.folder && joined == (place.joinedName != null)
}
