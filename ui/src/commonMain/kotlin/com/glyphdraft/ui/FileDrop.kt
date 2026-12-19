package com.glyphdraft.ui

import androidx.compose.ui.draganddrop.DragAndDropEvent
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.state.Source

/** What the host knows of files that are dragged over the window. */
interface FileDropHost {
    /** True when files are dragged, not a text or something else. */
    fun carriesFiles(event: DragAndDropEvent): Boolean

    /** Takes the files out of the drop, which holds them only now, and returns how to open them. */
    fun opener(event: DragAndDropEvent): suspend () -> Outcome<Source>
}
