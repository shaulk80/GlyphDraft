package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.ocr.TestModels
import java.io.File
import javax.sound.sampled.AudioFormat
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit

/**
 * The desktop decoder on files of every format: WAV made here, MP3 and the refused formats from `fixtures/audio` (one
 * second of a 440 Hz tone each, see the README there).
 */
class JvmAudioDecoderTest {
    private val decoder = JvmAudioDecoder()

    private fun input(name: String, content: AudioBytes, size: Int): AudioInput =
        AudioInput(name, size.toLong()) { Outcome.Success(content) }

    private fun input(name: String, bytes: ByteArray): AudioInput = input(name, AudioBytes(bytes), bytes.size)

    private fun fixture(name: String): ByteArray = File(TestModels.fixtures, "audio/$name").readBytes()

    private class Decoded(val duration: Duration?, val samples: FloatArray)

    private fun decode(audio: AudioInput): Decoded {
        val opened = decoder.open(audio)
        val samples = assertIs<Outcome.Success<AudioSamples>>(opened, "$opened").value

        return samples.use { Decoded(it.duration, Signals.readAll(it)) }
    }

    private fun assertTone(decoded: Decoded, amplitude: Float, case: String) {
        val middle = Signals.middle(decoded.samples)
        val frequency = Signals.frequency(middle, AudioSamples.SAMPLE_RATE)
        val level = Signals.level(middle)
        assertTrue(abs(frequency - TONE) < 3.0, "$case: $frequency Hz")
        assertTrue(abs(level - amplitude * SINE_LEVEL) < amplitude * 0.05, "$case: level $level")
    }

    @Test
    fun wavFilesOfEveryEncodingBecomeTheSoundOfTheModels() {
        val signed = AudioFormat.Encoding.PCM_SIGNED
        val cases =
            listOf(
                Triple(16_000, 1, signed to 16),
                Triple(44_100, 2, signed to 16),
                Triple(48_000, 1, signed to 24),
                Triple(22_050, 1, signed to 32),
                Triple(8_000, 1, AudioFormat.Encoding.PCM_UNSIGNED to 8),
                Triple(32_000, 2, AudioFormat.Encoding.PCM_FLOAT to 32),
                Triple(8_000, 1, AudioFormat.Encoding.ULAW to 8),
                Triple(8_000, 1, AudioFormat.Encoding.ALAW to 8),
            )
        for ((rate, channels, format) in cases) {
            val case = "$rate Hz, $channels channels, ${format.first} ${format.second} bit"

            val decoded = decode(input("tone.wav", toneWav(rate, channels, format.first, format.second)))

            assertEquals(AudioSamples.SAMPLE_RATE, decoded.samples.size, case)
            assertEquals(1.seconds, decoded.duration, case)
            assertTone(decoded, 0.5f, case)
        }
    }

    @Test
    fun mp3FilesBecomeTheSoundOfTheModels() {
        val cases =
            listOf(
                "tone-48k-mono.mp3" to FIXTURE_AMPLITUDE,
                // `ffmpeg` makes two channels of the mono tone with 3 dB less in each.
                "tone-44k-stereo.mp3" to FIXTURE_AMPLITUDE * SINE_LEVEL.toFloat(),
                "tone-44k-tagged.mp3" to FIXTURE_AMPLITUDE,
            )
        for ((name, amplitude) in cases) {
            val decoded = decode(input(name, fixture(name)))

            // An encoder adds a little silence at both ends: whole frames of 1152 samples.
            val seconds = decoded.samples.size.toDouble() / AudioSamples.SAMPLE_RATE
            assertTrue(seconds in 1.0..1.1, "$name: $seconds s")
            val declared = assertNotNull(decoded.duration, name).toDouble(DurationUnit.SECONDS)
            assertTrue(abs(declared - seconds) < 0.05, "$name: declared $declared s, got $seconds s")
            assertTone(decoded, amplitude, name)
        }
    }

    @Test
    fun theFormatIsToldByTheContentAndNotByTheName() {
        val decoded = decode(input("really-an-mp3.wav", fixture("tone-48k-mono.mp3")))

        assertTone(decoded, FIXTURE_AMPLITUDE, "MP3 named .wav")
    }

    @Test
    fun aCutOffFileGivesTheSoundThatIsThere() {
        val cases = listOf("cut.wav" to toneWav(16_000, 1, AudioFormat.Encoding.PCM_SIGNED, 16), "cut.mp3" to fixture("tone-48k-mono.mp3"))
        for ((name, whole) in cases) {
            val decoded = decode(input(name, whole.copyOf(whole.size / 2)))

            val seconds = decoded.samples.size.toDouble() / AudioSamples.SAMPLE_RATE
            assertTrue(seconds in 0.4..0.6, "$name: $seconds s")
        }
    }

