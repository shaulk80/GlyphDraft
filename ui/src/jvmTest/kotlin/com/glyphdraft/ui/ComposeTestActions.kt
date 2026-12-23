package com.glyphdraft.ui

import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.glyphdraft.ui.phone.OPTIONS_FOLDED
import com.glyphdraft.ui.phone.OPTIONS_OPEN
import com.glyphdraft.ui.phone.SETTINGS_LABEL
import com.glyphdraft.ui.state.SettingsPage
import com.glyphdraft.ui.state.WorkTab

internal const val WAIT_MILLIS = 5_000L

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.waitForText(text: String, substring: Boolean = false) {
    waitUntil(timeoutMillis = WAIT_MILLIS) { onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty() }
}

/** Clicks the clickable element showing [text]; a label of the same text elsewhere (a pack row) does not count. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.click(text: String) {
    onNode(hasText(text) and hasClickAction()).performClick()
}

/** Opens a tab of the phone. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openTab(tab: WorkTab) {
    onNode(hasText(tab.name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).performClick()
}

/** Unfolds the options of the phone; they stay unfolded when they are. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openOptions() {
    if (onAllNodes(hasStateDescription(OPTIONS_FOLDED)).fetchSemanticsNodes().isNotEmpty()) {
        onNode(hasStateDescription(OPTIONS_FOLDED)).performClick()
    }
}

/** Opens the list of the option that is [chosen] now. The language line may say the same words. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openOption(chosen: String) {
    openOptions()
    onNode(hasText(chosen) and hasClickAction() and !hasStateDescription(OPTIONS_OPEN)).performClick()
}

@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.chooseOption(chosen: String, other: String) {
    openOption(chosen)
    onNode(hasText(other) and hasClickAction()).performClick()
}

/** A phone has a sign for it, a computer the word. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.clickSettings() {
    onNode((hasText(SETTINGS_LABEL) or hasContentDescription(SETTINGS_LABEL)) and hasClickAction()).performClick()
}

/** Opens [page] of Settings from Home. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openSettings(page: SettingsPage) {
    clickSettings()
    click(runBlocking { getString(titleOf(page)) })
}

/** Goes back to Home from wherever the screen is; a phone has a page of Settings and their list to leave. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.backHome() {
    while (onAllNodes(hasText("← Back")).fetchSemanticsNodes().isNotEmpty()) {
        click("← Back")
    }
}

/** Types a key for the service on the page of the API keys and saves it. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.enterKey(serviceName: String) {
    onNodeWithContentDescription(keyFieldDescription(serviceName)).performScrollTo().performTextInput("secret-key")
    onNodeWithContentDescription(saveKeyDescription(serviceName)).performScrollTo().performClick()
    waitForText("API key saved.")
}

/** The English title of the block of start languages, by which tests know that the General page shows. */
internal const val START_LANGUAGES_TITLE = "Start with these languages"
