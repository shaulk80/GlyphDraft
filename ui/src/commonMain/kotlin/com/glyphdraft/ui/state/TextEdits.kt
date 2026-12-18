package com.glyphdraft.ui.state

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * What the user does to the text of the session by hand. Nothing here reads, sends or translates anything. All of it is
 * ignored while the app is busy or asks something: the text being worked on must stay the one on the screen.
 */
class TextEdits internal constructor(private val state: MutableStateFlow<AppState>) {
    /** The text field holds [text] now. A notice that offers to undo an earlier step goes, because it would undo this too. */
    fun edit(text: String) {
        change { it.copy(session = it.session.editedTo(text), notice = it.notice?.takeIf { notice -> notice.undo == null }) }
    }

    /** Takes back every edit of a text that was read. */
    fun undoAll() {
        change { current ->
            if (current.session.read?.isEdited != true) {
                current
            } else {
                current.replacedBy(current.session.withoutEdits(), "Your changes are undone.")
            }
        }
    }

    /** Empties the text and the translation: what is typed next is the user's own text. */
    fun clear() {
        change { current ->
            if (current.session.text == null && current.session.translated == null) {
                current
            } else {
                current.replacedBy(current.session.cleared(), "Text and translation are cleared.")
            }
        }
    }

    /** Takes back what the notice on the screen tells about. */
    fun undo() {
        change { current ->
            val earlier = current.notice?.undo
            if (earlier == null) {
                current
            } else {
                current.copy(session = current.session.restoring(earlier), notice = null)
            }
        }
    }

    private fun AppState.replacedBy(after: WorkSession, message: String): AppState =
        copy(session = after, notice = Notice(message, isError = false, undo = session))

    private fun change(edit: (AppState) -> AppState) {
        state.update { if (it.canEdit) edit(it) else it }
    }
}
