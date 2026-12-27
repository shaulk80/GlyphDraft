package com.glyphdraft.ui.batch

import com.glyphdraft.core.Outcome

/** What the user chose or dropped for the batch: the [files] it can take and the names of the others, which it cannot. */
data class ChosenFiles(val files: List<BatchFile>, val leftOut: List<String>)

/** Asks for the files and the result folder of the batch in the dialogs of the system, and shows that folder. */
interface BatchFilePicker {
    /** Success with null means the user cancelled. */
    suspend fun chooseFiles(): Outcome<ChosenFiles?>

    /** The dialog starts in the folder [current], the one chosen before. Success with null means the user cancelled. */
    suspend fun chooseFolder(current: String?): Outcome<String?>

    /** Shows what is in [folder], in the file manager of the system. */
    suspend fun openFolder(folder: String): Outcome<Unit>
}

/** What the app needs to offer the batch: the [files] to work on, and where the [results] go. */
class BatchHost(val files: BatchFilePicker, val results: BatchResults)
