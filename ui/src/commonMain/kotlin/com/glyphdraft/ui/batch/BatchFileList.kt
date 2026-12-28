package com.glyphdraft.ui.batch

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.Tip
import com.glyphdraft.ui.VerticalScrollIndicator
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.batch_add
import com.glyphdraft.ui.resources.batch_down
import com.glyphdraft.ui.resources.batch_empty_hint
import com.glyphdraft.ui.resources.batch_empty_list
import com.glyphdraft.ui.resources.batch_empty_note
import com.glyphdraft.ui.resources.batch_files_title
import com.glyphdraft.ui.resources.batch_move_down
import com.glyphdraft.ui.resources.batch_move_filtered
import com.glyphdraft.ui.resources.batch_move_up
import com.glyphdraft.ui.resources.batch_remove
import com.glyphdraft.ui.resources.batch_select_all
import com.glyphdraft.ui.resources.batch_selected
import com.glyphdraft.ui.resources.batch_sort
import com.glyphdraft.ui.resources.batch_take_off
import com.glyphdraft.ui.resources.batch_up
import com.glyphdraft.ui.studio.Pane
import com.glyphdraft.ui.studio.PaneShape
import com.glyphdraft.ui.studio.SmallText
import com.glyphdraft.ui.studio.Tag
import com.glyphdraft.ui.studio.TagTone
import org.jetbrains.compose.resources.stringResource

/** Kept free beside the rows, so that a scrollbar does not lie on their buttons. */
private val ScrollbarWidth = 10.dp

/** The files with their states. [notes] stand between the head and the list; [filesAreOver] while files are dragged over it. */
@Composable
internal fun FilesPane(
    shown: ShownBatch,
    batch: BatchController,
    filesAreOver: Boolean,
    modifier: Modifier,
    notes: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = PaneShape,
        border = if (filesAreOver) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier,
    ) {
        Pane(Modifier) {
            FilesHead(shown, batch)
            notes()
            if (shown.list.entries.isEmpty()) {
                EmptyList(Modifier.weight(1f))
            } else {
                FileRows(shown, batch, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EmptyList(modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Text(stringResource(Res.string.batch_empty_hint), textAlign = TextAlign.Center)
        SmallText(stringResource(Res.string.batch_empty_note), textAlign = TextAlign.Center)
    }
}

/** While files are selected, the buttons for them take the place of "Empty the list". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilesHead(shown: ShownBatch, batch: BatchController) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (shown.list.entries.isNotEmpty()) {
                SelectAllBox(shown, batch)
            }
            Text(
                stringResource(Res.string.batch_files_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            CountTag(shown)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (shown.view.selection.size > 0) {
                SelectionButtons(shown, batch)
            } else if (shown.list.entries.isNotEmpty()) {
                SortButton(shown, batch.edits)
                TextAction(stringResource(Res.string.batch_empty_list), batch.edits::emptyList, shown.canChange, AppIcons.Clear)
            }
            OutlinedAction(stringResource(Res.string.batch_add), batch::chooseFiles, enabled = shown.canChange, icon = AppIcons.Open)
        }
    }
}

@Composable
private fun CountTag(shown: ShownBatch) {
    val selected = shown.view.selection.size
    val count = shown.list.entries.size
    if (selected > 0) {
        Tag(stringResource(Res.string.batch_selected, selected), TagTone.Good)
    } else if (count > 0) {
        Tag(count.toString())
    }
}

@Composable
private fun SelectAllBox(shown: ShownBatch, batch: BatchController) {
    val description = stringResource(Res.string.batch_select_all)
    Checkbox(
        checked = shown.view.shown(shown.list).all { it.id in shown.view.selection },
        onCheckedChange = { all -> if (all) batch.edits.selectAll() else batch.edits.selectNone() },
        enabled = shown.canChange,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

@Composable
private fun SelectionButtons(shown: ShownBatch, batch: BatchController) {
    val edits = batch.edits
    MoveTip(shown, stringResource(Res.string.batch_move_up)) {
        TextAction(stringResource(Res.string.batch_up), { edits.moveSelected(up = true) }, shown.canMove, AppIcons.Up)
    }
    MoveTip(shown, stringResource(Res.string.batch_move_down)) {
        TextAction(stringResource(Res.string.batch_down), { edits.moveSelected(up = false) }, shown.canMove, AppIcons.Down)
    }
    SortButton(shown, edits)
    TextAction(
        stringResource(Res.string.batch_remove),
        edits::removeSelected,
        shown.canChange,
        AppIcons.Stop,
        stringResource(Res.string.batch_take_off),
    )
}

/** Sorts the whole list, also while some of its files are selected. */
@Composable
private fun SortButton(shown: ShownBatch, edits: BatchEdits) {
    val several = shown.list.entries.size > 1
    TextAction(stringResource(Res.string.batch_sort), edits::sortByName, enabled = shown.canChange && several)
}

/** Says what the button does, or why files cannot be moved now. */
@Composable
internal fun MoveTip(shown: ShownBatch, text: String, button: @Composable () -> Unit) {
    val filtered = shown.view.filterOf(shown.list) != null
    Tip(if (filtered) stringResource(Res.string.batch_move_filtered) else text, button)
}

@Composable
private fun FileRows(shown: ShownBatch, batch: BatchController, modifier: Modifier) {
    val listState = rememberLazyListState()
    val drag = remember(listState) { FileDrag(listState) }
    val entries = shown.view.shown(shown.list)
    val places = shown.list.entries.withIndex().associate { (index, entry) -> entry.id to index }
    ScrollToRunning(entries, listState)
    ScrollAtEdge(drag, listState)
    Box(modifier) {
        LazyColumn(Modifier.fillMaxSize().padding(end = ScrollbarWidth).movesFiles(drag, shown.canMove, batch.edits), listState) {
            itemsIndexed(entries, key = { _, entry -> entry.id }) { _, entry ->
                FileRow(entry, places.getValue(entry.id), shown, batch, drag)
            }
        }
        if (listState.canScrollForward || listState.canScrollBackward) {
            VerticalScrollIndicator(listState, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}

/** Keeps the file at work in sight. */
@Composable
private fun ScrollToRunning(entries: List<BatchEntry>, listState: LazyListState) {
    val running = entries.indexOfFirst { it.state == FileState.Running }
    LaunchedEffect(running) {
        val layout = listState.layoutInfo
        val inSight = layout.visibleItemsInfo.any { it.index == running && it.offset + it.size <= layout.viewportEndOffset }
        if (running >= 0 && !inSight) {
            listState.animateScrollToItem(running)
        }
    }
}

/** Goes on through a long list while a file is held at the upper or the lower end of it. */
@Composable
private fun ScrollAtEdge(drag: FileDrag, listState: LazyListState) {
    val step = drag.edgeStep
    LaunchedEffect(step) {
        while (step != 0f && listState.scrollBy(step) != 0f) {
            withFrameNanos { }
            drag.look()
        }
    }
}

/** On the list, not on its rows: a row that is scrolled out of sight would end the drag. */
private fun Modifier.movesFiles(drag: FileDrag, enabled: Boolean, edits: BatchEdits): Modifier =
    if (!enabled) {
        this
    } else {
        pointerInput(drag, edits) {
            detectDragGestures(
                onDragStart = { drag.start(it.y) },
                onDragEnd = { drag.end(edits::moveBeside) },
                onDragCancel = { drag.end { _, _, _ -> } },
            ) { change, _ ->
                change.consume()
                drag.moveTo(change.position.y)
            }
        }
    }
