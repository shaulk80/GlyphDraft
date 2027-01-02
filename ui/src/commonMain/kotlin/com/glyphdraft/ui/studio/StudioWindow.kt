package com.glyphdraft.ui.studio

import androidx.compose.foundation.background
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.batch.BatchController
import com.glyphdraft.ui.batch.BatchDialog
import com.glyphdraft.ui.batch.BatchKeys
import com.glyphdraft.ui.batch.BatchScreen
import com.glyphdraft.ui.batch.BatchState
import com.glyphdraft.ui.batch.batchMenus
import com.glyphdraft.ui.batch.rememberShown
import com.glyphdraft.ui.batch.runLabel
import com.glyphdraft.ui.FileDropHost
import com.glyphdraft.ui.LocalFieldTarget
import com.glyphdraft.ui.MainButton
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.PassingNotice
import com.glyphdraft.ui.SettingsScreen
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.Tip
import com.glyphdraft.ui.isRightToLeft
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.back
import com.glyphdraft.ui.resources.batch_back_to_files
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.divider_source_options
import com.glyphdraft.ui.resources.divider_source_text
import com.glyphdraft.ui.resources.divider_text_translation
import com.glyphdraft.ui.resources.recognize
import com.glyphdraft.ui.resources.recognize_and_translate
import com.glyphdraft.ui.resources.settings_title
import com.glyphdraft.ui.resources.translate
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.Screen
import org.jetbrains.compose.resources.stringResource

private val Edge = 10.dp

/** The least height of what can be clicked: a mouse needs less than a finger. */
private val MouseTarget = 32.dp

/**
 * The window of a computer: the menu bar, and below it the studio or Settings. [onExit] closes the app; files can be
 * dropped on the window with a [fileDrop].
 */
@Composable
internal fun StudioWindow(
    state: AppState,
    controller: AppController,
    version: String,
    view: StudioView,
    fileDrop: FileDropHost?,
    onExit: () -> Unit,
) {
    val batch = controller.batch
    val shown = batch?.let { rememberShown(it, state) }
    val menus =
        if (batch != null && shown != null && state.showsBatch) {
            batchMenus(shown, controller, batch, view, onExit)
        } else {
            studioMenus(state, controller, view, onExit)
        }
    val rightToLeft = isRightToLeft()
    CompositionLocalProvider(LocalFieldTarget provides view.fields, LocalMinimumInteractiveComponentSize provides MouseTarget) {
        KeyCatcher(
            onKey = { view.menuBar.onKey(it, menus, rightToLeft) || view.menuBar.runShortcut(it, menus, inField = view.typesName) || leaveSettings(it, state, controller) },
            modifier = fileDropArea(fileDrop, controller, view),
        ) {
            MenuBar(menus, view.menuBar)
            if (state.screen == Screen.Settings) {
                SettingsHead(state, controller)
                SettingsScreen(state, controller, version)
            } else {
                val showsBatch = batch != null && shown != null && state.showsBatch
                if (!showsBatch) {
                    ActionBar(state, controller) { WayToBatch(shown?.list, batch) }
                }
                Box(Modifier.weight(1f)) {
                    if (showsBatch) {
                        BatchScreen(shown, controller, batch, view, Modifier.fillMaxSize())
                    } else {
                        Panes(state, controller, view)
                    }
                    state.notice?.let { PassingNotice(it, controller, Modifier.align(Alignment.BottomCenter)) }
                }
            }
        }
        if (batch != null && shown != null) {
            BatchDialog(shown.view.question, state, batch::answer)
        }
        controller.recording?.let { RecordingDialog(state.recordingQuestion, state, it::answer) }
        if (view.showsShortcuts) {
            ShortcutsDialog(menus, onClose = { view.showsShortcuts = false })
        }
    }
}

@Composable
private fun fileDropArea(host: FileDropHost?, controller: AppController, view: StudioView): Modifier {
    if (host == null) {
        return Modifier
    }

    val target = remember(host, controller, view) { FileDropTarget(host, controller, view) }
    return Modifier.dragAndDropTarget(target::accepts, target)
}

