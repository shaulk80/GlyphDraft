package com.glyphdraft.ui.studio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.FieldState
import com.glyphdraft.ui.batch.BatchKeys
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.ZOOM_STEP
import com.glyphdraft.ui.plainText
import com.glyphdraft.ui.plainTextClipEntry
import com.glyphdraft.ui.rememberCopier
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.about_app
import com.glyphdraft.ui.resources.batch_menu_item
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.clear_all
import com.glyphdraft.ui.resources.copy
import com.glyphdraft.ui.resources.copy_the_translation
import com.glyphdraft.ui.resources.copy_whole_text
import com.glyphdraft.ui.resources.cut
import com.glyphdraft.ui.resources.exit
import com.glyphdraft.ui.resources.fit_image
import com.glyphdraft.ui.resources.menu_about
import com.glyphdraft.ui.resources.menu_action
import com.glyphdraft.ui.resources.menu_edit
import com.glyphdraft.ui.resources.menu_file
import com.glyphdraft.ui.resources.open_audio
import com.glyphdraft.ui.resources.open_image
import com.glyphdraft.ui.resources.page_lines_show
import com.glyphdraft.ui.resources.paste
import com.glyphdraft.ui.resources.play_or_pause
import com.glyphdraft.ui.resources.recognize
import com.glyphdraft.ui.resources.recognize_and_translate
import com.glyphdraft.ui.resources.record_or_stop
import com.glyphdraft.ui.resources.redo
import com.glyphdraft.ui.resources.save_recording
import com.glyphdraft.ui.resources.save_text_as
import com.glyphdraft.ui.resources.save_translation_as
import com.glyphdraft.ui.resources.select_all
import com.glyphdraft.ui.resources.settings_title
import com.glyphdraft.ui.resources.shortcuts_title
import com.glyphdraft.ui.resources.translate
import com.glyphdraft.ui.resources.turn_image
import com.glyphdraft.ui.resources.undo
import com.glyphdraft.ui.resources.undo_all_edits
import com.glyphdraft.ui.resources.zoom_in
import com.glyphdraft.ui.resources.zoom_out
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.RecordingController
import com.glyphdraft.ui.state.Screen
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.state.canRecord
import com.glyphdraft.ui.state.canSaveRecording
import com.glyphdraft.ui.state.shownWords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
internal val RecordKeys = Shortcut(Key.R, "R", ctrl = true)
internal val CancelKeys = Shortcut(Key.Escape, "Esc", owner = KeyOwner.WindowFirst)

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
        Res.string.menu_file,
        listOf(
            listOfNotNull(
                MenuItem(Res.string.open_image, mayOpen, OpenImageKeys) { controller.openFile(InputKind.Image) },
                MenuItem(Res.string.open_audio, mayOpen, OpenAudioKeys) { controller.openFile(InputKind.Audio) }.takeIf { state.offersAudio },
            ),
            listOfNotNull(controller.batch?.let { MenuItem(Res.string.batch_menu_item, onStudio, BatchKeys, onClick = it::open) }),
            listOfNotNull(
                MenuItem(Res.string.save_text_as, onStudio && state.canSaveText, SaveTextKeys, onClick = controller::saveText),
                MenuItem(
                    Res.string.save_translation_as,
                    onStudio && state.canSaveTranslation,
                    SaveTranslationKeys,
                    onClick = controller::saveTranslation,
                ),
                controller.recording?.let { MenuItem(Res.string.save_recording, onStudio && state.canSaveRecording, onClick = it::save) },
            ),
            listOf(settingsItem(!state.busy, controller)),
            listOf(exitItem(onExit)),
        ).filter { it.isNotEmpty() },
    )
}

internal fun settingsItem(enabled: Boolean, controller: AppController): MenuItem =
    MenuItem(Res.string.settings_title, enabled, SettingsKeys) { controller.openSettings() }

