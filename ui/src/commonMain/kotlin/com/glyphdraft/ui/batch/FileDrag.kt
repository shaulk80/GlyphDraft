package com.glyphdraft.ui.batch

import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** So near to the end of the list, in pixels, it scrolls on by [EDGE_STEP] in each frame. */
private const val EDGE = 28f
private const val EDGE_STEP = 9f

/** Where files are dropped: before the file [id], or [after] it. */
internal data class DropPlace(val id: String, val after: Boolean)

/** A file that is dragged through the list, by the place of the pointer in it. The keys of the list are the ids of the files. */
internal class FileDrag(private val list: LazyListState) {
    /** The file that the drag began at; null while none is dragged. */
    var dragged: String? by mutableStateOf(null)
        private set

    /** Null while the pointer is over the dragged file itself. */
    var place: DropPlace? by mutableStateOf(null)
        private set

    /** How far the list scrolls in a frame while the pointer is at one of its ends; 0 elsewhere. */
    var edgeStep: Float by mutableStateOf(0f)
        private set

    private var pointer = 0f

    fun start(y: Float) {
        pointer = y
        dragged = rowAt(y)?.key as? String
    }

    fun moveTo(y: Float) {
        if (dragged == null) {
            return
        }

        pointer = y
        look()
        edgeStep =
            when {
                y < EDGE -> -EDGE_STEP
                y > list.layoutInfo.viewportEndOffset - EDGE -> EDGE_STEP
                else -> 0f
            }
    }

    /** Finds the place under the pointer; the list may have moved under it. */
    fun look() {
        val row = rowAt(pointer)
        val id = row?.key as? String
        place = if (row == null || id == null || id == dragged) null else DropPlace(id, after = pointer > row.offset + row.size / 2f)
    }

    /** Gives the dragged file and its place to [drop], if there is one, and forgets them. */
    fun end(drop: (id: String, target: String, after: Boolean) -> Unit) {
        val id = dragged
        val target = place
        dragged = null
        place = null
        edgeStep = 0f
        if (id != null && target != null) {
            drop(id, target.id, target.after)
        }
    }

    /** Below the last row it is the last one that counts, above the first the first. */
    private fun rowAt(y: Float): LazyListItemInfo? {
        val rows = list.layoutInfo.visibleItemsInfo
        return rows.firstOrNull { y < it.offset + it.size } ?: rows.lastOrNull()
    }
}
