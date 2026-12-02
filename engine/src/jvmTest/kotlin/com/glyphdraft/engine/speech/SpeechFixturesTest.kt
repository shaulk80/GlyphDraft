package com.glyphdraft.engine.speech

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The rules every speech fixture keeps (README next to them); no models needed. The clips are public, so the format
 * check also makes sure that a recorder left no tag (title, software, place) in the file: only the plain header.
 */
class SpeechFixturesTest {
    private val clips = SpeechClips.loadAll()

    @Test
    fun theManifestAndTheFolderListTheSameClips() {
        assertTrue(clips.isNotEmpty(), "the manifest is empty")
        assertEquals(clips.map { it.name }.distinct(), clips.map { it.name }, "a clip is listed twice")

        for (folder in listOfNotNull(SpeechClips.repositoryFolder, SpeechClips.privateFolder)) {
            val extra = if (folder == SpeechClips.repositoryFolder) listOf("README.md") else emptyList()
            val listed = clips.filter { it.folder == folder }.flatMap { listOf(it.audio.name, it.expected.name) } + SpeechClips.MANIFEST + extra
            assertEquals(listed.sorted(), folder.list().orEmpty().sorted(), folder.path)
        }
    }

    @Test
    fun theRepositoryHoldsNoRecordingOfAPerson() {
        val real = SpeechClips.load(SpeechClips.repositoryFolder).filter { it.source == Source.REAL }

        assertTrue(real.isEmpty(), "a real voice must stay out of the repository (keep it in ${SpeechClips.PRIVATE_FOLDER_VARIABLE}): ${real.map { it.name }}")
    }

    @Test
    fun everyClipHasItsTextAndASmallPlainWav() {
        val problems = clips.flatMap { clip -> problemsOf(clip).map { "${clip.name}: $it" } }

        assertTrue(problems.isEmpty(), problems.joinToString("\n"))
    }

    @Test
    fun theWavCheckAcceptsThePlainFormat() {
        assertEquals(emptyList(), wavProblems(wav(), minSeconds = 1, maxSeconds = 2))
    }

    @Test
    fun theWavCheckRejectsWhatIsNotPlain() {
        val cases =
            mapOf(
                "a rate of 44100" to wav(rate = 44_100),
                "stereo" to wav(channels = 2),
                "8 bit" to wav(bits = 8),
                "a tag after the data" to wav(trailer = byteArrayOf(1, 2, 3, 4)),
                "a length that does not match the file" to wav(declaredData = 10),
                "too short" to wav(seconds = 0.5),
                "too long" to wav(seconds = 3.0),
            )

        for ((what, bytes) in cases) {
            assertTrue(wavProblems(bytes, minSeconds = 1, maxSeconds = 2).isNotEmpty(), "accepted $what")
        }
    }

    private fun problemsOf(clip: SpeechClip): List<String> {
        val problems = ArrayList<String>()
        val isSilence = clip.recording == Recording.SILENCE
        if (isSilence != (clip.language == null)) {
            problems.add("the language is none exactly for a clip of silence")
        }

        if (clip.language != null && !clip.name.startsWith("${clip.language.code}-")) {
            problems.add("the name does not start with the language code")
        }

        val text = clip.expected.readText(Charsets.UTF_8)
        if (isSilence && text.isNotEmpty()) {
            problems.add("the text of a clip of silence is not empty")
        }

        if (!isSilence && text.isBlank()) {
            problems.add("the expected text is empty")
        }

        if (text.contains("[pause]")) {
            problems.add("the expected text still has the [pause] marker")
        }

        val minSeconds = if (isSilence) SILENCE_SECONDS else MIN_SECONDS
        val maxSeconds = if (isSilence) SILENCE_SECONDS else MAX_SECONDS
        problems.addAll(wavProblems(clip.audio.readBytes(), minSeconds, maxSeconds))

        return problems
    }

    /** What is wrong with [file] as a fixture: anything but 16 kHz, mono, 16 bit PCM with a 44 byte header and nothing after the data. */
    private fun wavProblems(file: ByteArray, minSeconds: Int, maxSeconds: Int): List<String> {
        if (file.size < HEADER_BYTES) {
            return listOf("the file is shorter than a WAV header")
        }

        val header = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
        val problems = ArrayList<String>()
        fun tag(at: Int) = String(file, at, 4, Charsets.US_ASCII)

        if (tag(0) != "RIFF" || tag(8) != "WAVE" || tag(12) != "fmt " || tag(36) != "data") {
            problems.add("not a plain WAV: the chunks are not RIFF, WAVE, fmt and data in a row")
        }

        val format = header.getShort(20).toInt()
        val channels = header.getShort(22).toInt()
        val rate = header.getInt(24)
        val bits = header.getShort(34).toInt()
        if (format != PCM || channels != 1 || rate != RATE || bits != BITS) {
            problems.add("not 16 kHz mono 16 bit PCM (format $format, $channels channels, $rate Hz, $bits bit)")
        }

        val dataBytes = header.getInt(40)
        if (dataBytes != file.size - HEADER_BYTES || header.getInt(4) != file.size - 8) {
            problems.add("the lengths in the header do not match the file (a tag or extra data after the audio?)")
        }

        val seconds = (file.size - HEADER_BYTES) / (RATE * BITS / 8.0)
        if (seconds < minSeconds || seconds > maxSeconds) {
            problems.add("the clip is %.1f s, outside %d to %d s".format(seconds, minSeconds, maxSeconds))
        }

        if (file.size > MAX_BYTES) {
            problems.add("the file has ${file.size} bytes, more than $MAX_BYTES")
        }

        return problems
    }

    private fun wav(
        rate: Int = RATE,
        channels: Int = 1,
        bits: Int = BITS,
        seconds: Double = 1.5,
        trailer: ByteArray = ByteArray(0),
        declaredData: Int? = null,
    ): ByteArray {
        val dataBytes = (seconds * RATE * BITS / 8).toInt()
        val buffer = ByteBuffer.allocate(HEADER_BYTES + dataBytes + trailer.size).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray()).putInt(HEADER_BYTES - 8 + dataBytes)
        buffer.put("WAVEfmt ".toByteArray()).putInt(16)
        buffer.putShort(PCM.toShort()).putShort(channels.toShort()).putInt(rate).putInt(rate * channels * bits / 8)
        buffer.putShort((channels * bits / 8).toShort()).putShort(bits.toShort())
        buffer.put("data".toByteArray()).putInt(declaredData ?: dataBytes)
        buffer.position(buffer.position() + dataBytes)
        buffer.put(trailer)

        return buffer.array()
    }

    private companion object {
        const val HEADER_BYTES = 44
        const val PCM = 1
        const val RATE = 16_000
        const val BITS = 16
        const val MIN_SECONDS = 10
        const val MAX_SECONDS = 60
        const val SILENCE_SECONDS = 10
        const val MAX_BYTES = 1024 * 1024
    }
}