internal fun exitItem(onExit: () -> Unit): MenuItem = MenuItem(Res.string.exit, enabled = true, shortcut = ExitKeys, onClick = onExit)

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
        Res.string.menu_edit,
        listOf(
            listOf(
                MenuItem(Res.string.undo, onStudio && state.canUndo, UndoKeys, onClick = controller.edits::undo),
                MenuItem(Res.string.redo, onStudio && state.canRedo, RedoKeys, onClick = controller.edits::redo),
            ),
            listOf(
                MenuItem(Res.string.cut, changeable && hasSelection, CutKeys) { field?.let(fieldEdits::cut) },
                MenuItem(Res.string.copy, hasSelection, CopyKeys) { field?.let(fieldEdits::copy) },
                MenuItem(Res.string.paste, changeable, PasteKeys) { field?.let(fieldEdits::paste) },
                MenuItem(Res.string.select_all, onStudio && field != null && field.value.text.isNotEmpty(), SelectAllKeys) {
                    field?.selectAll()
                },
            ),
            listOf(
                MenuItem(Res.string.copy_whole_text, onStudio && state.shownWords.isNotEmpty()) { copy(state.shownWords) },
                MenuItem(Res.string.copy_the_translation, onStudio && state.session.translation != null, CopyTranslationKeys) {
                    copy(state.session.translation?.text.orEmpty())
                },
            ),
            listOf(
                MenuItem(Res.string.page_lines_show, onStudio && read?.hasPageLines == true, checked = view.lines.showFor(read)) {
                    read?.let(view.lines::switch)
                },
                MenuItem(Res.string.undo_all_edits, onStudio && state.canUndoAll, onClick = controller.edits::undoAll),
                MenuItem(Res.string.clear_all, onStudio && state.canClear, onClick = controller.edits::clear),
            ),
        ),
    )
}

private fun actionMenu(state: AppState, controller: AppController, view: StudioView, onStudio: Boolean): Menu =
    Menu(
        Res.string.menu_action,
        listOf(
            listOfNotNull(controller.recording?.let { recordItem(state, it, onStudio) }),
            listOf(
                MenuItem(Res.string.recognize, onStudio && state.canRecognize, RecognizeKeys, onClick = controller::recognize),
                MenuItem(Res.string.translate, onStudio && state.canTranslate, TranslateKeys, onClick = controller::translate),
                MenuItem(
                    Res.string.recognize_and_translate,
                    onStudio && state.canRecognizeAndTranslate,
                    RecognizeAndTranslateKeys,
                    onClick = controller::recognizeAndTranslate,
                ),
                MenuItem(Res.string.cancel, onStudio && state.canCancel, CancelKeys, onClick = controller::cancelRecognition),
            ),
            imageItems(state, controller, view.preview, onStudio),
            listOfNotNull(playItem(state, view.sound, onStudio).takeIf { state.offersAudio }),
        ).filter { it.isNotEmpty() },
    )

private fun recordItem(state: AppState, recorder: RecordingController, onStudio: Boolean): MenuItem {
    val usable = onStudio && (state.canRecord || state.recording != null)
    return MenuItem(Res.string.record_or_stop, usable, RecordKeys, onClick = recorder::recordOrStop)
}

private fun playItem(state: AppState, sound: SoundState, onStudio: Boolean): MenuItem {
    val audio = (state.session.source as? Source.Audio)?.input
    return MenuItem(Res.string.play_or_pause, onStudio && sound.canPlay(audio), PlayKeys, onClick = sound::playOrPause)
}

private fun imageItems(state: AppState, controller: AppController, preview: PreviewState, onStudio: Boolean): List<MenuItem> {
    val image = (state.session.source as? Source.Image)?.input
    val shown = onStudio && preview.shows(image)
    return listOf(
        MenuItem(Res.string.zoom_in, shown, ZoomInKeys) { image?.let { preview.zoomBy(it, ZOOM_STEP) } },
        MenuItem(Res.string.zoom_out, shown, ZoomOutKeys) { image?.let { preview.zoomBy(it, 1 / ZOOM_STEP) } },
        MenuItem(Res.string.fit_image, shown, FitKeys, onClick = preview::fit),
        MenuItem(Res.string.turn_image, onStudio && state.canTurnImage, onClick = controller::turnImage),
    )
}

internal fun aboutMenu(state: AppState, controller: AppController, view: StudioView): Menu =
    Menu(
        Res.string.menu_about,
        listOf(
            listOf(
                MenuItem(Res.string.shortcuts_title, enabled = true, ShortcutsKeys) { view.showsShortcuts = true },
                MenuItem(Res.string.about_app, enabled = !state.busy) { controller.openSettings(SettingsPage.About) },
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
                is Outcome.Failure -> controller.showProblem(outcome.problem)
                null -> Unit
            }
        }
    }
}
