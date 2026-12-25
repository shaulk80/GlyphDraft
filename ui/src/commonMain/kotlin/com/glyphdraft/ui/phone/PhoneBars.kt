package com.glyphdraft.ui.phone

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.MainButton
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.asEntry
import com.glyphdraft.ui.nameOf
import com.glyphdraft.ui.rememberCopier
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.auto_detect
import com.glyphdraft.ui.resources.cancel
import com.glyphdraft.ui.resources.choose_language
import com.glyphdraft.ui.resources.copy_translation
import com.glyphdraft.ui.resources.done
import com.glyphdraft.ui.resources.from_to
import com.glyphdraft.ui.resources.no_translation
import com.glyphdraft.ui.resources.on_this_device
import com.glyphdraft.ui.resources.options_folded
import com.glyphdraft.ui.resources.options_open
import com.glyphdraft.ui.resources.recognize
import com.glyphdraft.ui.resources.recognize_and_translate
import com.glyphdraft.ui.resources.sends_note
import com.glyphdraft.ui.resources.source_title
import com.glyphdraft.ui.resources.text_title
import com.glyphdraft.ui.resources.translate
import com.glyphdraft.ui.resources.translate_again
import com.glyphdraft.ui.resources.translation_outdated
import com.glyphdraft.ui.resources.translation_title
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.WorkTab
import com.glyphdraft.ui.studio.Options
import com.glyphdraft.ui.studio.SmallText
import com.glyphdraft.ui.studio.leavingData
import com.glyphdraft.ui.studio.workLabel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val LineShape = RoundedCornerShape(12.dp)
private val OpenLineShape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
private val OptionsShape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
private val TabHeight = 46.dp
private val DotSize = 9.dp
private val BarMinHeight = 64.dp

/** The languages of the next step, and whether something leaves the phone. It unfolds the options and folds them again. */
@Composable
internal fun LanguageLine(state: AppState, controller: AppController, modifier: Modifier = Modifier, isLow: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val open = state.optionsOpen
    val shownOrFolded = stringResource(if (open) Res.string.options_open else Res.string.options_folded)
    Surface(
        onClick = { controller.showOptions(!open) },
        shape = if (open && !isLow) OpenLineShape else LineShape,
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        modifier = modifier.fillMaxWidth().semantics { stateDescription = shownOrFolded },
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                // On its side the phone has no height for a second line of either.
                val mostLines = if (isLow) 1 else Int.MAX_VALUE
                Text(languagesLabel(state), fontWeight = FontWeight.SemiBold, maxLines = mostLines, overflow = TextOverflow.Ellipsis)
                Text(
                    placeLabel(state),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = mostLines,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(if (open) AppIcons.Up else AppIcons.Down, contentDescription = null)
        }
    }
}

@Composable
private fun languagesLabel(state: AppState): String {
    val from = state.language?.let { nameOf(it).asEntry() } ?: stringResource(Res.string.auto_detect)
    if (state.targets.isEmpty()) {
        return from
    }

    val to = state.target?.let { nameOf(it).asEntry() } ?: stringResource(Res.string.no_translation)
    return stringResource(Res.string.from_to, from, to)
}

@Composable
private fun placeLabel(state: AppState): String {
    val leaving = leavingData(state)
    return if (leaving == null) stringResource(Res.string.on_this_device) else stringResource(Res.string.sends_note, leaving)
}

@Composable
internal fun UnfoldedOptions(state: AppState, controller: AppController) {
    Surface(
        shape = OptionsShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    ) {
        Options(state, controller)
    }
}

private fun titleOf(tab: WorkTab): StringResource =
    when (tab) {
        WorkTab.Source -> Res.string.source_title
        WorkTab.Text -> Res.string.text_title
        WorkTab.Translation -> Res.string.translation_title
    }

