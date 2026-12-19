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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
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
import com.glyphdraft.ui.ContentMaxWidth
import com.glyphdraft.ui.FileDropHost
import com.glyphdraft.ui.LocalFieldTarget
import com.glyphdraft.ui.MainButton
import com.glyphdraft.ui.NoticeBanner
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.RECOGNIZE_AND_TRANSLATE_LABEL
import com.glyphdraft.ui.SettingsScreen
import com.glyphdraft.ui.TRANSLATE_LABEL
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.Notice
import com.glyphdraft.ui.state.Screen
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val ShortNotice = 4.seconds
private val UndoNotice = 8.seconds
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
    val menus = studioMenus(state, controller, view, onExit)
    CompositionLocalProvider(LocalFieldTarget provides view.fields, LocalMinimumInteractiveComponentSize provides MouseTarget) {
        KeyCatcher(
            onKey = { view.menuBar.onKey(it, menus) || view.menuBar.runShortcut(it, menus) || leaveSettings(it, state, controller) },
            modifier = fileDropArea(fileDrop, controller, view),
        ) {
            MenuBar(menus, view.menuBar)
            if (state.screen == Screen.Settings) {
                SettingsHead(state, controller)
                SettingsScreen(state, controller, version)
            } else {
                ActionBar(state, controller)
                Box(Modifier.weight(1f)) {
                    Panes(state, controller, view)
                    state.notice?.let { StudioNotice(it, controller, Modifier.align(Alignment.BottomCenter)) }
                }
            }
        }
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

/** The steps of the work, the way to stop one, and Settings. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionBar(state: AppState, controller: AppController) {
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
                MainButton(RECOGNIZE_LABEL, controller::recognize, enabled = state.canRecognize, icons = listOf(AppIcons.Recognize))
            }
            KeyTip(TranslateKeys) {
                MainButton(TRANSLATE_LABEL, controller::translate, enabled = state.canTranslate, icons = listOf(AppIcons.Translate))
            }
            KeyTip(RecognizeAndTranslateKeys) {
                MainButton(
                    RECOGNIZE_AND_TRANSLATE_LABEL,
                    controller::recognizeAndTranslate,
                    enabled = state.canRecognizeAndTranslate,
                    icons = listOf(AppIcons.Recognize, AppIcons.Translate),
                )
            }
            if (state.canCancel) {
                OutlinedAction("Cancel", controller::cancelRecognition, Modifier.padding(start = 12.dp), icon = AppIcons.Stop)
                SmallText(workLabel(state).orEmpty())
            }
        }
        TextAction("Settings", { controller.openSettings() }, enabled = !state.busy, icon = AppIcons.Gear)
    }
}

/** Shows the keys of a button while the mouse is over it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyTip(shortcut: Shortcut, button: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(shortcut.label) } },
        state = rememberTooltipState(),
        focusable = false,
        content = button,
    )
}

@Composable
private fun Panes(state: AppState, controller: AppController, view: StudioView) {
    SplitPanes(
        Orientation.Horizontal,
        view.leftShare,
        "Source and text",
        Modifier.fillMaxSize().padding(start = Edge, end = Edge, bottom = Edge),
        first = { column ->
            SplitPanes(
                Orientation.Vertical,
                view.sourceShare,
                "Source and options",
                column,
                first = { SourcePane(state, controller, view.fileIsOver, it) },
                second = { OptionsPane(state, controller, it) },
            )
        },
        second = { column ->
            SplitPanes(
                Orientation.Vertical,
                view.textShare,
                "Text and translation",
                column,
                first = { TextPane(state, controller, view, it) },
                second = { TranslationPane(state, controller, it) },
            )
        },
    )
}

/** Lies over the panes, so that they do not move. A confirmation goes by itself; an error stays until it is dismissed. */
@Composable
private fun StudioNotice(notice: Notice, controller: AppController, modifier: Modifier) {
    LaunchedEffect(notice) {
        if (!notice.isError) {
            delay(if (notice.undoable) UndoNotice else ShortNotice)
            controller.dismissNotice()
        }
    }
    NoticeBanner(
        notice,
        onDismiss = controller::dismissNotice,
        onUndo = controller.edits::undo,
        modifier = modifier.padding(24.dp).widthIn(max = ContentMaxWidth),
    )
}

@Composable
private fun SettingsHead(state: AppState, controller: AppController) {
    Row(
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainButton("Back", controller::back, enabled = !state.busy, icons = listOf(AppIcons.Back))
        Text("Settings", style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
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