    @Test
    fun bytesBetweenAndAfterTheFramesAreLeftOut() {
        val whole = fixture("tone-48k-mono.mp3")
        val middle = whole.size / 2
        val junk = ByteArray(300) { 0xFF.toByte() }
        val trailer = "TAG".encodeToByteArray() + ByteArray(125)

        val decoded = decode(input("junk.mp3", whole.copyOf(middle) + junk + whole.copyOfRange(middle, whole.size) + trailer))

        val seconds = decoded.samples.size.toDouble() / AudioSamples.SAMPLE_RATE
        assertTrue(seconds in 0.9..1.1, "$seconds s")
    }

    @Test
    fun whatCannotBeReadIsRefusedAndSaysWhatCan() {
        val cases =
            listOf(
                Triple("tone.m4a", fixture("tone.m4a"), "M4A/MP4"),
                Triple("tone.ogg", fixture("tone.ogg"), "Ogg"),
                Triple("tone.flac", fixture("tone.flac"), "FLAC"),
                Triple("voice.aac", byteArrayOf(-1, -15, 80, -128, 0, 0), "AAC"),
                Triple("notes.txt", "Not a sound.".encodeToByteArray(), null),
                Triple("empty.wav", ByteArray(0), null),
            )
        for ((name, bytes, kind) in cases) {
            val content = AudioBytes(bytes)

            val outcome = decoder.open(input(name, content, bytes.size))

            val readable = listOf("WAV", "MP3")
            val problem = if (kind == null) AudioProblem.UnknownKind(name, readable) else AudioProblem.OtherKind(name, kind, readable)
            assertEquals(Outcome.Failure(problem), outcome)
            assertTrue(content.closed, "$name was not closed")
        }
    }

    @Test
    fun aBrokenFileIsAFailureThatNamesIt() {
        val cases =
            listOf(
                Triple("header-only.wav", "RIFF\u0000\u0000\u0000\u0000WAVE".encodeToByteArray(), AudioProblem::WavUnreadable),
                Triple("text.mp3", "Not a sound, whatever the name says.".encodeToByteArray(), AudioProblem::Damaged),
                Triple("tag-only.mp3", "ID3".encodeToByteArray() + byteArrayOf(3, 0, 0, 0, 0, 0, 0), AudioProblem::Damaged),
            )
        for ((name, bytes, problemOf) in cases) {
            val content = AudioBytes(bytes)

            val outcome = decoder.open(input(name, content, bytes.size))

            assertEquals(problemOf(name), assertIs<Outcome.Failure>(outcome, name).problem)
            assertTrue(content.closed, "$name was not closed")
        }
    }

    @Test
    fun anMp3BelowTheRatesOfTheLibraryIsRefused() {
        val outcome = decoder.open(input("low.mp3", fixture("tone-22k-mono.mp3")))

        assertEquals(Outcome.Failure(AudioProblem.Mp3RateTooLow("low.mp3", sampleRate = 22_050, lowest = 32_000)), outcome)
    }

    @Test
    fun aFileThatStopsBeingReadableIsAFailure() {
        val cases =
            listOf(
                Triple("gone.wav", toneWav(16_000, 1, AudioFormat.Encoding.PCM_SIGNED, 16), FileProblem.Unreadable("gone.wav", "the disk is gone")),
                Triple("gone.mp3", fixture("tone-48k-mono.mp3"), AudioProblem.Damaged("gone.mp3")),
            )
        for ((name, bytes, problem) in cases) {
            val content = AudioBytes(bytes, failFrom = bytes.size / 2)

            val failure =
                when (val opened = decoder.open(input(name, content, bytes.size))) {
                    is Outcome.Failure -> opened
                    is Outcome.Success -> opened.value.use { firstFailure(it) }
                }

            assertEquals(problem, assertNotNull(failure, "$name read to the end").problem)
            assertTrue(content.closed, "$name was not closed")
        }
    }

    private fun firstFailure(audio: AudioSamples): Outcome.Failure? {
        while (true) {
            when (val read = audio.read()) {
                is Outcome.Failure -> return read
                is Outcome.Success -> if (read.value.isEmpty()) return null
            }
        }
    }

    @Test
    fun aFileOnDiskIsReadAndAMissingOneIsAFailure() {
        val decoded = decode(fileAudioInput(File(TestModels.fixtures, "audio/tone-48k-mono.mp3")))
        assertTone(decoded, FIXTURE_AMPLITUDE, "from disk")

        val missing = decoder.open(fileAudioInput(File(TestModels.fixtures, "audio/none.wav")))

        assertEquals(FileProblem.NotOpened("none.wav"), assertIs<Outcome.Failure>(missing).problem)
    }

    @Test
    fun theSpeechFixturesAreReadWhole() {
        val clips = SpeechClips.load(SpeechClips.repositoryFolder)
        for (clip in clips) {
            val decoded = decode(fileAudioInput(clip.audio))

            // 16 kHz, mono, 16 bit after a header of 44 bytes.
            assertEquals((clip.audio.length() - 44) / 2, decoded.samples.size.toLong(), clip.name)
        }
    }

    private companion object {
        const val SINE_LEVEL = 0.7071

        /** What `ffmpeg`'s sine source makes. */
        const val FIXTURE_AMPLITUDE = 0.125f
    }
}
