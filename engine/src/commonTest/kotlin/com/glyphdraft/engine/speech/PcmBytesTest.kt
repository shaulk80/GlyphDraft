package com.glyphdraft.engine.speech

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class PcmBytesTest {
    @Test
    fun sixteenBitSamplesAreScaledToOne() {
        // 0, the largest, the smallest and a half, little-endian; the last byte is not part of the sound.
        val bytes = byteArrayOf(0, 0, -1, 127, 0, -128, 0, 64, 99)

        val samples = pcm16ToFloats(bytes, length = 8)

        assertContentEquals(floatArrayOf(0f, 32767 / 32768f, -1f, 0.5f), samples)
    }

    @Test
    fun aWavFileHoldsItsHeaderAndTheSamplesAsSixteenBit() {
        val wav = wavOf(floatArrayOf(0f, 0.5f, -1f, 1.5f, -1.5f), sampleRate = 16_000)

        assertEquals(listOf("RIFF", "WAVE", "fmt ", "data"), listOf(0, 8, 12, 36).map { wav.decodeToString(it, it + 4) })
        // Size of the rest, of the format, PCM, mono, rate, bytes a second, bytes a sample, bits, size of the sound.
        val numbers = listOf(4 to 4, 16 to 4, 20 to 2, 22 to 2, 24 to 4, 28 to 4, 32 to 2, 34 to 2, 40 to 4)
        assertEquals(
            listOf(46, 16, 1, 1, 16_000, 32_000, 2, 16, 10),
            numbers.map { (at, length) -> (0 until length).sumOf { (wav[at + it].toInt() and 0xFF) shl (it * 8) } },
        )
        // What is beyond full scale is cut off there, not wrapped round.
        assertContentEquals(floatArrayOf(0f, 0.5f, -1f, 32767 / 32768f, -1f), pcm16ToFloats(wav.copyOfRange(44, wav.size)))
    }

    @Test
    fun floatSamplesComeBackAsTheyWere() {
        val values = floatArrayOf(0f, 1f, -0.25f, 0.1f)
        val bytes = ByteArray(values.size * Float.SIZE_BYTES) {
            (values[it / Float.SIZE_BYTES].toRawBits() shr (it % Float.SIZE_BYTES * 8)).toByte()
        }

        assertContentEquals(values, pcmFloatToFloats(bytes))
    }
}
