package com.glyphdraft.ui.phone

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.ImagePane
import com.glyphdraft.ui.PlayerPane
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.isolated
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.strip_folded
import com.glyphdraft.ui.resources.strip_open
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.studio.PageLines
import com.glyphdraft.ui.studio.TextPane
import org.jetbrains.compose.resources.stringResource

private val StripShape = RoundedCornerShape(8.dp)
private val ImageHeight = 130.dp
private val PlayerHeight = 124.dp

/** The least height that still shows the whole play button. */
private val LeastHeight = 72.dp

/** The height that the head of the text, a few of its lines and the fold line of the strip need together. */
private val TextNeeds = 236.dp

/** Beside the text, on a phone on its side. */
private val SideWidth = 280.dp
private val FoldedSideWidth = 140.dp

/** The least height of something to tap; less would leave a gap around the line. */
private val FoldHeight = 48.dp

/** The text, with the file that it is checked against above it, or beside it on a phone on its side. */
@Composable
internal fun TextTab(
    state: AppState,
    controller: AppController,
    preview: PreviewState,
    sound: SoundState,
    lines: PageLines,
    low: Boolean,
    typing: Boolean,
    modifier: Modifier,
) {
    val source = checkedSource(state, preview, sound)
    BoxWithConstraints(modifier) {
        val height = maxHeight
        // The text keeps its place among the children whether the strip shows or not, so the cursor stays in it.
        if (low) {
            Row(Modifier.fillMaxSize()) {
                if (source != null) {
                    SideStrip(source, state.stripOpen, typing, controller, preview, sound)
                }
                TextPane(state, controller, lines, Modifier.weight(1f).fillMaxHeight(), typing)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                if (source != null) {
                    TopStrip(source, state.stripOpen, height, controller, preview, sound)
                }
                TextPane(state, controller, lines, Modifier.weight(1f).fillMaxWidth(), typing)
            }
        }
    }
}

/**
 * The file to show with the text: the chosen one, if the text is from it or is the user's own. Beside a text of another
 * file it would mislead.
 */
private fun checkedSource(state: AppState, preview: PreviewState, sound: SoundState): Source? {
    val source = state.session.source ?: return null
    if (state.session.read != null && !state.session.textIsOfSource) {
        return null
    }

    val canShow = if (source is Source.Audio) sound.canShow else preview.canShow
    return source.takeIf { canShow }
}

@Composable
private fun TopStrip(
    source: Source,
    open: Boolean,
    tabHeight: Dp,
    controller: AppController,
    preview: PreviewState,
    sound: SoundState,
) {
    val full = if (source is Source.Audio) PlayerHeight else ImageHeight
    val shown = (tabHeight - TextNeeds).coerceIn(LeastHeight, full)
    StripFrame(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
        if (open) {
            Shown(source, preview, sound, Modifier.fillMaxWidth().height(shown))
        }
        FoldLine(source.name, open, controller)
    }
}

@Composable
private fun SideStrip(
    source: Source,
    open: Boolean,
    typing: Boolean,
    controller: AppController,
    preview: PreviewState,
    sound: SoundState,
) {
    val width = if (open) SideWidth else FoldedSideWidth
    StripFrame(Modifier.width(width).padding(start = 14.dp, top = 12.dp, bottom = 12.dp)) {
        if (open) {
            Shown(source, preview, sound, Modifier.fillMaxWidth().weight(1f))
        }
        // With the keyboard open there is so little height that the file needs all of it.
        if (!open || !typing) {
            FoldLine(source.name, open, controller)
        }
    }
}

@Composable
private fun StripFrame(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = StripShape,
        color = colors.surfaceVariant,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier,
    ) {
        Column(content = content)
    }
}

@Composable
private fun Shown(source: Source, preview: PreviewState, sound: SoundState, modifier: Modifier) {
    when (source) {
        is Source.Image -> ImagePane(source.input, preview, modifier)
        // A low strip scrolls instead of cutting the slider off.
        is Source.Audio ->
            Box(modifier, contentAlignment = Alignment.Center) {
                PlayerPane(source.input, sound, Modifier.verticalScroll(rememberScrollState()))
            }
    }
}

@Composable
private fun FoldLine(name: String, open: Boolean, controller: AppController) {
    val shownOrFolded = stringResource(if (open) Res.string.strip_open else Res.string.strip_folded)
    Surface(
        onClick = { controller.showStrip(!open) },
        modifier = Modifier.fillMaxWidth().semantics { stateDescription = shownOrFolded },
    ) {
        Row(
            modifier = Modifier.heightIn(min = FoldHeight).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                isolated(name),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(if (open) AppIcons.Up else AppIcons.Down, contentDescription = null)
        }
    }
}
