package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Recording
import com.glyphdraft.core.RunningRecording
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.JvmAudioDecoder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.DurationUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking

/**
 * Records for `GLYPHDRAFT_MICROPHONE_SECONDS` seconds from the microphone of this computer and deletes the recording;
 * only its length and loudness are printed. Without the variable it does nothing. Run it only when the owner agrees.
 */
class RealMicrophoneTest {
    @Test
    fun theMicrophoneOfThisComputerIsRecorded() {
        val seconds = System.getenv("GLYPHDRAFT_MICROPHONE_SECONDS")?.toIntOrNull() ?: return
        val root = Files.createTempDirectory("glyphdraft-microphone")
        val log = { message: String, cause: Throwable? -> println("log: $message $cause") }
        val recorder = MicrophoneRecorder(JavaSoundInput(MicrophoneSettings.ofThisSystem(log)), RecordingFolder(root), log = log)
        try {
            runBlocking {
                val running = assertIs<Outcome.Success<RunningRecording>>(recorder.start("check.wav")).value
                repeat(seconds) {
                    delay(1000)
                    println(running.state.value)
                }
                assertNull(running.state.value.end)
                val recording = assertIs<Outcome.Success<Recording>>(running.stop()).value
                println("recorded ${recording.duration}, peak ${peakIn(recording)}")
                assertEquals(seconds.toDouble(), recording.duration.toDouble(DurationUnit.SECONDS), absoluteTolerance = 1.0)
                assertEquals(Outcome.Success(Unit), recording.delete())
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    /** Read as the speech recognizer reads it. */
    private fun peakIn(recording: Recording): Float =
        assertIs<Outcome.Success<AudioSamples>>(JvmAudioDecoder().open(recording.audio)).value.use { sound ->
            generateSequence { assertIs<Outcome.Success<FloatArray>>(sound.read()).value.takeIf { it.isNotEmpty() } }.maxOf(::peakOf)
        }
}
