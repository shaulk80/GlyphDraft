package com.glyphdraft.ui.batch

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.ProgressBar
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.Tip
import com.glyphdraft.ui.byFirstLetter
import com.glyphdraft.ui.isolated
import com.glyphdraft.ui.megabytes
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.batch_move_down_file
import com.glyphdraft.ui.resources.batch_move_up_file
import com.glyphdraft.ui.resources.batch_open
import com.glyphdraft.ui.resources.batch_open_file
import com.glyphdraft.ui.resources.batch_retry
import com.glyphdraft.ui.resources.batch_retry_file
import com.glyphdraft.ui.resources.batch_select_file
import com.glyphdraft.ui.resources.batch_take_off_file
import com.glyphdraft.ui.resources.reading_online
import com.glyphdraft.ui.resources.reading_text
import com.glyphdraft.ui.speechProgressLabel
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.studio.Tag
import com.glyphdraft.ui.translatingLine
import org.jetbrains.compose.resources.stringResource

private val RowMinHeight = 54.dp
private val NumberWidth = 30.dp
private val ToolSize = 32.dp
private val ToolIconSize = 18.dp
private const val DRAGGED_ALPHA = 0.5f
private const val NOTE_LINES = 4

/** Less than a tenth of a megabyte would show as none. */
private const val LEAST_SHOWN_BYTES = 1024L * 1024L / 10 + 1

/** One file of the list; [place] is its place in the whole list, also while a filter hides others. */
@Composable
internal fun FileRow(entry: BatchEntry, place: Int, shown: ShownBatch, batch: BatchController, drag: FileDrag) {
    val colors = MaterialTheme.colorScheme
    val isSelected = entry.id in shown.view.selection
    val moves = entry.id == drag.dragged || (isSelected && drag.dragged in shown.view.selection.ids)
    Column(Modifier.alpha(if (moves) DRAGGED_ALPHA else 1f)) {
        DropLine(drag.place == DropPlace(entry.id, after = false))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(if (isSelected) colors.secondaryContainer else Color.Transparent)
                    .semantics { selected = isSelected }
                    .takesClicks(shown.canChange) { adds, reaches -> batch.edits.click(entry.id, adds, reaches) }
                    .heightIn(min = RowMinHeight)
                    .padding(vertical = 4.dp),
        ) {
            PickBox(entry, isSelected, shown.canChange, batch.edits)
            Text(
                (place + 1).toString(),
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.width(NumberWidth),
            )
            val icon = if (entry.file.kind == InputKind.Audio) AppIcons.Audio else AppIcons.Image
            Icon(icon, contentDescription = null, tint = colors.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(
                    entry.file.name,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium.byFirstLetter,
                )
                Detail(entry, shown)
            }
            Tag(stringResource(labelOf(entry.state)), toneOf(entry.state))
            RowButtons(entry, place, shown, batch)
        }
        DropLine(drag.place == DropPlace(entry.id, after = true))
        HorizontalDivider()
    }
}

/** Where dragged files go. */
@Composable
private fun DropLine(shows: Boolean) {
    HorizontalDivider(thickness = 2.dp, color = if (shows) MaterialTheme.colorScheme.primary else Color.Transparent)
}

/** A click on the row that no button in it took, with what was held: Ctrl, Shift. */
@Composable
private fun Modifier.takesClicks(enabled: Boolean, onClick: (ctrl: Boolean, shift: Boolean) -> Unit): Modifier {
    val action by rememberUpdatedState(onClick)
    if (!enabled) {
        return this
    }

    return pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown()
            val held = currentEvent.keyboardModifiers
            if (waitForUpOrCancellation() != null) {
                action(held.isCtrlPressed, held.isShiftPressed)
            }
        }
    }
}

@Composable
private fun PickBox(entry: BatchEntry, checked: Boolean, enabled: Boolean, edits: BatchEdits) {
    val description = stringResource(Res.string.batch_select_file, isolated(entry.file.name))
    Checkbox(
        checked = checked,
        onCheckedChange = { edits.click(entry.id, adds = true) },
        enabled = enabled,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

/** Under the name: how far the work is, what there is to say about the result and where it is, or the size of the file. */
@Composable
private fun Detail(entry: BatchEntry, shown: ShownBatch) {
    if (entry.state == FileState.Running) {
        val progress = shown.list.progress.takeIf { entry.text == null }
        DetailText(workOn(entry, shown))
        ProgressBar(progress?.fraction)
        return
    }

    val waits = entry.state == FileState.Waiting
    val saved = entry.saved?.takeIf { !it.joined && !waits }?.names?.joinToString()
    val size = entry.file.sizeBytes?.let { megabytes(maxOf(it, LEAST_SHOWN_BYTES)) }
    val text = listOfNotNull(noteOn(entry), saved?.let { isolated(it) }).joinToString(" ").ifEmpty { size }
    text?.let { DetailText(it) }
}

@Composable
private fun DetailText(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, maxLines = NOTE_LINES, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun workOn(entry: BatchEntry, shown: ShownBatch): String {
    val app = shown.app
    val reader = app.chosenReader
    return when {
        entry.text != null -> translatingLine(app.chosenTranslator)
        entry.file.kind == InputKind.Audio -> speechProgressLabel(shown.list.progress, app.hearsOnline)
        reader != null -> stringResource(Res.string.reading_online, reader.name)
        else -> stringResource(Res.string.reading_text)
    }
}

@Composable
private fun RowScope.RowButtons(entry: BatchEntry, place: Int, shown: ShownBatch, batch: BatchController) {
    val name = isolated(entry.file.name)
    if (entry.text != null) {
        val description = stringResource(Res.string.batch_open_file, name)
        TextAction(stringResource(Res.string.batch_open), { batch.openInStudio(entry.id) }, description = description)
    }
    if (entry.canRetry(shown.app)) {
        val description = stringResource(Res.string.batch_retry_file, name)
        TextAction(stringResource(Res.string.batch_retry), { batch.retry(setOf(entry.id)) }, shown.canChange, description = description)
    }
    if (!shown.list.isIdle) {
        return
    }

    val last = shown.list.entries.lastIndex
    val edits = batch.edits
    MoveTip(shown, stringResource(Res.string.batch_move_up_file, name)) {
        ToolButton(AppIcons.Up, stringResource(Res.string.batch_move_up_file, name), shown.canMove && place > 0) {
            edits.move(entry.id, up = true)
        }
    }
    MoveTip(shown, stringResource(Res.string.batch_move_down_file, name)) {
        ToolButton(AppIcons.Down, stringResource(Res.string.batch_move_down_file, name), shown.canMove && place < last) {
            edits.move(entry.id, up = false)
        }
    }
    val takeOff = stringResource(Res.string.batch_take_off_file, name)
    Tip(takeOff) { ToolButton(AppIcons.Stop, takeOff, shown.canChange) { edits.remove(entry.id) } }
}

/** A button that shows only a sign; [description] says what it does. */
@Composable
private fun ToolButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(ToolSize), enabled) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(ToolIconSize))
    }
}
