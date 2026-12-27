package com.glyphdraft.ui.studio

import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import com.glyphdraft.ui.FileDropHost
import com.glyphdraft.ui.state.AppController

/**
 * The whole window takes files: the studio one while it can be opened, and the batch any number while its list can be
 * changed. Several files dropped on the studio go to the batch, too. The pane that they go to shows it.
 */
internal class FileDropTarget(
    private val host: FileDropHost,
    private val controller: AppController,
    private val view: StudioView,
) : DragAndDropTarget {
    fun accepts(event: DragAndDropEvent): Boolean = canTake() && host.carriesFiles(event)

    private fun canTake(): Boolean {
        val batch = controller.batch
        return if (batch != null && controller.state.value.showsBatch) {
            batch.view.value.canChange(batch.state.value)
        } else {
            controller.state.value.canOpenFile
        }
    }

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
        val batch = controller.batch
        if (batch != null && (controller.state.value.showsBatch || host.carriesSeveral(event))) {
            batch.takeFiles(host.batchFiles(event))
        } else {
            controller.takeFile(host.opener(event))
        }
        return true
    }
}