/** Esc leaves Settings. */
private fun leaveSettings(event: KeyEvent, state: AppState, controller: AppController): Boolean {
    if (event.key != Key.Escape || state.screen != Screen.Settings) {
        return false
    }

    if (event.type == KeyEventType.KeyDown) {
        controller.back()
    }
    return true
}

/** Leads back to a list of files that is there, and says how far a run over it is. */
@Composable
private fun WayToBatch(list: BatchState?, batch: BatchController?) {
    if (batch == null || list == null || list.entries.isEmpty()) {
        return
    }

    KeyTip(BatchKeys) {
        OutlinedAction(stringResource(Res.string.batch_back_to_files), batch::open, Modifier.padding(start = 12.dp), icon = AppIcons.Files)
    }
    runLabel(list)?.let { SmallText(it) }
}

/** The steps of the work, the way to stop one, [more] beside them, and Settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionBar(state: AppState, controller: AppController, more: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            KeyTip(RecognizeKeys) {
                MainButton(
                    stringResource(Res.string.recognize),
                    controller::recognize,
                    enabled = state.canRecognize,
                    icons = listOf(AppIcons.Recognize),
                )
            }
            KeyTip(TranslateKeys) {
                MainButton(
                    stringResource(Res.string.translate),
                    controller::translate,
                    enabled = state.canTranslate,
                    icons = listOf(AppIcons.Translate),
                )
            }
            KeyTip(RecognizeAndTranslateKeys) {
                MainButton(
                    stringResource(Res.string.recognize_and_translate),
                    controller::recognizeAndTranslate,
                    enabled = state.canRecognizeAndTranslate,
                    icons = listOf(AppIcons.Recognize, AppIcons.Translate),
                )
            }
            if (state.canCancel) {
                OutlinedAction(
                    stringResource(Res.string.cancel),
                    controller::cancelRecognition,
                    Modifier.padding(start = 12.dp),
                    icon = AppIcons.Stop,
                )
                SmallText(workLabel(state))
            }
            val recording = state.recording
            val recorder = controller.recording
            if (recording != null && recorder != null) {
                StopRecording(recording, recorder, Modifier.padding(start = 12.dp))
            }
            more()
        }
        TextAction(stringResource(Res.string.settings_title), { controller.openSettings() }, enabled = !state.busy, icon = AppIcons.Gear)
    }
}

/** Shows the keys of a button while the mouse is over it. */
@Composable
internal fun KeyTip(shortcut: Shortcut, button: @Composable () -> Unit) {
    Tip(shortcut.label, button)
}

@Composable
private fun Panes(state: AppState, controller: AppController, view: StudioView) {
    SplitPanes(
        Orientation.Horizontal,
        view.leftShare,
        stringResource(Res.string.divider_source_text),
        Modifier.fillMaxSize().padding(start = Edge, end = Edge, bottom = Edge),
        first = { column ->
            SplitPanes(
                Orientation.Vertical,
                view.sourceShare,
                stringResource(Res.string.divider_source_options),
                column,
                first = { SourcePane(state, controller, view, it) },
                second = { OptionsPane(state, controller, it) },
            )
        },
        second = { column ->
            SplitPanes(
                Orientation.Vertical,
                view.textShare,
                stringResource(Res.string.divider_text_translation),
                column,
                first = { pane ->
                    val recording = state.recording
                    if (recording == null) {
                        TextPane(state, controller, view.lines, pane)
                    } else {
                        LiveTextPane(recording, state, controller, pane)
                    }
                },
                second = { TranslationPane(state, controller, it) },
            )
        },
    )
}

@Composable
private fun SettingsHead(state: AppState, controller: AppController) {
    Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainButton(stringResource(Res.string.back), controller::back, enabled = !state.busy, icons = listOf(AppIcons.Back))
        Text(
            stringResource(Res.string.settings_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/**
 * Shows [content] in a column that sees every key before the parts of it do. Keys go where the focus is, so the column
 * takes it whenever nothing in it has it.
 */
@Composable
private fun KeyCatcher(onKey: (KeyEvent) -> Boolean, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val focus = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(hasFocus) {
        if (!hasFocus) {
            focus.requestFocus()
        }
    }
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .onPreviewKeyEvent(onKey)
                .focusRequester(focus)
                .onFocusChanged { hasFocus = it.hasFocus }
                .focusable(),
        content = content,
    )
}
