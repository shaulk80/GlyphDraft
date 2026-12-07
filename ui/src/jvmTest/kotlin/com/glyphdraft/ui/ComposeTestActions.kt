package com.glyphdraft.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick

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
