package com.glyphdraft.ui

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection

/** A text field as a menu works on it: its text with the selection, and how to change them. */
internal class FieldState(text: String) {
    var value by mutableStateOf(TextFieldValue(text))

    /** Takes the changed text; null while the field is read-only. */
    var onChange: ((String) -> Unit)? by mutableStateOf(null)

    val focus = FocusRequester()

    val selected: String get() = value.text.substring(value.selection.min, value.selection.max)

    fun accept(newValue: TextFieldValue) {
        val changed = newValue.text != value.text
        value = newValue
        if (changed) {
            onChange?.invoke(newValue.text)
        }
    }

    /** Puts [text] in the place of the selection, or at the cursor, as typing does. */
    fun insert(text: String) {
        focus.requestFocus()
        val selection = value.selection
        val changed = value.text.replaceRange(selection.min, selection.max, text)
        accept(TextFieldValue(changed, TextRange(selection.min + text.length)))
    }

    fun selectAll() {
        focus.requestFocus()
        value = value.copy(selection = TextRange(0, value.text.length))
    }
}

/** Which field the Edit menu works on: the [focused] one, else the [editor] of the text. A menu does not take the focus. */
internal class FieldTarget {
    var focused: FieldState? by mutableStateOf(null)
    var editor: FieldState? by mutableStateOf(null)

    val current: FieldState? get() = focused ?: editor

    fun forget(field: FieldState) {
        if (focused === field) {
            focused = null
        }
        if (editor === field) {
            editor = null
        }
    }
}

/** Null where there is no menu to work on a field. */
internal val LocalFieldTarget = staticCompositionLocalOf<FieldTarget?> { null }

/**
 * A text to select and copy with the mouse or the keyboard. A read-only text field rather than a `SelectionContainer`: it
 * takes the standard shortcuts of a text field (Ctrl+C and Ctrl+Insert to copy, Ctrl+A to select all), where the
 * container copies on Ctrl+C only (hand test, finding 2).
 */
@Composable
internal fun ReadOnlyText(text: String, color: Color = LocalContentColor.current) {
    PlainTextField(text, onChange = null, color = color)
}

/**
 * The direction follows the first strong character (on the desktop that of the whole text, not of each line), so Hebrew
 * reads right to left, sits at the right edge and keeps its full stop at the left end (hand test, finding 14). Without
 * [onChange] the text is read-only. [isEditor] makes it the field that a menu works on while no other has the focus.
 */
@Composable
internal fun PlainTextField(
    text: String,
    onChange: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    isEditor: Boolean = false,
) {
    val target = LocalFieldTarget.current
    val field = remember { FieldState(text) }
    // The text comes from outside, the selection stays here.
    val shown = field.value.copy(text = text)
    SideEffect {
        field.onChange = onChange
        if (field.value != shown) {
            field.value = shown
        }
    }
    DisposableEffect(field, target) {
        if (isEditor) {
            target?.editor = field
        }
        onDispose { target?.forget(field) }
    }

    val readOnly = onChange == null
    BasicTextField(
        value = shown,
        onValueChange = field::accept,
        readOnly = readOnly,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = color,
            textAlign = TextAlign.Start,
            textDirection = TextDirection.Content,
        ),
        cursorBrush = SolidColor(if (readOnly) Color.Transparent else MaterialTheme.colorScheme.primary),
        visualTransformation = drawnLineBreaks,
        modifier =
            modifier
                .fillMaxWidth()
                .focusRequester(field.focus)
                .onFocusChanged {
                    if (it.isFocused) {
                        target?.focused = field
                    } else if (target?.focused === field) {
                        target.focused = null
                    }
                },
    )
}
