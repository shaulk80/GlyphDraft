package com.glyphdraft.ui.batch

import com.glyphdraft.core.Outcome

/** Where the texts of the batch go, as the user chose it: a [folder] of the system, by its full path. */
data class ResultPlace(
    val folder: String,
    /** The name of the one file that joins all texts, as the user typed it; null for a file of its own for each input. */
    val joinedName: String? = null,
)

/** The files in [folder] that hold a result: the [text] and its [translation], by their names. */
data class SavedFiles(
    val folder: String,
    val text: String,
    /** Null as long as there is no translation. */
    val translation: String? = null,
    /** True when the files hold the texts of the whole list, not of one input. */
    val joined: Boolean = false,
) {
    val names: List<String> get() = listOfNotNull(text, translation)
}

/** Writes the texts of the batch into the folder that the user chose. */
interface BatchResults {
    /**
     * Saves what became of [entry] to [place]; [all] is the whole list in its order, with [entry] in it, for a file that
     * joins the texts. Called when the text is there, again when the translation is, and for a file that failed, which only
     * a joined file mentions.
     *
     * Success with the files that hold the result now (null when nothing was written). They come back in
     * [BatchEntry.saved] with the next call, so that a result goes on in its own files and never into those of another.
     * A failure pauses the run, and the same is saved again when it goes on, maybe to another place.
     */
    suspend fun save(entry: BatchEntry, all: List<BatchEntry>, place: ResultPlace): Outcome<SavedFiles?>
}
