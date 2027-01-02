package com.glyphdraft.ui.studio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.ProgressBar
import com.glyphdraft.ui.ProgressCircle
import com.glyphdraft.ui.ScrollingColumn
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.reading_online
import com.glyphdraft.ui.resources.reading_text
import com.glyphdraft.ui.speechProgressLabel
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.translatingLine
import org.jetbrains.compose.resources.stringResource

internal val PaneShape = RoundedCornerShape(12.dp)
internal val AreaShape = RoundedCornerShape(8.dp)
private val TagShape = RoundedCornerShape(6.dp)
private val AreaPadding = 12.dp

/** One of the four parts of the screen. */
@Composable
internal fun Pane(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = PaneShape, modifier = modifier) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** The name of a pane with the [tags] that say what is in it, and what can be done with it at the end of the line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaneHead(title: String, tags: @Composable () -> Unit, actions: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
            tags()
        }
        Row { actions() }
    }
}

/** How much a [Tag] stands out. */
internal enum class TagTone { Plain, Good, Warning, Error }

/** A short fact about a text or a file. */
@Composable
internal fun Tag(text: String, tone: TagTone = TagTone.Plain) {
    val colors = MaterialTheme.colorScheme
    val (ground, ink) =
        when (tone) {
            TagTone.Plain -> Color.Transparent to colors.onSurfaceVariant
            TagTone.Good -> colors.secondaryContainer to colors.onSecondaryContainer
            TagTone.Warning -> colors.tertiary to colors.onTertiary
            TagTone.Error -> colors.error to colors.onError
        }
    Surface(
        shape = TagShape,
        color = ground,
        contentColor = ink,
        border = if (tone == TagTone.Plain) BorderStroke(1.dp, colors.outlineVariant) else null,
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

/**
 * A frame that takes the place left in a pane and scrolls what is higher; [content] gets the height that fills it. Hints
 * belong in here too: in a low window they would else leave no place for the text.
 */
@Composable
internal fun TextArea(modifier: Modifier, isOutput: Boolean = false, content: @Composable ColumnScope.(Dp) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = AreaShape,
        color = if (isOutput) colors.surfaceVariant else colors.surface,
        contentColor = colors.onSurface,
        border = if (isOutput) null else BorderStroke(1.dp, colors.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints {
            val free = maxHeight - AreaPadding * 2
            ScrollingColumn {
                Column(Modifier.padding(AreaPadding), verticalArrangement = Arrangement.spacedBy(AreaPadding)) { content(free) }
            }
        }
    }
}

@Composable
internal fun SmallText(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = textAlign,
        modifier = modifier,
    )
}

/** What the app is working on, in words; empty while it does nothing that fills a pane. */
@Composable
internal fun workLabel(state: AppState): String =
    when (state.activity) {
        Activity.Recognizing ->
            if (state.takesAudio) speechProgressLabel(state.speechProgress, state.hearsOnline) else readingLabel(state)
        Activity.Translating -> translatingLine(state.chosenTranslator)
        else -> ""
    }

@Composable
private fun readingLabel(state: AppState): String {
    val reader = state.nextReader
    return if (reader == null) stringResource(Res.string.reading_text) else stringResource(Res.string.reading_online, reader.name)
}

/** Takes the place of what a pane had while a step fills it: on a phone the old words would look like the new ones. */
@Composable
internal fun PaneBusy(state: AppState, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProgressCircle(state.speechProgress?.fraction?.takeIf { state.activity == Activity.Recognizing })
        SmallText(workLabel(state))
    }
}

/** The progress of [activity], in the pane that it fills; nothing while it does not run. */
@Composable
internal fun PaneProgress(state: AppState, activity: Activity) {
    if (state.activity != activity) {
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SmallText(workLabel(state))
        ProgressBar(state.speechProgress?.fraction?.takeIf { activity == Activity.Recognizing })
    }
}
