package com.glyphdraft.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.replace
import com.glyphdraft.ui.resources.replace_edited_title
import com.glyphdraft.ui.resources.replace_note
import com.glyphdraft.ui.resources.replace_typed_title
import com.glyphdraft.ui.resources.text_empty_hint
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * What the place of the text on the screen is keyed with: each text that is read gets a field of its own, which starts at
 * its top with the cursor there, while a text that the user emptied keeps its field, and with it the cursor.
 */
@Composable
internal fun rememberTextOwner(state: AppState): Any? {
    val read = state.session.read
    var owner by remember { mutableStateOf(read?.let(::ownerOf)) }
    if (read != null && owner != ownerOf(read)) {
        owner = ownerOf(read)
    }
    return owner
}

private fun ownerOf(read: ReadText) = read.result to read.variant

/**
 * The text field. A click anywhere in the [minHeight] puts the cursor into it.
 *
 * Undo and redo go through the history of the session, not through the field's own: that knows only words, and would
 * bring those of an earlier text into this one.
 */
@Composable
internal fun TextEditor(state: AppState, controller: AppController, minHeight: Dp = 0.dp) {
    // The field covers the hint, so a screen reader hears it from the field itself.
    val empty = state.session.working.isEmpty()
    val hint = stringResource(Res.string.text_empty_hint)
    val described = if (empty) Modifier.semantics { contentDescription = hint } else Modifier
    Box {
        if (empty) {
            Text(hint, color = LocalContentColor.current.copy(alpha = HINT_ALPHA))
        }
        PlainTextField(
            text = state.session.working,
            onChange = if (state.canEdit) controller.edits::edit else null,
            modifier = described.heightIn(min = minHeight).onPreviewKeyEvent { runUndoKeys(it, controller) },
            isEditor = true,
        )
    }
}

/** Ctrl+Z, and Ctrl+Y or Ctrl+Shift+Z. They never reach the field, also when there is nothing to undo. */
private fun runUndoKeys(event: KeyEvent, controller: AppController): Boolean {
    val redoes = event.key == Key.Y || (event.key == Key.Z && event.isShiftPressed)
    if (!event.isCtrlPressed || event.isAltPressed || (event.key != Key.Z && !redoes)) {
        return false
    }

    if (event.type == KeyEventType.KeyDown) {
        if (redoes) controller.edits.redo() else controller.edits.undo()
    }
    return true
}

private const val HINT_ALPHA = 0.6f

/** Puts a text on the clipboard and says so. */
@Composable
internal fun rememberCopier(controller: AppController): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return { text ->
        scope.launch {
            clipboard.setClipEntry(plainTextClipEntry(text))
            controller.showCopied()
        }
    }
}

/** Asks before a recognized text takes the place of the user's own words. Shows nothing without a question. */
@Composable
internal fun ReplaceDialog(state: AppState, controller: AppController) {
    if (state.replacePrompt == null) {
        return
    }

    val title = if (state.session.read == null) Res.string.replace_typed_title else Res.string.replace_edited_title
    AlertDialog(
        onDismissRequest = controller::dismissReplace,
        title = { Text(stringResource(title)) },
        text = { Text(stringResource(Res.string.replace_note, isolated(state.inputName.orEmpty()))) },
        confirmButton = { TextButton(onClick = controller::confirmReplace) { Text(stringResource(Res.string.replace)) } },
        dismissButton = { TextButton(onClick = controller::dismissReplace) { Text(stringResource(Res.string.cancel)) } },
    )
}
