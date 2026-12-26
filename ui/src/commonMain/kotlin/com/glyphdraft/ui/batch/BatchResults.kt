package com.glyphdraft.ui.batch

import com.glyphdraft.core.Outcome

/** Writes the texts of the batch into the folder that the user chose. */
interface BatchResults {
    /**
     * Saves what became of [entry]; [all] is the whole list in its order, with [entry] in it, for a file that joins the
     * texts. Called when the text is there, again when the translation is, and for a file that failed, which only a
     * joined file mentions.
     *
     * Success with the files that hold the result now (none when nothing was written). They come back in
     * [BatchEntry.saved] with the next call, so that a result goes on in its own files and never into those of another.
     * A failure pauses the run, and the same is saved again when it goes on.
     */
    suspend fun save(entry: BatchEntry, all: List<BatchEntry>): Outcome<List<String>>
}
