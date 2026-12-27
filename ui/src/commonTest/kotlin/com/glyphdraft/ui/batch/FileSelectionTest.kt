package com.glyphdraft.ui.batch

import kotlin.test.Test
import kotlin.test.assertEquals

class FileSelectionTest {
    private val shown = listOf("a", "b", "c", "d", "e")

    private class Click(val id: String, val adds: Boolean = false, val reaches: Boolean = false)

    private fun after(vararg clicks: Click): Set<String> =
        clicks.fold(FileSelection()) { selection, click -> selection.clicked(click.id, shown, click.adds, click.reaches) }.ids

    @Test
    fun aClickSelectsAsInAFileManager() {
        val cases =
            listOf(
                after(Click("b"), Click("d")) to setOf("d"),
                after(Click("b"), Click("d", adds = true)) to setOf("b", "d"),
                after(Click("b"), Click("d", adds = true), Click("b", adds = true)) to setOf("d"),
                after(Click("b"), Click("d", reaches = true)) to setOf("b", "c", "d"),
                // The other way round, and from the same start again.
                after(Click("d"), Click("e", reaches = true), Click("b", reaches = true)) to setOf("b", "c", "d"),
                // Nothing was clicked before.
                after(Click("c", reaches = true)) to setOf("c"),
            )

        for ((selected, expected) in cases) {
            assertEquals(expected, selected)
        }
    }

    @Test
    fun aButtonOfASelectedFileIsAboutAllSelectedFiles() {
        val selection = FileSelection(setOf("a", "c"))

        assertEquals(setOf("a", "c"), selection.with("c"))
        assertEquals(setOf("b"), selection.with("b"))
        assertEquals(setOf("c"), selection.without(setOf("a", "b")).ids)
    }
}
