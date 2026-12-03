package com.glyphdraft.engine.speech

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechSegmenterTest {
    @Test
    fun audioWithoutSoundGivesNoChunk() {
        val cases =
            mapOf(
                "nothing" to FloatArray(0),
                "digital zero" to quiet(40.0),
                "faint noise" to Signals.tone(RATE, 200.0, 40 * RATE, amplitude = 0.001f),
            )

        for ((what, audio) in cases) {
            assertTrue(chunksOf(audio).isEmpty(), what)
        }
    }

    @Test
    fun shortAudioIsOneChunkWhole() {
        val cases = mapOf("ten seconds" to 10.0, "less than a frame" to 0.05, "an odd length" to 3.123)

        for ((what, length) in cases) {
            val audio = loud(length)

            val chunk = chunksOf(audio).single()

            assertContentEquals(audio, chunk.samples, what)
            assertEquals(audio.size.toLong(), chunk.endSample, what)
            assertEquals(false, chunk.afterPause, what)
        }
    }

    @Test
    fun aLongPauseEndsAChunkAndIsNotInIt() {
        val chunks = chunksOf(Signals.join(listOf(loud(5.0), quiet(8.0), loud(4.0))))

        assertEquals(listOf(false, true), chunks.map { it.afterPause })
        // 0.2 s of the quiet are kept at each side.
        assertEquals(listOf(seconds(5.2), seconds(4.2)), chunks.map { it.samples.size })
        assertEquals(listOf(seconds(5.2).toLong(), seconds(17.0).toLong()), chunks.map { it.endSample })
    }

    @Test
    fun aShortPauseStaysInTheChunk() {
        val audio = Signals.join(listOf(loud(5.0), quiet(1.5), loud(4.0)))

        assertContentEquals(audio, chunksOf(audio).single().samples)
    }

    @Test
    fun theQuietBeforeAndAfterTheSoundIsLeftOut() {
        val chunk = chunksOf(Signals.join(listOf(quiet(12.0), loud(3.0), quiet(9.0)))).single()

        assertEquals(seconds(3.4), chunk.samples.size)
        assertEquals(seconds(15.2).toLong(), chunk.endSample)
    }

    @Test
    fun longSpeechIsCutAtItsQuietestPlaceWithNothingLost() {
        // The dip at 22 s is too short to be a pause of its own; it is where the first window should end.
        val audio = Signals.join(listOf(loud(22.0), quiet(0.5), loud(27.5)))

        val chunks = chunksOf(audio)

        assertEquals(2, chunks.size)
        assertTrue(chunks[0].samples.size in seconds(22.0)..seconds(22.5), "cut at ${chunks[0].samples.size}")
        assertContentEquals(audio, Signals.join(chunks.map { it.samples }))
        assertEquals(listOf(false, false), chunks.map { it.afterPause })
        assertEquals(audio.size.toLong(), chunks.last().endSample)
    }

    @Test
    fun longSpeechIsCutInTheLongestPauseOfTheSecondHalf() {
        // Sound and pauses in turn, and the seconds between which the first window should end.
        val cases =
            mapOf(
                "a longer pause before a quieter short one" to
                    (listOf(loud(18.0), faint(1.0), loud(6.0), quiet(0.2), loud(20.0)) to 18.0..19.0),
                "a longer pause after a shorter one" to
                    (listOf(loud(17.0), quiet(0.4), loud(8.0), quiet(1.2), loud(20.0)) to 25.4..26.6),
                "of two equal pauses the later" to
                    (listOf(loud(18.0), quiet(0.8), loud(6.0), quiet(0.8), loud(20.0)) to 24.8..25.6),
                "a long pause in the first half does not count" to
                    (listOf(loud(8.0), quiet(1.5), loud(12.0), quiet(0.4), loud(20.0)) to 21.5..21.9),
            )

        for ((what, case) in cases) {
            val (parts, cut) = case
            val audio = Signals.join(parts)

            val chunks = chunksOf(audio)

            assertTrue(chunks[0].samples.size in seconds(cut.start)..seconds(cut.endInclusive), "$what: cut at ${chunks[0].samples.size}")
            assertContentEquals(audio, Signals.join(chunks.map { it.samples }), what)
        }
    }

    @Test
    fun speechWithoutAnyDipStillFitsTheWindows() {
        val audio = loud(95.0)

        val chunks = chunksOf(audio)

        assertTrue(chunks.all { it.samples.size <= MelSpectrogram.WINDOW_SAMPLES })
        assertContentEquals(audio, Signals.join(chunks.map { it.samples }))
    }

    @Test
    fun thePiecesTheAudioArrivesInDoNotMatter() {
        val audio = Signals.join(listOf(loud(33.0), quiet(3.0), loud(2.0)))
        val whole = chunksOf(audio).map { it.samples.size }

        for (piece in listOf(1_000, 1_601, 100_000)) {
            assertEquals(whole, chunksOf(audio, piece).map { it.samples.size }, "pieces of $piece")
        }
    }

    private fun chunksOf(audio: FloatArray, piece: Int = 4_096): List<SpeechChunk> {
        val segmenter = SpeechSegmenter()
        val chunks = ArrayList<SpeechChunk>()
        for (from in audio.indices step piece) {
            chunks.addAll(segmenter.add(audio.copyOfRange(from, minOf(from + piece, audio.size))))
        }
        chunks.addAll(segmenter.finish())

        return chunks
    }

    private fun seconds(length: Double): Int = (length * RATE).toInt()

    private fun loud(length: Double): FloatArray = Signals.tone(RATE, 300.0, seconds(length))

    private fun quiet(length: Double): FloatArray = FloatArray(seconds(length))

    /** Quiet by the segmenter's limit, but not as quiet as digital zero. */
    private fun faint(length: Double): FloatArray = Signals.tone(RATE, 300.0, seconds(length), amplitude = 0.001f)

    private companion object {
        const val RATE = AudioSamples.SAMPLE_RATE
    }
}
