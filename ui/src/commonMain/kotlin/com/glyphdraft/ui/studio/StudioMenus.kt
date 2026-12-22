package com.glyphdraft.ui.studio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.CLEAR_LABEL
import com.glyphdraft.ui.FIT_LABEL
import com.glyphdraft.ui.FieldState
import com.glyphdraft.ui.PLAY_ITEM
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.RECOGNIZE_AND_TRANSLATE_LABEL
import com.glyphdraft.ui.SHOW_LINES_LABEL
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.TRANSLATE_LABEL
import com.glyphdraft.ui.TURN_ITEM
import com.glyphdraft.ui.UNDO_EDITS_LABEL
import com.glyphdraft.ui.ZOOM_IN_LABEL
import com.glyphdraft.ui.ZOOM_OUT_LABEL
import com.glyphdraft.ui.ZOOM_STEP
import com.glyphdraft.ui.plainText
import com.glyphdraft.ui.plainTextClipEntry
import com.glyphdraft.ui.rememberCopier
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Screen
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.Source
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

private val OpenImageKeys = Shortcut(Key.O, "O", ctrl = true)
private val OpenAudioKeys = Shortcut(Key.O, "O", ctrl = true, shift = true)
private val SaveTextKeys = Shortcut(Key.S, "S", ctrl = true)
private val SaveTranslationKeys = Shortcut(Key.S, "S", ctrl = true, shift = true)
private val SettingsKeys = Shortcut(Key.Comma, ",", ctrl = true)
private val ExitKeys = Shortcut(Key.F4, "F4", alt = true, owner = KeyOwner.Elsewhere)
private val UndoKeys = Shortcut(Key.Z, "Z", ctrl = true, owner = KeyOwner.WindowFirst)
private val RedoKeys = Shortcut(Key.Y, "Y", ctrl = true, owner = KeyOwner.WindowFirst)
private val CutKeys = Shortcut(Key.X, "X", ctrl = true, owner = KeyOwner.Elsewhere)
private val CopyKeys = Shortcut(Key.C, "C", ctrl = true, owner = KeyOwner.Elsewhere)
private val PasteKeys = Shortcut(Key.V, "V", ctrl = true, owner = KeyOwner.Elsewhere)
private val SelectAllKeys = Shortcut(Key.A, "A", ctrl = true, owner = KeyOwner.Elsewhere)
private val CopyTranslationKeys = Shortcut(Key.C, "C", ctrl = true, shift = true)
internal val RecognizeKeys = Shortcut(Key.F5, "F5")
internal val TranslateKeys = Shortcut(Key.F6, "F6")
internal val RecognizeAndTranslateKeys = Shortcut(Key.Enter, "Enter", ctrl = true, otherKeys = setOf(Key.NumPadEnter))
private val CancelKeys = Shortcut(Key.Escape, "Esc", owner = KeyOwner.WindowFirst)

/** The plus is typed with Shift on many keyboards; without it the same key counts too, as in a browser. */
private val ZoomInKeys = Shortcut(Key.Equals, "+", ctrl = true, shift = null, otherKeys = setOf(Key.Plus, Key.NumPadAdd))
private val ZoomOutKeys = Shortcut(Key.Minus, "-", ctrl = true, otherKeys = setOf(Key.NumPadSubtract))
private val FitKeys = Shortcut(Key.Zero, "0", ctrl = true, otherKeys = setOf(Key.NumPad0))
private val PlayKeys = Shortcut(Key.P, "P", ctrl = true)
private val ShortcutsKeys = Shortcut(Key.F1, "F1")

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
        actionMenu(state, controller, view, onStudio),
        aboutMenu(state, controller, view),
    )
}

