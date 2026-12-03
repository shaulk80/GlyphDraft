package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.SpeechManifest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/** What needs no model; [SpeechBaselineTest] reads with the real ones. */
class OnDeviceSpeechRecognizerTest {
    @Test
    fun withoutASpeechModelTheAudioIsNotEvenOpened() {
        val models = Files.createTempDirectory("no-speech-models")
        val recognizer = OnDeviceSpeechRecognizer(FileModelCatalog(SpeechManifest.packs, models), JvmAudioDecoder())
        val audio = AudioInput("talk.wav", null) { error("opened") }

        val outcome = runBlocking { recognizer.recognize(audio, null) }

        assertEquals(Outcome.Failure(OnDeviceSpeechRecognizer.NOT_INSTALLED), outcome)
        Files.delete(models)
    }
}
