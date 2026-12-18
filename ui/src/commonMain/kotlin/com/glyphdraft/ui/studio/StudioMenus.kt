package com.glyphdraft.ui.studio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.CLEAR_LABEL
import com.glyphdraft.ui.FieldState
import com.glyphdraft.ui.RECOGNIZE_AND_TRANSLATE_LABEL
import com.glyphdraft.ui.SHOW_LINES_LABEL
import com.glyphdraft.ui.TRANSLATE_LABEL
import com.glyphdraft.ui.UNDO_EDITS_LABEL
import com.glyphdraft.ui.plainText
import com.glyphdraft.ui.plainTextClipEntry
import com.glyphdraft.ui.rememberCopier
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Screen
import com.glyphdraft.ui.state.SettingsPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal const val RECOGNIZE_LABEL = "Recognize"
internal const val OPEN_IMAGE_LABEL = "Open image…"
internal const val OPEN_AUDIO_LABEL = "Open audio…"
internal const val SAVE_TEXT_ITEM = "Save text as…"
internal const val SAVE_TRANSLATION_ITEM = "Save translation as…"
internal const val COPY_TEXT_ITEM = "Copy the whole text"
internal const val COPY_TRANSLATION_ITEM = "Copy the translation"
internal const val CLEAR_ITEM = "$CLEAR_LABEL text and translation"
internal const val ABOUT_ITEM = "About GlyphDraft"

/** The menu bar repeats what the screen offers. In Settings only what works there can be used. */
@Composable
internal fun studioMenus(state: AppState, controller: AppController, view: StudioView, onExit: () -> Unit): List<Menu> {
    val copy = rememberCopier(controller)
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val fieldEdits = remember(controller, clipboard, scope) { FieldEdits(controller, clipboard, scope) }
    val onStudio = state.screen == Screen.Home
    return listOf(
        fileMenu(state, controller, onStudio, onExit),
        editMenu(state, controller, view, onStudio, fieldEdits, copy),
        actionMenu(state, controller, onStudio),
        Menu("About", listOf(listOf(MenuItem(ABOUT_ITEM, enabled = !state.busy) { controller.openSettings(SettingsPage.About) }))),
    )
}

private fun fileMenu(state: AppState, controller: AppController, onStudio: Boolean, onExit: () -> Unit): Menu {
    val mayOpen = onStudio && !state.busy
    return Menu(
        "File",
        listOf(
            listOfNotNull(
                MenuItem(OPEN_IMAGE_LABEL, mayOpen) { controller.openFile(InputKind.Image) },
                MenuItem(OPEN_AUDIO_LABEL, mayOpen) { controller.openFile(InputKind.Audio) }.takeIf { state.offersAudio },
            ),
            listOf(
                MenuItem(SAVE_TEXT_ITEM, onStudio && state.canSaveText, onClick = controller::saveText),
                MenuItem(SAVE_TRANSLATION_ITEM, onStudio && state.canSaveTranslation, onClick = controller::saveTranslation),
            ),
            listOf(MenuItem("Settings", !state.busy) { controller.openSettings() }),
            listOf(MenuItem("Exit", enabled = true, keys = "Alt+F4", onClick = onExit)),
        ),
    )
}

private fun editMenu(
    state: AppState,
    controller: AppController,
    view: StudioView,
    onStudio: Boolean,
    fieldEdits: FieldEdits,
    copy: (String) -> Unit,
): Menu {
    val field = view.fields.current
    val changeable = onStudio && field?.onChange != null
    val hasSelection = onStudio && field?.selected.orEmpty().isNotEmpty()
    val read = state.session.read
    return Menu(
        "Edit",
        listOf(
            listOf(
                MenuItem("Undo", onStudio && state.canUndo, keys = "Ctrl+Z", onClick = controller.edits::undo),
                MenuItem("Redo", onStudio && state.canRedo, keys = "Ctrl+Y", onClick = controller.edits::redo),
            ),
            listOf(
                MenuItem("Cut", changeable && hasSelection, keys = "Ctrl+X") { field?.let(fieldEdits::cut) },
                MenuItem("Copy", hasSelection, keys = "Ctrl+C") { field?.let(fieldEdits::copy) },
                MenuItem("Paste", changeable, keys = "Ctrl+V") { field?.let(fieldEdits::paste) },
                MenuItem("Select all", onStudio && field != null && field.value.text.isNotEmpty(), keys = "Ctrl+A") { field?.selectAll() },
            ),
            listOf(
                MenuItem(COPY_TEXT_ITEM, onStudio && state.session.working.isNotEmpty()) { copy(state.session.working) },
                MenuItem(COPY_TRANSLATION_ITEM, onStudio && state.session.translation != null) {
                    copy(state.session.translation?.text.orEmpty())
                },
            ),
            listOf(
                MenuItem(SHOW_LINES_LABEL, onStudio && read?.hasPageLines == true, checked = view.showsLines(read)) {
                    read?.let(view::switchLines)
                },
                MenuItem(UNDO_EDITS_LABEL, onStudio && state.canUndoAll, onClick = controller.edits::undoAll),
                MenuItem(CLEAR_ITEM, onStudio && state.canClear, onClick = controller.edits::clear),
            ),
        ),
    )
}

private fun actionMenu(state: AppState, controller: AppController, onStudio: Boolean): Menu =
    Menu(
        "Action",
        listOf(
            listOf(
                MenuItem(RECOGNIZE_LABEL, onStudio && state.canRecognize, onClick = controller::recognize),
                MenuItem(TRANSLATE_LABEL, onStudio && state.canTranslate, onClick = controller::translate),
                MenuItem(
                    RECOGNIZE_AND_TRANSLATE_LABEL,
                    onStudio && state.canRecognizeAndTranslate,
                    onClick = controller::recognizeAndTranslate,
                ),
                MenuItem("Cancel", onStudio && state.canCancel, onClick = controller::cancelRecognition),
            ),
        ),
    )

/** Chooses the [kind] of input and then its file. */
internal fun AppController.openFile(kind: InputKind) {
    chooseInput(kind)
    if (kind == InputKind.Audio) pickAudio() else pickImage()
}

/** Cut, Copy and Paste of the Edit menu, on the selection of a text field. */
private class FieldEdits(
    private val controller: AppController,
    private val clipboard: Clipboard,
    private val scope: CoroutineScope,
) {
    fun copy(field: FieldState) {
        val selected = field.selected
        scope.launch { clipboard.setClipEntry(plainTextClipEntry(selected)) }
    }

    fun cut(field: FieldState) {
        copy(field)
        field.insert("")
    }

    fun paste(field: FieldState) {
        scope.launch {
            when (val outcome = clipboard.getClipEntry()?.plainText()) {
                is Outcome.Success -> outcome.value?.let(field::insert)
                is Outcome.Failure -> controller.showError(outcome.message)
                null -> Unit
            }
        }
    }
}
