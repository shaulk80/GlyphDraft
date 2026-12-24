package com.glyphdraft.ui

import com.glyphdraft.ui.state.KeyStatus
import com.glyphdraft.ui.state.OnlineStep
import kotlin.test.Test
import kotlin.test.assertEquals

/** The texts that differ by step or by key, each a sentence of its own: the right one has to be chosen. */
class StepTextsTest {
    @Test
    fun eachStepNamesWhatItSends() {
        val cases = mapOf(OnlineStep.Reading to "image", OnlineStep.Speech to "audio", OnlineStep.Translation to "text")

        for ((step, sent) in cases) {
            assertEquals("Leaves this device: the $sent is sent to Beta.", leavesDeviceNote(step, "Beta"))
            assertEquals("What Beta does with the $sent", termsTitle(step, "Beta"))
        }
    }

    @Test
    fun theStateOfAKeyIsSaidWithTheStepsThatUseIt() {
        val both = listOf(OnlineStep.Reading, OnlineStep.Translation)
        val cases =
            listOf(
                Triple(null, emptyList(), "Looking for a stored key… Not used by any step now."),
                Triple(KeyStatus.Stored, listOf(OnlineStep.Speech), "A key is stored. Used for: Speech."),
                Triple(KeyStatus.Missing, both, "No key is stored. Used for: Reading, Translation."),
                Triple(KeyStatus.Unreadable, emptyList(), "The stored key cannot be read. Enter it again. Not used by any step now."),
            )

        assertEquals(cases.map { it.third }, cases.map { (status, steps) -> keyLine(status, steps) })
    }

    @Test
    fun theUseOfAKeyNamesItsService() {
        val cases =
            mapOf(
                null to "Looking for a stored key…",
                KeyStatus.Stored to "Your key for Beta is used.",
                KeyStatus.Missing to "No key for Beta is stored.",
                KeyStatus.Unreadable to "The stored key for Beta cannot be read.",
            )

        for ((status, text) in cases) {
            assertEquals(text, keyUseLine("Beta", status))
        }
    }
}