private fun fileMenu(state: AppState, controller: AppController, onStudio: Boolean, onExit: () -> Unit): Menu {
    val mayOpen = state.canOpenFile
    return Menu(
        "File",
        listOf(
            listOfNotNull(
                MenuItem(OPEN_IMAGE_LABEL, mayOpen, OpenImageKeys) { controller.openFile(InputKind.Image) },
                MenuItem(OPEN_AUDIO_LABEL, mayOpen, OpenAudioKeys) { controller.openFile(InputKind.Audio) }.takeIf { state.offersAudio },
            ),
            listOf(
                MenuItem(SAVE_TEXT_ITEM, onStudio && state.canSaveText, SaveTextKeys, onClick = controller::saveText),
                MenuItem(SAVE_TRANSLATION_ITEM, onStudio && state.canSaveTranslation, SaveTranslationKeys, onClick = controller::saveTranslation),
            ),
            listOf(MenuItem("Settings", !state.busy, SettingsKeys) { controller.openSettings() }),
            listOf(MenuItem("Exit", enabled = true, shortcut = ExitKeys, onClick = onExit)),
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
                MenuItem("Undo", onStudio && state.canUndo, UndoKeys, onClick = controller.edits::undo),
                MenuItem("Redo", onStudio && state.canRedo, RedoKeys, onClick = controller.edits::redo),
            ),
            listOf(
                MenuItem("Cut", changeable && hasSelection, CutKeys) { field?.let(fieldEdits::cut) },
                MenuItem("Copy", hasSelection, CopyKeys) { field?.let(fieldEdits::copy) },
                MenuItem("Paste", changeable, PasteKeys) { field?.let(fieldEdits::paste) },
                MenuItem("Select all", onStudio && field != null && field.value.text.isNotEmpty(), SelectAllKeys) { field?.selectAll() },
            ),
            listOf(
                MenuItem(COPY_TEXT_ITEM, onStudio && state.session.working.isNotEmpty()) { copy(state.session.working) },
                MenuItem(COPY_TRANSLATION_ITEM, onStudio && state.session.translation != null, CopyTranslationKeys) {
                    copy(state.session.translation?.text.orEmpty())
                },
            ),
            listOf(
                MenuItem(SHOW_LINES_LABEL, onStudio && read?.hasPageLines == true, checked = view.lines.showFor(read)) {
                    read?.let(view.lines::switch)
                },
                MenuItem(UNDO_EDITS_LABEL, onStudio && state.canUndoAll, onClick = controller.edits::undoAll),
                MenuItem(CLEAR_ITEM, onStudio && state.canClear, onClick = controller.edits::clear),
            ),
        ),
    )
}

private fun actionMenu(state: AppState, controller: AppController, view: StudioView, onStudio: Boolean): Menu =
    Menu(
        "Action",
        listOf(
            listOf(
                MenuItem(RECOGNIZE_LABEL, onStudio && state.canRecognize, RecognizeKeys, onClick = controller::recognize),
                MenuItem(TRANSLATE_LABEL, onStudio && state.canTranslate, TranslateKeys, onClick = controller::translate),
                MenuItem(
                    RECOGNIZE_AND_TRANSLATE_LABEL,
                    onStudio && state.canRecognizeAndTranslate,
                    RecognizeAndTranslateKeys,
                    onClick = controller::recognizeAndTranslate,
                ),
                MenuItem("Cancel", onStudio && state.canCancel, CancelKeys, onClick = controller::cancelRecognition),
            ),
            imageItems(state, controller, view.preview, onStudio),
            listOfNotNull(playItem(state, view.sound, onStudio).takeIf { state.offersAudio }),
        ).filter { it.isNotEmpty() },
    )

private fun playItem(state: AppState, sound: SoundState, onStudio: Boolean): MenuItem {
    val audio = (state.session.source as? Source.Audio)?.input
    return MenuItem(PLAY_ITEM, onStudio && sound.canPlay(audio), PlayKeys, onClick = sound::playOrPause)
}

private fun imageItems(state: AppState, controller: AppController, preview: PreviewState, onStudio: Boolean): List<MenuItem> {
    val image = (state.session.source as? Source.Image)?.input
    val shown = onStudio && preview.shows(image)
    return listOf(
        MenuItem(ZOOM_IN_LABEL, shown, ZoomInKeys) { image?.let { preview.zoomBy(it, ZOOM_STEP) } },
        MenuItem(ZOOM_OUT_LABEL, shown, ZoomOutKeys) { image?.let { preview.zoomBy(it, 1 / ZOOM_STEP) } },
        MenuItem(FIT_LABEL, shown, FitKeys, onClick = preview::fit),
        MenuItem(TURN_ITEM, onStudio && state.canTurnImage, onClick = controller::turnImage),
    )
}

private fun aboutMenu(state: AppState, controller: AppController, view: StudioView): Menu =
    Menu(
        "About",
        listOf(
            listOf(
                MenuItem(SHORTCUTS_ITEM, enabled = true, ShortcutsKeys) { view.showsShortcuts = true },
                MenuItem(ABOUT_ITEM, enabled = !state.busy) { controller.openSettings(SettingsPage.About) },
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
