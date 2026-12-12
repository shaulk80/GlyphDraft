package com.glyphdraft.engine.speech

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechPiecesTest {
    @Test
    fun audioIsCutOnlyWhenItIsLongerThanAPiece() {
        // Samples given and the lengths of the pieces; a steady tone has no quiet place, so the cut is near the end.
        val cases =
            listOf(
                0 to emptyList(),
                LONGEST - 1 to listOf(LONGEST - 1),
                LONGEST to listOf(LONGEST),
            )

        for ((samples, lengths) in cases) {
            val pieces = cut(tone(samples))

            assertEquals(lengths, pieces.map { it.samples.size }, "$samples samples")
        }
    }

    @Test
    fun aLongAudioIsCutInItsQuietPlacesAndNothingIsLeftOut() {
        val pause = FloatArray(RATE / 2)
        // Pauses at 7 s and 16.5 s; with pieces of 10 s at most, both lie in the second half of a piece.
        val audio = Signals.join(listOf(tone(RATE * 7), pause, tone(RATE * 9), pause, tone(RATE * 4)))

        val pieces = cut(audio)

        assertEquals(3, pieces.size)
        assertTrue(pieces[0].samples.size in RATE * 7..RATE * 7 + pause.size, "cut at ${pieces[0].samples.size}")
        assertTrue(pieces[1].endSample in (RATE * 16.5).toLong()..RATE * 17L, "cut at ${pieces[1].endSample}")
        assertEquals(audio.size, pieces.sumOf { it.samples.size })
        assertEquals(audio.size.toLong(), pieces.last().endSample)
        assertTrue(pieces.all { it.samples.size <= LONGEST })
    }

    @Test
    fun theQuietPlaceIsFoundInSpeechThatIsQuietItself() {
        val audio = Signals.join(listOf(tone(RATE * 8, 0.01f), FloatArray(RATE / 2), tone(RATE * 4, 0.01f)))

        val first = cut(audio).first()

        assertTrue(first.samples.size in RATE * 8..RATE * 8 + RATE / 2, "cut at ${first.samples.size}")
    }

    @Test
    fun aPieceIsLevelledAndOneWithNothingToHearIsMarked() {
        // The audio, whether it is worth sending, and the peak of the samples of the piece.
        val cases =
            listOf(
                Triple(tone(RATE, 0.5f), true, 0.7f),
                Triple(tone(RATE, 0.007f), true, 0.7f),
                Triple(tone(RATE, 0.0005f), false, 0.05f),
                Triple(FloatArray(RATE), false, 0f),
                Triple(tone(RATE / 20, 0.5f), false, 0.7f),
            )

        for ((audio, audible, peak) in cases) {
            val piece = cut(audio).single()

            assertEquals(audible, piece.audible, "audible, for a peak of ${audio.max()} and ${audio.size} samples")
            assertEquals(peak, piece.samples.max(), absoluteTolerance = 0.005f)
        }
    }

    /** The audio given in blocks, as a decoder gives it, and cut into pieces of 10 s at most. */
    private fun cut(audio: FloatArray): List<SpeechPiece> {
        val pieces = SpeechPieces(LONGEST)
        val ready = audio.indices.step(BLOCK).flatMap { pieces.add(audio.copyOfRange(it, minOf(audio.size, it + BLOCK))) }

        return ready + pieces.finish()
    }

    private fun tone(samples: Int, amplitude: Float = 0.5f): FloatArray = Signals.tone(RATE, HERTZ, samples, amplitude)

    private companion object {
        const val RATE = AudioSamples.SAMPLE_RATE
        const val LONGEST = RATE * 10
        const val BLOCK = 4_321
        const val HERTZ = 250.0
    }
}
