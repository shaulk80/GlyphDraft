package com.glyphdraft.ui.studio

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTransferAction
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.DROP_HINT
import com.glyphdraft.ui.FileDropHost
import com.glyphdraft.ui.OPEN_IMAGE_HINT
import com.glyphdraft.ui.batch.ChosenFiles
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.waitForText
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class DropsTalk(private val files: Boolean = true) : FileDropHost {
    override fun carriesFiles(event: DragAndDropEvent): Boolean = files

    override fun opener(event: DragAndDropEvent): suspend () -> Outcome<Source> =
        { Outcome.Success(Source.Audio(AudioInput("talk.wav", 1024L * 1024L) { error("not opened here") })) }

    override fun batchFiles(event: DragAndDropEvent): suspend () -> Outcome<ChosenFiles> = { error("not taken here") }
}

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
internal class FileDropTargetTest : StudioTest() {
    private val event = DragAndDropEvent(DragAndDropTransferAction.Copy, null, Offset.Zero)
    private val view = StudioView()

    @Test
    fun aDraggedFileShowsWhereItGoesAndIsOpenedWhenItIsDropped() =
        runComposeUiTest {
            val controller = controller()
            val target = FileDropTarget(DropsTalk(), controller, view)
            setContent {
                val state by controller.state.collectAsState()
                StudioWindow(state, controller, "1.2.3", view, fileDrop = null, onExit = {})
            }

            assertTrue(target.accepts(event))
            target.onEntered(event)
            waitForText(DROP_HINT)
            target.onExited(event)
            waitForText(OPEN_IMAGE_HINT)

            target.onEntered(event)
            target.onDrop(event)
            waitForText("talk.wav (1.0 MB)")
            onNodeWithText(DROP_HINT).assertDoesNotExist()
        }

    @Test
    fun onlyFilesAreTakenAndOnlyWhereOneCanBeOpened() {
        val controller = controller()

        assertFalse(FileDropTarget(DropsTalk(files = false), controller, view).accepts(event))
        controller.openSettings()
        assertFalse(FileDropTarget(DropsTalk(), controller, view).accepts(event))
    }
}
