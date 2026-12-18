package com.glyphdraft.ui.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Typing without a pause of this length is one step of Undo. */
private val TypingPause = 700.milliseconds

/**
 * What the user does to the text of the session by hand. Nothing here reads, sends or translates anything. All of it is
 * ignored while the app is busy or asks something: the text being worked on must stay the one on the screen.
 * [clock] tells one burst of typing from the next.
 */
class TextEdits internal constructor(
    private val state: MutableStateFlow<AppState>,
    private val clock: TimeSource = TimeSource.Monotonic,
) {
    /** When the last letter was typed; null after any other change, so that the next letter starts a step of its own. */
    private var typedAt: TimeMark? = null

    /** The text field holds [text] now. A notice that offers to undo an earlier step goes, because it would undo this too. */
    fun edit(text: String) {
        val typingOn = typedAt?.let { it.elapsedNow() < TypingPause } ?: false
        typedAt = clock.markNow()
        change { current ->
            if (text == current.session.working) {
                current
            } else {
                val session = current.session
                // A text that was read since then has no history yet, so its first change is always a step.
                val before = if (typingOn && session.history.past.isNotEmpty()) session else session.remembering()
                current.copy(session = before.editedTo(text), notice = current.notice?.takeIf { !it.undoable })
            }
        }
    }

    /** Takes back every edit of a text that was read. */
    fun undoAll() {
        step { current ->
            if (current.session.read?.isEdited != true) {
                current
            } else {
                current.replacedBy(current.session.remembering().withoutEdits(), "Your changes are undone.")
            }
        }
    }

    /** Empties the text and the translation: what is typed next is the user's own text. */
    fun clear() {
        step { current ->
            if (current.session.text == null && current.session.translated == null) {
                current
            } else {
                current.replacedBy(current.session.remembering().cleared(), "Text and translation are cleared.")
            }
        }
    }

    /** Takes back the last change of the text. The notice goes: its own "Undo" would now undo something else. */
    fun undo() {
        step { if (it.canUndo) it.copy(session = it.session.undone(), notice = null) else it }
    }

    /** Makes the change again that [undo] took back last. */
    fun redo() {
        step { if (it.canRedo) it.copy(session = it.session.redone(), notice = null) else it }
    }

    private fun AppState.replacedBy(after: WorkSession, message: String): AppState =
        copy(session = after, notice = Notice(message, isError = false, undoable = true))

    private fun step(edit: (AppState) -> AppState) {
        typedAt = null
        change(edit)
    }

    private fun change(edit: (AppState) -> AppState) {
        state.update { if (it.canEdit) edit(it) else it }
    }
}
