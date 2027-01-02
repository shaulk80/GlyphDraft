package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Language
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.auto_detect
import com.glyphdraft.ui.resources.dismiss
import com.glyphdraft.ui.resources.no_translation
import com.glyphdraft.ui.resources.undo
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Notice
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds

/** Widest the content grows; on a wide window it stays readable and centred. */
val ContentMaxWidth: Dp = 720.dp

/** In windows at least this wide the tabs of Settings get their full width. */
val WideLayoutMinWidth: Dp = 600.dp

private const val DISABLED_ALPHA = 0.6f

private val ShortNotice = 4.seconds
private val UndoNotice = 8.seconds
private val NoticeMargin = 24.dp

/** A button that opens a menu of [options]; [labelOf] names an option, also the selected one on the button. */
@Composable
internal fun <T> OptionDropdown(
    selected: T,
    options: List<T>,
    labelOf: @Composable (T) -> String,
    enabled: Boolean,
    onSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            shape = ButtonShape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = PaddingValues(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(labelOf(selected), modifier = Modifier.weight(1f))
            Icon(AppIcons.Down, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (option in options) {
                DropdownMenuItem(
                    text = { Text(labelOf(option)) },
                    onClick = {
                        expanded = false
                        onSelected(option)
                    },
                )
            }
        }
    }
}

/**
 * Dropdown over the languages of the model catalog ([AppState.languages]) plus "Auto-detect" (null). The marks of the
 * languages that need a download follow the models of [input].
 */
@Composable
fun LanguageDropdown(
    selected: Language?,
    state: AppState,
    enabled: Boolean,
    onSelected: (Language?) -> Unit,
    modifier: Modifier = Modifier,
    input: InputKind = InputKind.Image,
) {
    OptionDropdown(
        selected = selected,
        options = listOf<Language?>(null) + state.languages,
        labelOf = { if (it == null) stringResource(Res.string.auto_detect) else languageLabel(state, it, input) },
        enabled = enabled,
        onSelected = onSelected,
        modifier = modifier,
    )
}

/**
 * Dropdown over the languages the models can translate into ([AppState.targets]) plus "Don't translate" (null). With a
 * known [source] each entry says how that pair is translated (via English, download needed, experimental).
 */
@Composable
fun TargetDropdown(
    selected: Language?,
    source: Language?,
    state: AppState,
    enabled: Boolean,
    onSelected: (Language?) -> Unit,
    modifier: Modifier = Modifier,
) {
    OptionDropdown(
        selected = selected,
        options = listOf<Language?>(null) + state.targets,
        labelOf = { if (it == null) stringResource(Res.string.no_translation) else targetLabel(state, it, source) },
        enabled = enabled,
        onSelected = onSelected,
        modifier = modifier,
    )
}

/** An error or confirmation shown above the screen content until dismissed or the user navigates; "Undo" where it can be undone. */
@Composable
fun NoticeBanner(notice: Notice, onDismiss: () -> Unit, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    val colors =
        if (notice.isError) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        } else {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        }
    Card(colors = colors, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(textOf(notice.message), modifier = Modifier.weight(1f).padding(vertical = 12.dp))
            if (notice.undoable) {
                TextButton(onClick = onUndo) { Text(stringResource(Res.string.undo)) }
            }
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.dismiss)) }
        }
    }
}

/** The notice of the moment, if there is one, at the width of the content. */
@Composable
internal fun ScreenNotice(state: AppState, controller: AppController) {
    state.notice?.let { notice ->
        CenteredColumn { NoticeBanner(notice, onDismiss = controller::dismissNotice, onUndo = controller.edits::undo) }
    }
}

/**
 * [notice] over the work, so that nothing moves: a confirmation goes by itself, an error stays until it is dismissed.
 */
@Composable
internal fun PassingNotice(notice: Notice, controller: AppController, modifier: Modifier) {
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
        modifier = modifier.padding(NoticeMargin).widthIn(max = ContentMaxWidth),
    )
}

/** A bar across the width: filled up to [fraction] (0 to 1), or moving while the fraction is not known (null). */
@Composable
internal fun ProgressBar(fraction: Double?) {
    if (fraction == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(progress = { fraction.toFloat() }, modifier = Modifier.fillMaxWidth())
    }
}

/** A circle: closed up to [fraction] (0 to 1), or turning while the fraction is not known (null). */
@Composable
internal fun ProgressCircle(fraction: Double?) {
    if (fraction == null) {
        CircularProgressIndicator()
    } else {
        CircularProgressIndicator(progress = { fraction.toFloat() })
    }
}

/** Something the user should read before going on, set apart from the rest of the screen. */
@Composable
internal fun HintCard(text: String, action: @Composable () -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text)
            action()
        }
    }
}

/** A hint of one line with its [action] at the end, for where there is little height. */
@Composable
internal fun HintLine(text: String, action: @Composable () -> Unit = {}) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text, modifier = Modifier.weight(1f))
            action()
        }
    }
}

/** One choice of a group where exactly one is selected; a [note] under the label says more about it. */
@Composable
internal fun RadioOption(label: String, selected: Boolean, onSelect: () -> Unit, note: String? = null, enabled: Boolean = true) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
                .alpha(if (enabled) 1f else DISABLED_ALPHA),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        Column(Modifier.padding(start = 8.dp)) {
            Text(label)
            if (note != null) {
                Text(note, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** Points on to what a row opens. Drawn only; the row itself says what it does. */
@Composable
internal fun Chevron(modifier: Modifier = Modifier) {
    Text("›", style = MaterialTheme.typography.titleLarge, modifier = modifier.clearAndSetSemantics {})
}

/** [content] that scrolls when it is higher than the place it has, with a scrollbar where the platform shows one. */
@Composable
internal fun ScrollingColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val scrollState = rememberScrollState()
    Box(modifier) {
        Column(Modifier.fillMaxSize().verticalScroll(scrollState)) { content() }
        if (scrollState.canScrollForward || scrollState.canScrollBackward) {
            VerticalScrollIndicator(scrollState, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}

/** Centres [content] and limits its width to [ContentMaxWidth]. */
@Composable
fun CenteredColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            content()
        }
    }
}
