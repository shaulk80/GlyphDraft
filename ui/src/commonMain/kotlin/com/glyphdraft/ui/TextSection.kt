package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.WorkSession
import kotlinx.coroutines.launch

internal const val EMPTY_TEXT_HINT = "Recognize a file, or type or paste text here."

internal const val OWN_TEXT_LINE = "Your own text."

internal const val SHOW_LINES_LABEL = "Show page lines"

internal const val HIDE_LINES_LABEL = "Back to editing"

internal const val PAGE_LINES_NOTE = "The lines as on the page, read only and without your edits."

internal const val UNDO_EDITS_LABEL = "Undo all edits"

internal const val CLEAR_LABEL = "Clear"

/** The text of the session, to edit or to write, with what can be done to it. An image also has its page's lines to look at. */
@Composable
internal fun TextSection(state: AppState, controller: AppController) {
    val read = state.session.read
    var showsLines by remember(read?.shown) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showsLines && read != null) {
            Text(PAGE_LINES_NOTE, style = MaterialTheme.typography.bodySmall)
            TextSurface { ReadOnlyText(read.shown.text) }
        } else {
            TextSurface { TextEditor(state, controller) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CopyButton("Copy", state.session.working, controller)
            OutlinedButton(onClick = controller::saveText, enabled = state.session.working.isNotEmpty() && !state.busy) { Text("Save as…") }
            OutlinedButton(onClick = controller.edits::clear, enabled = state.session.hasSomething && state.canEdit) { Text(CLEAR_LABEL) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (read?.hasPageLines == true) {
                TextButton(onClick = { showsLines = !showsLines }) { Text(if (showsLines) HIDE_LINES_LABEL else SHOW_LINES_LABEL) }
            }
            if (read?.isEdited == true) {
                TextButton(onClick = controller.edits::undoAll, enabled = state.canEdit) { Text(UNDO_EDITS_LABEL) }
            }
        }
    }
}

private val WorkSession.hasSomething: Boolean get() = text != null || translated != null

/**
 * The text field. Each text that is read gets a field of its own, so that the field's Ctrl+Z never brings words of an
 * earlier text into it: they would be sent under the consent of the new one. A text that the user emptied keeps its
 * field, and with it the cursor.
 */
@Composable
private fun TextEditor(state: AppState, controller: AppController) {
    val read = state.session.read
    var owner by remember { mutableStateOf(read?.let(::ownerOf)) }
    if (read != null && owner != ownerOf(read)) {
        owner = ownerOf(read)
    }

    // The field covers the hint, so a screen reader hears it from the field itself.
    val empty = state.session.working.isEmpty()
    val described = if (empty) Modifier.semantics { contentDescription = EMPTY_TEXT_HINT } else Modifier
    key(owner) {
        Box {
            if (empty) {
                Text(EMPTY_TEXT_HINT, color = LocalContentColor.current.copy(alpha = HINT_ALPHA))
            }
            PlainTextField(
                text = state.session.working,
                onChange = controller.edits::edit,
                readOnly = !state.canEdit,
                modifier = described,
            )
        }
    }
}

private fun ownerOf(read: ReadText) = read.result to read.variant

private const val HINT_ALPHA = 0.6f

@Composable
internal fun TextSurface(content: @Composable () -> Unit) {
    Surface(tonalElevation = 2.dp, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.padding(16.dp)) { content() }
    }
}

/**
 * A text to select and copy with the mouse or the keyboard. A read-only text field rather than a `SelectionContainer`: it
 * takes the standard shortcuts of a text field (Ctrl+C and Ctrl+Insert to copy, Ctrl+A to select all), where the
 * container copies on Ctrl+C only (hand test, finding 2).
 */
@Composable
internal fun ReadOnlyText(text: String, color: Color = LocalContentColor.current) {
    PlainTextField(text, onChange = {}, readOnly = true, color = color)
}

/**
 * The direction follows the first strong character (on the desktop that of the whole text, not of each line), so Hebrew
 * reads right to left, sits at the right edge and keeps its full stop at the left end (hand test, finding 14).
 */
@Composable
private fun PlainTextField(
    text: String,
    onChange: (String) -> Unit,
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
) {
    BasicTextField(
        value = text,
        onValueChange = onChange,
        readOnly = readOnly,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = color,
            textAlign = TextAlign.Start,
            textDirection = TextDirection.Content,
        ),
        cursorBrush = SolidColor(if (readOnly) Color.Transparent else MaterialTheme.colorScheme.primary),
        visualTransformation = drawnLineBreaks,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Puts [text] on the clipboard and says so. */
@Composable
internal fun CopyButton(label: String, text: String, controller: AppController) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    Button(
        onClick = {
            scope.launch {
                clipboard.setClipEntry(plainTextClipEntry(text))
                controller.showCopied()
            }
        },
        enabled = text.isNotEmpty(),
    ) { Text(label) }
}

/** Asks before a recognized text takes the place of the user's own words. Shows nothing without a question. */
@Composable
internal fun ReplaceDialog(state: AppState, controller: AppController) {
    if (state.replacePrompt == null) {
        return
    }

    AlertDialog(
        onDismissRequest = controller::dismissReplace,
        title = { Text(replaceTitle(typed = state.session.read == null)) },
        text = { Text("Recognizing ${state.inputName.orEmpty()} puts its text in place of yours. Your changes are lost.") },
        confirmButton = { TextButton(onClick = controller::confirmReplace) { Text("Replace") } },
        dismissButton = { TextButton(onClick = controller::dismissReplace) { Text("Cancel") } },
    )
}

internal fun replaceTitle(typed: Boolean): String = if (typed) "Replace the text you typed?" else "Replace your edited text?"
