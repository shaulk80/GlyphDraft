package com.glyphdraft.engine.speech

import kotlin.test.Test
import kotlin.test.assertContentEquals

class PcmBytesTest {
    @Test
    fun sixteenBitSamplesAreScaledToOne() {
        // 0, the largest, the smallest and a half, little-endian; the last byte is not part of the sound.
        val bytes = byteArrayOf(0, 0, -1, 127, 0, -128, 0, 64, 99)

        val samples = pcm16ToFloats(bytes, length = 8)

        assertContentEquals(floatArrayOf(0f, 32767 / 32768f, -1f, 0.5f), samples)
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
