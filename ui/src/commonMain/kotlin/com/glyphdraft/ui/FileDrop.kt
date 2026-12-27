package com.glyphdraft.ui

import androidx.compose.ui.draganddrop.DragAndDropEvent
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.batch.ChosenFiles
import com.glyphdraft.ui.state.Source

/** What the host knows of files that are dragged over the window. */
interface FileDropHost {
    /** True when files are dragged, not a text or something else. */
    fun carriesFiles(event: DragAndDropEvent): Boolean

    /** True when more than one file was dropped. */
    fun carriesSeveral(event: DragAndDropEvent): Boolean

    /** Takes the files out of the drop, which holds them only now, and returns how to open the one the studio works on. */
    fun opener(event: DragAndDropEvent): suspend () -> Outcome<Source>

    /** The same for the batch, which takes any number of files and opens none of them yet. */
    fun batchFiles(event: DragAndDropEvent): suspend () -> Outcome<ChosenFiles>
}
