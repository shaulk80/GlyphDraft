package com.glyphdraft.engine.playback

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.TestModels
import com.glyphdraft.engine.speech.AudioBytes
import com.glyphdraft.engine.speech.PcmBlock
import com.glyphdraft.engine.speech.PcmSource
import com.glyphdraft.engine.speech.Signals
import com.glyphdraft.engine.speech.fileAudioInput
import com.glyphdraft.engine.speech.toneWav
import com.glyphdraft.engine.speech.wavOf
import java.io.File
import java.nio.file.Files
import javax.sound.sampled.AudioFormat
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The sound from any place of a file must be the very samples that reading from the start gives there. */
class SoundFileTest {
    private fun input(name: String, content: AudioBytes, size: Int) = AudioInput(name, size.toLong()) { Outcome.Success(content) }

    private fun open(name: String, content: AudioBytes, size: Int): SoundFile =
        assertIs<Outcome.Success<SoundFile>>(SoundFile.open(input(name, content, size)), name).value

    private class Sound(val samples: FloatArray, val sampleRate: Int, val channels: Int)

    private fun read(file: SoundFile, from: Duration, samples: Int = Int.MAX_VALUE): Sound {
        val source = assertIs<Outcome.Success<PcmSource>>(file.from(from)).value
        val pieces = mutableListOf<FloatArray>()
        var rate = 0
        var channels = 0
        while (pieces.sumOf { it.size } < samples) {
            val block = assertIs<Outcome.Success<PcmBlock?>>(source.read()).value ?: break
            pieces += block.samples
            rate = block.sampleRate
            channels = block.channels
        }
        source.close()
        return Sound(Signals.join(pieces), rate, channels)
    }

    private fun mp3(name: String): ByteArray = File(TestModels.fixtures, "audio/$name").readBytes()

    /** The same second of sound many times over; without a tag the frames just follow each other. */
    private fun repeated(name: String, times: Int): ByteArray {
        val second = mp3(name)
        return ByteArray(second.size * times) { second[it % second.size] }
    }

    @Test
    fun theSoundFromAnyPlaceIsTheSoundOfTheWholeFileThere() {
        val cases =
            listOf(
                "long-mono.mp3" to repeated("tone-48k-mono.mp3", 12),
                "long-stereo.mp3" to repeated("tone-44k-stereo.mp3", 12),
                "variable.mp3" to mp3("tone-44k-tagged.mp3"),
                "stereo.wav" to toneWav(44_100, 2, AudioFormat.Encoding.PCM_SIGNED, 16),
                "deep.wav" to toneWav(48_000, 1, AudioFormat.Encoding.PCM_SIGNED, 24),
                "phone.wav" to toneWav(8_000, 1, AudioFormat.Encoding.ULAW, 8),
            )
        for ((name, bytes) in cases) {
            open(name, AudioBytes(bytes), bytes.size).use { file ->
                val whole = read(file, Duration.ZERO)
                val length = assertNotNull(file.duration, name)
                assertEquals(length.inWholeMilliseconds, whole.samples.size * 1000L / whole.channels / whole.sampleRate, name)

                for (part in listOf(0.001, 0.2, 0.37, 0.5, 0.81, 0.99)) {
                    val from = length * part
                    val rest = read(file, from).samples
                    val start = whole.samples.size - rest.size
                    val place = start.toDouble() / whole.channels / whole.sampleRate
                    assertTrue(abs(place - from.inWholeMicroseconds / 1e6) < 0.0002, "$name at $from starts at $place s")
                    assertContentEquals(whole.samples.copyOfRange(start, whole.samples.size), rest, "$name from $from")
                }

                // The length is rounded to a nanosecond, which can leave one sample.
                assertTrue(read(file, length + 1.minutes).samples.size <= whole.channels, name)
            }
        }
    }

    /** An hour must not be read through for each jump. */
    @Test
    fun aJumpReadsOnlyWhatIsPlayed() {
        val cases =
            listOf(
                "long.mp3" to repeated("tone-48k-mono.mp3", 600),
                "long.wav" to wavOf(FloatArray(8_000 * 600), 8_000),
            )
        for ((name, bytes) in cases) {
            val content = AudioBytes(bytes)
            open(name, content, bytes.size).use { file ->
                val before = content.bytesRead
                read(file, 590.seconds, samples = 1)
                assertTrue(content.bytesRead - before < 100_000, "$name: ${content.bytesRead - before} bytes")
            }
            assertTrue(content.closed, name)
        }
    }

    @Test
    fun aFileThatCannotBePlayedSaysWhyAndIsClosed() {
        val cases =
            listOf(
                "tone.m4a" to AudioProblem.OtherKind("tone.m4a", "M4A/MP4", listOf("WAV", "MP3")),
                "tone-22k-mono.mp3" to AudioProblem.Mp3RateTooLow("tone-22k-mono.mp3", sampleRate = 22_050, lowest = 32_000),
            )
        for ((name, problem) in cases) {
            val bytes = mp3(name)
            val content = AudioBytes(bytes)
            assertEquals(Outcome.Failure(problem), SoundFile.open(input(name, content, bytes.size)))
            assertTrue(content.closed, name)
        }
    }

    @Test
    fun theFileCanBeDeletedWhileItIsOpen() {
        val path = Files.createTempFile("glyphdraft-sound", ".wav")
        Files.write(path, toneWav(8_000, 1, AudioFormat.Encoding.PCM_SIGNED, 16))
        assertIs<Outcome.Success<SoundFile>>(SoundFile.open(fileAudioInput(path.toFile()))).value.use { file ->
            assertTrue(Files.deleteIfExists(path))
            assertEquals(4_000, read(file, 500.milliseconds).samples.size)
        }
    }
}
