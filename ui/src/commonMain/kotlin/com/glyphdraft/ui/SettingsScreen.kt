package com.glyphdraft.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.about_summary
import com.glyphdraft.ui.resources.auto_detect
import com.glyphdraft.ui.resources.keys_summary
import com.glyphdraft.ui.resources.no_translation
import com.glyphdraft.ui.resources.on_this_device
import com.glyphdraft.ui.resources.place_online
import com.glyphdraft.ui.resources.settings_about
import com.glyphdraft.ui.resources.settings_api_keys
import com.glyphdraft.ui.resources.settings_general
import com.glyphdraft.ui.resources.settings_reading
import com.glyphdraft.ui.resources.settings_speech
import com.glyphdraft.ui.resources.settings_title
import com.glyphdraft.ui.resources.settings_translation
import com.glyphdraft.ui.resources.theme_summary
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.offeredSettingsPages
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val TabsWidth: Dp = 210.dp
private val NarrowTabsWidth: Dp = 132.dp
private val OverviewRowMinHeight: Dp = 64.dp
private val TabShape = RoundedCornerShape(10.dp)
private val PageShape = RoundedCornerShape(12.dp)

internal fun titleOf(page: SettingsPage): StringResource =
    when (page) {
        SettingsPage.Overview -> Res.string.settings_title
        SettingsPage.General -> Res.string.settings_general
        SettingsPage.Reading -> Res.string.settings_reading
        SettingsPage.Speech -> Res.string.settings_speech
        SettingsPage.Translation -> Res.string.settings_translation
        SettingsPage.ApiKeys -> Res.string.settings_api_keys
        SettingsPage.About -> Res.string.settings_about
    }

/** A [step] is called as the page of its settings. */
internal fun titleOf(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.settings_reading
        OnlineStep.Speech -> Res.string.settings_speech
        OnlineStep.Translation -> Res.string.settings_translation
    }

/** The pages of Settings: tabs beside the open page on a computer; on a phone a list, and each page on a screen of its own. */
@Composable
fun SettingsScreen(state: AppState, controller: AppController, version: String) {
    Column(Modifier.fillMaxSize()) {
        // Above the scrolling page, so that it shows also when the button that caused it is far down.
        ScreenNotice(state, controller)
        if (state.layout == AppLayout.Pc) {
            TabbedSettings(state, controller, version)
        } else {
            // Keyed, so that each page opens at its top.
            key(state.settingsPage) {
                ScrollingColumn { CenteredColumn { SettingsPageContent(state, controller, version) } }
            }
        }
    }
}

@Composable
private fun TabbedSettings(state: AppState, controller: AppController, version: String) {
    BoxWithConstraints {
        val tabsWidth = if (maxWidth < WideLayoutMinWidth) NarrowTabsWidth else TabsWidth
        Row(Modifier.fillMaxSize().padding(end = 10.dp, bottom = 10.dp)) {
            SettingsTabs(state, controller, Modifier.width(tabsWidth))
            key(state.settingsPage) {
                ScrollingColumn(Modifier.weight(1f).fillMaxHeight().clip(PageShape).background(MaterialTheme.colorScheme.surface)) {
                    Column(
                        modifier = Modifier.widthIn(max = ContentMaxWidth).padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        Text(
                            stringResource(titleOf(state.settingsPage)),
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.semantics { heading() },
                        )
                        SettingsPageContent(state, controller, version)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabs(state: AppState, controller: AppController, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxHeight().verticalScroll(rememberScrollState()).selectableGroup().padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (page in state.offeredSettingsPages) {
            SettingsTab(stringResource(titleOf(page)), selected = page == state.settingsPage) { controller.showSettingsPage(page) }
        }
    }
}

@Composable
private fun SettingsTab(title: String, selected: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        title,
        color = if (selected) colors.onSecondaryContainer else colors.onSurface,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(TabShape)
                .background(if (selected) colors.secondaryContainer else Color.Transparent)
                .selectable(selected = selected, role = Role.Tab, onClick = onSelect)
                .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

@Composable
private fun SettingsPageContent(state: AppState, controller: AppController, version: String) {
    when (state.settingsPage) {
        SettingsPage.Overview -> SettingsOverview(state, controller, version)
        SettingsPage.General -> GeneralSettings(state, controller)
        SettingsPage.Reading -> StepSettings(OnlineStep.Reading, state, controller)
        SettingsPage.Speech -> StepSettings(OnlineStep.Speech, state, controller)
        SettingsPage.Translation -> StepSettings(OnlineStep.Translation, state, controller)
        SettingsPage.ApiKeys -> ApiKeySettings(state, controller)
        SettingsPage.About -> AboutSettings(state, version)
    }
}

/** The phone's list of pages; under each what is set there, so that it is seen without opening the page. */
@Composable
private fun SettingsOverview(state: AppState, controller: AppController, version: String) {
    Column {
        for (page in state.offeredSettingsPages) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button) { controller.showSettingsPage(page) }
                        .heightIn(min = OverviewRowMinHeight)
                        .padding(vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(titleOf(page)))
                    Text(summaryOf(page, state, version), style = MaterialTheme.typography.bodySmall)
                }
                Chevron(Modifier.padding(horizontal = 8.dp))
            }
            HorizontalDivider()
        }
    }
}

@Composable
internal fun summaryOf(page: SettingsPage, state: AppState, version: String): String =
    when (page) {
        SettingsPage.Overview -> ""
        SettingsPage.General -> generalSummary(state)
        SettingsPage.Reading -> placeSummary(OnlineStep.Reading, state)
        SettingsPage.Speech -> placeSummary(OnlineStep.Speech, state)
        SettingsPage.Translation -> placeSummary(OnlineStep.Translation, state)
        SettingsPage.ApiKeys -> keysSummary(state)
        SettingsPage.About -> stringResource(Res.string.about_summary, version)
    }

@Composable
private fun generalSummary(state: AppState): String {
    val settings = state.settings
    val from = settings.defaultLanguage?.let { nameOf(it) } ?: stringResource(Res.string.auto_detect).lowercase()
    val to = settings.defaultTarget?.let { nameOf(it) } ?: stringResource(Res.string.no_translation).lowercase()
    return stringResource(Res.string.theme_summary, stringResource(nameOf(settings.theme)).lowercase(), from, to)
}

@Composable
private fun placeSummary(step: OnlineStep, state: AppState): String {
    val service = state.onlineServices.firstOrNull { it.id == state.chosenServiceId(step) }
    return if (service == null) stringResource(Res.string.on_this_device) else stringResource(Res.string.place_online, service.name)
}

@Composable
private fun keysSummary(state: AppState): String {
    val stored = state.onlineServices.count { state.keys[it.id] == KeyStatus.Stored }
    return stringResource(Res.string.keys_summary, stored, state.onlineServices.size)
}
