package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Recording
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.RecordingState
import com.glyphdraft.core.RunningRecording
import com.glyphdraft.engine.speech.Signals
import com.glyphdraft.engine.speech.floatsToPcm16
import com.glyphdraft.engine.speech.wavOf
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.readBytes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

private const val RATE = 16_000
private const val NAME = "Recording 2027-01-01 14-32.wav"

/** The recorder with a microphone that hears at the speed of the test's clock. */
@OptIn(ExperimentalCoroutinesApi::class)
class MicrophoneRecorderTest {
    /** Hears [sound], sample by sample of the clock, until it is [unplugged]. */
    private class Microphone(private val test: TestScope, var sound: (Int) -> Float) : OpenMicrophone {
        private val opened = test.testScheduler.currentTime
        private var taken = 0
        private var end = Int.MAX_VALUE
        var closed = false

        override val name = "Desk microphone"

        private val heard: Int get() = minOf(end, ((test.testScheduler.currentTime - opened) * RATE / 1000).toInt())

        fun unplug() {
            end = heard
        }

        override fun read(buffer: ByteArray): Int {
            val count = minOf(heard - taken, buffer.size / Short.SIZE_BYTES)
            val from = taken
            floatsToPcm16(FloatArray(count) { sound(from + it) }).copyInto(buffer)
            taken += count
            return count * Short.SIZE_BYTES
        }

        override fun close() {
            closed = true
        }
    }

    private val root: Path = Files.createTempDirectory("glyphdraft-recorder")
    private val recordings = root.resolve("recordings")
    private val logged = mutableListOf<String>()
    private val microphones = mutableListOf<Microphone>()
    private var refusal: Outcome.Failure? = null
    private var sound: (Int) -> Float = { it % 100 / 200f }
    private var freeBytes = Long.MAX_VALUE

    private val microphone: Microphone get() = microphones.single()

    @AfterTest
    fun cleanUp() {
        root.toFile().deleteRecursively()
    }

    private fun TestScope.recorder(whenOpened: Outcome.Failure? = null): MicrophoneRecorder {
        val input =
            object : SoundInput {
                override fun check(): Outcome<Unit> = refusal ?: Outcome.Success(Unit)

                override fun open(sampleRate: Int): Outcome<OpenMicrophone> {
                    assertEquals(RATE, sampleRate)
                    return whenOpened ?: Outcome.Success(Microphone(this@recorder, sound).also { microphones += it })
                }
            }
        val folder = RecordingFolder(recordings) { freeBytes }
        return MicrophoneRecorder(input, folder, StandardTestDispatcher(testScheduler)) { message, _ -> logged += message }
    }

    private suspend fun TestScope.started(): RunningRecording =
        assertIs<Outcome.Success<RunningRecording>>(recorder().start(NAME)).value

    private suspend fun RunningRecording.stopped(): Recording = assertIs<Outcome.Success<Recording>>(stop()).value

    private fun TestScope.pass(time: Duration) {
        testScheduler.advanceTimeBy(time)
        runCurrent()
    }

    private fun onlyFile(): Path = Files.walk(recordings).use { all -> all.filter { it.name == NAME }.toList() }.single()

    private fun foldersLeft(): Int = if (Files.exists(recordings)) Files.list(recordings).use { it.count() }.toInt() else 0

    @Test
    fun everySampleUntilStopIsInTheFile() =
        runTest {
            val running = started()
            pass(2.seconds)
            val state = running.state.value
            assertEquals("Desk microphone", state.microphone)
            assertTrue(state.duration in 1900.milliseconds..2.seconds, "${state.duration}")
            assertTrue(state.loudness in 0.8f..1f, "${state.loudness}")
            assertFalse(state.isSilent)

            pass(1230.milliseconds)
            val recording = running.stopped()

            assertEquals(3230.milliseconds, recording.duration)
            assertEquals(NAME, recording.audio.name)
            assertContentEquals(wavOf(FloatArray(RATE * 323 / 100, sound), RATE), onlyFile().readBytes())
            assertTrue(microphone.closed)
            assertEquals(recording, running.stopped())

            assertEquals(Outcome.Success(Unit), recording.delete())
            assertEquals(0, foldersLeft())
            assertEquals(emptyList(), logged)
        }

    @Test
    fun theListenerHearsWhatIsInTheFile() =
        runTest {
            val heard = mutableListOf<FloatArray>()
            val running = assertIs<Outcome.Success<RunningRecording>>(recorder().start(NAME) { heard += it }).value
            pass(1230.milliseconds)
            running.stopped()

            assertContentEquals(wavOf(Signals.join(heard), RATE), onlyFile().readBytes())
        }

    @Test
    fun aMicrophoneWithoutSoundIsToldOfUntilSoundComes() =
        runTest {
            sound = { 0f }
            val running = started()
            pass(4.seconds)
            assertFalse(running.state.value.isSilent)
            pass(1100.milliseconds)
            assertTrue(running.state.value.isSilent)
            assertEquals(0f, running.state.value.loudness)

            microphone.sound = { 0.1f }
            pass(200.milliseconds)
            assertFalse(running.state.value.isSilent)
            assertNull(running.state.value.end)
            running.stopped()
        }

    @Test
    fun aRecordingThatCannotGoOnEndsAndKeepsWhatItHas() =
        runTest {
            val causes =
                listOf(
                    RecordingProblem.MicrophoneLost to { microphones.last().unplug() },
                    RecordingProblem.DiskFull to { freeBytes = RecordingFolder.LEAST_FREE_BYTES - 1 },
                )
            for ((problem, happen) in causes) {
                freeBytes = Long.MAX_VALUE
                val running = started()
                pass(7.seconds)
                happen()
                pass(6.seconds)

                val end: RecordingState = running.state.value
                assertEquals(problem, end.end)
                assertTrue(microphones.last().closed, "$problem")
                assertTrue(logged.single().endsWith("$problem"), "$logged")
                logged.clear()

                val recording = running.stopped()
                assertTrue(recording.duration >= 7.seconds, "$problem: ${recording.duration}")
                assertEquals(end.duration, recording.duration)
                recording.delete()
            }
        }

    @Test
    fun nothingStaysBehindWhenARecordingCannotStart() =
        runTest {
            val blocked = Outcome.Failure(RecordingProblem.MicrophoneBlocked)
            refusal = blocked
            assertEquals(blocked, recorder().check())
            assertEquals(blocked, recorder().start(NAME))

            refusal = null
            freeBytes = RecordingFolder.LEAST_FREE_BYTES - 1
            assertEquals(Outcome.Failure(RecordingProblem.NoRoom), recorder().check())
            assertEquals(Outcome.Failure(RecordingProblem.NoRoom), recorder().start(NAME))

            freeBytes = Long.MAX_VALUE
            assertEquals(Outcome.Success(Unit), recorder().check())
            val taken = Outcome.Failure(RecordingProblem.MicrophoneTaken)
            assertEquals(taken, recorder(whenOpened = taken).start(NAME))

            assertEquals(0, foldersLeft())
            assertEquals(5, logged.size)
        }
}
