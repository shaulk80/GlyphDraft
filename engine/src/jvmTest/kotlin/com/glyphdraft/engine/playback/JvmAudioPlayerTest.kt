package com.glyphdraft.engine.playback

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PlayerState
import com.glyphdraft.core.Problem
import com.glyphdraft.engine.speech.AudioBytes
import com.glyphdraft.engine.speech.wavOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val RATE = 8_000

/** The player with a sound output that plays at the speed of the test's clock. */
@OptIn(ExperimentalCoroutinesApi::class)
class JvmAudioPlayerTest {
    /** Holds 300 ms, like the real one. */
    private class Line(private val test: TestScope, private val frameBytes: Int) : SoundLine {
        val sound = mutableListOf<Byte>()
        private val opened = test.testScheduler.currentTime
        private var drained = false
        var closed = false

        private val written: Long get() = sound.size.toLong() / frameBytes

        override val framesPlayed: Long
            get() = if (drained) written else minOf(written, (test.testScheduler.currentTime - opened) * RATE / 1000)

        override fun write(sound: ByteArray, offset: Int): Int {
            val room = (RATE * 3 / 10 - (written - framesPlayed)).toInt() * frameBytes
            val count = minOf(room, sound.size - offset)
            this.sound += sound.copyOfRange(offset, offset + count).asList()
            return count
        }

        override fun drain() {
            drained = true
        }

        override fun close() {
            closed = true
        }
    }

    private val lines = mutableListOf<Line>()
    private val channelCounts = mutableListOf<Int>()
    private var refusal: Outcome.Failure? = null
    private val logged = mutableListOf<String>()

    private fun TestScope.player(): JvmAudioPlayer {
        val output =
            SoundOutput { _, channels ->
                channelCounts += channels
                refusal ?: Outcome.Success(Line(this, channels * Short.SIZE_BYTES).also { lines += it })
            }
        return JvmAudioPlayer(output, StandardTestDispatcher(testScheduler)) { message, _ -> logged += message }
    }

    private fun wav(name: String, seconds: Int): AudioInput {
        val bytes = wavOf(FloatArray(RATE * seconds) { it % 100 / 200f }, RATE)
        return AudioInput(name, bytes.size.toLong()) { Outcome.Success(AudioBytes(bytes)) }
    }

    private fun TestScope.pass(time: Duration) {
        testScheduler.advanceTimeBy(time)
        runCurrent()
    }

    private fun assertNear(expected: Duration, state: PlayerState) {
        assertTrue((state.position - expected).absoluteValue <= 150.milliseconds, "at ${state.position}, not $expected")
    }

    @Test
    fun itPlaysPausesAndGoesOnWhereItWasPaused() =
        runTest {
            val player = player()
            val talk = wav("talk.wav", 10)
            player.load(talk)
            runCurrent()
            assertEquals(PlayerState(talk, isReady = true, duration = 10.seconds), player.state.value)

            player.play()
            pass(3.seconds)
            assertTrue(player.state.value.isPlaying)
            assertNear(3.seconds, player.state.value)

            player.pause()
            pass(5.seconds)
            assertFalse(player.state.value.isPlaying)
            assertEquals(3.seconds, player.state.value.position)
            assertTrue(lines.single().closed)

            player.play()
            pass(1.seconds)
            assertNear(4.seconds, player.state.value)
            // The second line starts with the sample that was due, not with what the first one held ready.
            assertEquals(wavOf(floatArrayOf(RATE * 3 % 100 / 200f), RATE).takeLast(2), lines.last().sound.take(2))
            player.close()
            runCurrent()
            assertTrue(lines.last().closed)
        }

    @Test
    fun aJumpKeepsItPlayingOrPausedAndStaysInTheFile() =
        runTest {
            val player = player()
            player.load(wav("talk.wav", 10))
            player.seekTo(6.seconds)
            runCurrent()
            assertEquals(6.seconds, player.state.value.position)
            assertFalse(player.state.value.isPlaying)
            assertTrue(lines.isEmpty())

            player.play()
            pass(1.seconds)
            player.seekTo((-5).seconds)
            pass(1.seconds)
            assertTrue(player.state.value.isPlaying)
            assertNear(1.seconds, player.state.value)

            player.pause()
            player.seekTo(99.seconds)
            runCurrent()
            assertEquals(10.seconds, player.state.value.position)
            player.close()
        }

    @Test
    fun atTheEndItGoesBackToTheStart() =
        runTest {
            val player = player()
            player.load(wav("talk.wav", 2))
            player.play()
            pass(3.seconds)
            assertEquals(Duration.ZERO to false, player.state.value.position to player.state.value.isPlaying)
            assertEquals(2 * RATE * Short.SIZE_BYTES, lines.single().sound.size)

            player.play()
            pass(1.seconds)
            assertNear(1.seconds, player.state.value)
            player.close()
        }

    @Test
    fun anotherFileStopsTheFirstAndTheSameOneChangesNothing() =
        runTest {
            val player = player()
            val first = wav("first.wav", 10)
            player.load(first)
            player.play()
            pass(2.seconds)
            player.load(first)
            pass(1.seconds)
            assertTrue(player.state.value.isPlaying)
            assertNear(3.seconds, player.state.value)

            val second = wav("second.wav", 5)
            player.load(second)
            runCurrent()
            assertEquals(PlayerState(second, isReady = true, duration = 5.seconds), player.state.value)
            assertTrue(lines.single().closed)
            player.close()
        }

    @Test
    fun aFileThatCannotBePlayedSaysWhyAndPlayDoesNothing() =
        runTest {
            val player = player()
            player.load(AudioInput("notes.wav", 5) { Outcome.Success(AudioBytes("notes".encodeToByteArray())) })
            player.play()
            runCurrent()

            val state = player.state.value
            assertContains(assertNotNull(state.problem).toString(), "\"notes.wav\" is not an audio file")
            assertFalse(state.isReady || state.isPlaying)
            assertEquals(1, logged.size)
            player.close()
        }

    @Test
    fun withoutASoundOutputItSaysSoAndTheNextTryCanWork() =
        runTest {
            val player = player()
            refusal = Outcome.Failure("No sound here.")
            player.load(wav("talk.wav", 10))
            player.seekTo(4.seconds)
            player.play()
            runCurrent()
            val refused = player.state.value
            assertEquals(Problem.Other("No sound here."), refused.problem)
            assertTrue(refused.isReady && !refused.isPlaying)
            assertEquals(4.seconds, refused.position)

            refusal = null
            player.play()
            pass(1.seconds)
            assertNull(player.state.value.problem)
            assertNear(5.seconds, player.state.value)
            player.close()
        }
}
