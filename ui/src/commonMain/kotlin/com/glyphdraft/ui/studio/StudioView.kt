package com.glyphdraft.ui.studio

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.glyphdraft.core.PageText
import com.glyphdraft.ui.FieldTarget
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.state.ReadText

/** What the studio screen looks like right now, apart from the work on it. It outlives a visit to Settings. */
internal class StudioView(
    val preview: PreviewState = PreviewState(decoder = null),
    val sound: SoundState = SoundState(player = null),
) {
    /** The left column (source and options) of the window, the source of that column, the text of the right one. */
    val leftShare = SplitShare(0.36f, least = 0.26f)
    val sourceShare = SplitShare(0.6f, least = 0.25f)
    val textShare = SplitShare(0.52f, least = 0.25f)

    val menuBar = MenuBarState()
    val fields = FieldTarget()

    /** True while the list of the key shortcuts is open. */
    var showsShortcuts by mutableStateOf(false)

    /** True while a file that can be opened is dragged over the window. */
    var fileIsOver by mutableStateOf(false)

    /** The page whose lines show in place of the text; another page starts with its text again. */
    private var linesOf: PageText? by mutableStateOf(null)

    fun showsLines(read: ReadText?): Boolean = read != null && read.hasPageLines && linesOf == read.shown

    fun switchLines(read: ReadText) {
        linesOf = if (showsLines(read)) null else read.shown
    }
}
