package com.glyphdraft.ui.studio

import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import com.glyphdraft.ui.FileDropHost
import com.glyphdraft.ui.state.AppController

/** The whole window takes a file while one can be opened; the source pane shows where it goes. */
internal class FileDropTarget(
    private val host: FileDropHost,
    private val controller: AppController,
    private val view: StudioView,
) : DragAndDropTarget {
    fun accepts(event: DragAndDropEvent): Boolean = controller.state.value.canOpenFile && host.carriesFiles(event)

    override fun onEntered(event: DragAndDropEvent) {
        view.fileIsOver = true
    }

    override fun onExited(event: DragAndDropEvent) {
        view.fileIsOver = false
    }

    override fun onEnded(event: DragAndDropEvent) {
        view.fileIsOver = false
    }

    override fun onDrop(event: DragAndDropEvent): Boolean {
        view.fileIsOver = false
        controller.takeFile(host.opener(event))
        return true
    }
}
