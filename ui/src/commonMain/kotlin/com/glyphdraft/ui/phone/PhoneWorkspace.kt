package com.glyphdraft.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.PassingNotice
import com.glyphdraft.ui.PreviewState
import com.glyphdraft.ui.SoundState
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.settings_title
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.WorkTab
import com.glyphdraft.ui.studio.PageLines
import com.glyphdraft.ui.studio.TranslationPane
import org.jetbrains.compose.resources.stringResource

/** A phone on its side is lower than this; tabs and language line then share the row on top. */
private val LowHeight = 480.dp

private val LanguageLineWidth = 300.dp

/** While the options are unfolded the middle scrolls, so the tab needs a height of its own. */
private val PaneHeight = 480.dp
private val LowPaneHeight = 270.dp

/**
 * Home of a phone: the source, the text and the translation under a tab each. The language line on top unfolds the options
 * in place, and the buttons of the steps stay at the bottom.
 */
@Composable
internal fun PhoneWorkspace(state: AppState, controller: AppController, preview: PreviewState, sound: SoundState) {
    val typing = isKeyboardOpen()
    // Measured without the keyboard, which takes height from an upright phone too.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val low = maxHeight < LowHeight
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            if (!low) {
                TitleRow(state, controller)
            } else if (!typing) {
                LowTopRow(state, controller)
            }
            Box(Modifier.weight(1f)) {
                Middle(state, controller, low, typing) { SelectedTab(state, controller, preview, sound, low, typing, it) }
                state.notice?.let { PassingNotice(it, controller, Modifier.align(Alignment.BottomCenter)) }
            }
            if (!typing) {
                BottomBar(state, controller)
            }
        }
    }
}

/** While the user types, whatever is not the text makes room for it. */
@Composable
private fun isKeyboardOpen(): Boolean {
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    val open by remember(keyboard, density) { derivedStateOf { keyboard.getBottom(density) > 0 } }
    return open
}

@Composable
private fun TitleRow(state: AppState, controller: AppController) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 4.dp)) {
        Text("GlyphDraft", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
        SettingsButton(state, controller)
    }
}

@Composable
private fun LowTopRow(state: AppState, controller: AppController) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 4.dp)) {
        WorkTabs(state, controller, Modifier.weight(1f))
        LanguageLine(state, controller, Modifier.width(LanguageLineWidth).padding(horizontal = 8.dp), isLow = true)
        SettingsButton(state, controller)
    }
}

@Composable
private fun SettingsButton(state: AppState, controller: AppController) {
    IconButton(onClick = { controller.openSettings() }, enabled = !state.busy) {
        Icon(AppIcons.Gear, contentDescription = stringResource(Res.string.settings_title))
    }
}

/**
 * Everything between the title and the buttons at the bottom. It scrolls only while the options are unfolded; the tabs then
 * stop at its top. [tab] always has the same place in here, so that a text field in it keeps the focus.
 */
@Composable
private fun Middle(state: AppState, controller: AppController, low: Boolean, typing: Boolean, tab: @Composable (Modifier) -> Unit) {
    val open = state.optionsOpen && !typing
    val scroll = rememberScrollState()
    var heightAboveTabs by remember { mutableIntStateOf(0) }
    LaunchedEffect(open) { scroll.scrollTo(0) }
    Column(Modifier.fillMaxSize().then(if (open) Modifier.verticalScroll(scroll) else Modifier)) {
        Column(Modifier.onSizeChanged { heightAboveTabs = it.height }) {
            if (!low && !typing) {
                LanguageLine(state, controller, Modifier.padding(horizontal = 12.dp))
            }
            if (open) {
                UnfoldedOptions(state, controller)
            }
        }
        if (!low) {
            val stopped = Modifier.zIndex(1f).offset { IntOffset(0, if (open) (scroll.value - heightAboveTabs).coerceAtLeast(0) else 0) }
            WorkTabs(state, controller, stopped)
        }
        tab(if (open) Modifier.height(if (low) LowPaneHeight else PaneHeight) else Modifier.weight(1f))
    }
}

/** Each tab keeps the place it was scrolled to while another one shows. */
@Composable
private fun SelectedTab(
    state: AppState,
    controller: AppController,
    preview: PreviewState,
    sound: SoundState,
    low: Boolean,
    typing: Boolean,
    modifier: Modifier,
) {
    val tabs = rememberSaveableStateHolder()
    val lines = remember { PageLines() }
    Box(modifier) {
        tabs.SaveableStateProvider(state.tab.name) {
            val whole = Modifier.fillMaxSize()
            when (state.tab) {
                WorkTab.Source -> SourceTab(state, controller, preview, sound, low, whole)
                WorkTab.Text -> TextTab(state, controller, preview, sound, lines, low, typing, whole)
                WorkTab.Translation -> TranslationPane(state, controller, whole)
            }
        }
    }
}
