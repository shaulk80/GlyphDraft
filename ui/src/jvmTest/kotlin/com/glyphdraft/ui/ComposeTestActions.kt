package com.glyphdraft.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.glyphdraft.ui.state.SettingsPage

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

/** Opens [page] of Settings from Home. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.openSettings(page: SettingsPage) {
    click("Settings")
    click(titleOf(page))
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
