package com.glyphdraft.engine.recording

import kotlin.test.Test
import kotlin.test.assertEquals

class MicrophoneSettingsTest {
    /** What the system answers differs from computer to computer; that it can be asked must not. */
    @Test
    fun theSystemCanBeAsked() {
        val logged = mutableListOf<String>()
        val settings = MicrophoneSettings.ofThisSystem { message, cause -> logged += "$message: $cause" }

        println("microphone: ${settings.defaultName()}, blocked: ${settings.isBlocked()}, ${JavaSoundInput(settings).check()}")

        assertEquals(emptyList(), logged)
    }
}