@Composable
internal fun WorkTabs(state: AppState, controller: AppController, modifier: Modifier) {
    PrimaryTabRow(selectedTabIndex = state.tab.ordinal, modifier = modifier) {
        for (tab in WorkTab.entries) {
            Tab(
                selected = tab == state.tab,
                onClick = { controller.showTab(tab) },
                modifier = Modifier.heightIn(min = TabHeight),
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(titleOf(tab)), fontWeight = FontWeight.SemiBold)
                    if (tab == WorkTab.Translation && state.session.isOutdated) {
                        OutdatedDot()
                    }
                }
            }
        }
    }
}

@Composable
private fun OutdatedDot() {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(Res.string.translation_outdated)
    Box(
        Modifier
            .size(DotSize)
            .background(colors.tertiary, CircleShape)
            .border(1.dp, colors.onTertiary, CircleShape)
            .semantics { contentDescription = description },
    )
}

/**
 * In the head of the text while the keyboard is open, which hides the buttons at the bottom: the way out of typing, and
 * the translation without that detour.
 */
@Composable
internal fun TypingActions(state: AppState, controller: AppController) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val stopTyping = {
        focus.clearFocus()
        keyboard?.hide()
    }
    TextAction(stringResource(Res.string.done), { stopTyping() })
    if (state.target != null) {
        MainButton(
            stringResource(Res.string.translate),
            {
                stopTyping()
                controller.translate()
            },
            enabled = state.canTranslate,
        )
    }
}

/** What can be done next in the open tab; while a step runs, how far it is and the way to stop it. */
@Composable
internal fun BottomBar(state: AppState, controller: AppController) {
    Column {
        HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = BarMinHeight).height(IntrinsicSize.Min).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.canCancel) {
                SmallText(workLabel(state), Modifier.weight(1f))
                OutlinedAction(stringResource(Res.string.cancel), controller::cancelRecognition, icon = AppIcons.Stop)
            } else if (state.tab == WorkTab.Source) {
                RecognizeButtons(state, controller)
            } else {
                TranslateButton(state, controller)
            }
        }
    }
}

@Composable
private fun RowScope.RecognizeButtons(state: AppState, controller: AppController) {
    // Beside the longer button it is as wide as its word, which a narrow phone would else break in two, and as high as
    // that button, whose words may take two lines.
    MainButton(
        stringResource(Res.string.recognize),
        controller::recognize,
        if (state.target == null) Modifier.weight(1f) else Modifier.fillMaxHeight(),
        enabled = state.canRecognize,
        icons = listOf(AppIcons.Recognize),
    )
    if (state.target != null) {
        MainButton(
            stringResource(Res.string.recognize_and_translate),
            controller::recognizeAndTranslate,
            Modifier.weight(1f),
            enabled = state.canRecognizeAndTranslate,
            icons = listOf(AppIcons.Recognize, AppIcons.Translate),
        )
    }
}

/** The next step for the text: a language to translate into, the translation, or the use of a translation that is up to date. */
@Composable
private fun RowScope.TranslateButton(state: AppState, controller: AppController) {
    val wide = Modifier.weight(1f)
    val translation = state.session.translation
    if (state.target == null && state.targets.isNotEmpty()) {
        MainButton(stringResource(Res.string.choose_language), { controller.showOptions(true) }, wide)
    } else if (state.tab == WorkTab.Translation && translation != null && state.isTranslated) {
        val copy = rememberCopier(controller)
        MainButton(stringResource(Res.string.copy_translation), { copy(translation.text) }, wide, icons = listOf(AppIcons.Copy))
    } else {
        val label = if (state.session.isOutdated) Res.string.translate_again else Res.string.translate
        MainButton(stringResource(label), controller::translate, wide, enabled = state.canTranslate, icons = listOf(AppIcons.Translate))
    }
}

/** True when the text has a translation that is up to date and in the language chosen now. */
private val AppState.isTranslated: Boolean get() = !session.isOutdated && session.translation?.to == target
