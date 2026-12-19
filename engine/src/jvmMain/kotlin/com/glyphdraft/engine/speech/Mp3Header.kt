package com.glyphdraft.engine.speech

/**
 * The four bytes that start every frame of an MP3 (MPEG audio, layer III). [version1] is MPEG-1 (32, 44.1 and 48 kHz),
 * as opposed to MPEG-2 and 2.5, which have the lower rates.
 */
internal data class Mp3Header(
    val version1: Boolean,
    val sampleRate: Int,
    val bitsPerSecond: Int,
    val padding: Int,
    val mono: Boolean,
) {
    val frameBytes: Int
        get() = (if (version1) 144 else 72) * bitsPerSecond / sampleRate + padding

    val samplesPerFrame: Int
        get() = if (version1) 1152 else 576

    /** How far into the frame the Xing or Info block of an encoder starts: after the header and the side information. */
    val infoOffset: Int
        get() =
            SIZE +
                when {
                    version1 && mono -> 17
                    version1 -> 32
                    mono -> 9
                    else -> 17
                }

    /** True when [other] can belong to the same stream: the bit rate may change from frame to frame, the rest may not. */
    fun matches(other: Mp3Header): Boolean =
        version1 == other.version1 && sampleRate == other.sampleRate && mono == other.mono

    /**
     * A frame of silence for the stream of this header. Its 192 kbit/s leave more room than the 511 bytes that the frames
     * after it can reach back for.
     */
    fun silentFrame(): ByteArray {
        val silent = copy(bitsPerSecond = KILOBITS_1[SILENT_BIT_RATE] * 1000, padding = 0)
        val bytes = ByteArray(silent.frameBytes)
        // MPEG-1, layer III, without a checksum.
        bytes[0] = 0xFF.toByte()
        bytes[1] = 0xFB.toByte()
        bytes[2] = (((SILENT_BIT_RATE + 1) shl 4) or (RATES_1.indexOf(sampleRate) shl 2)).toByte()
        bytes[3] = (if (mono) MONO shl 6 else 0).toByte()
        return bytes
    }

    companion object {
        const val SIZE = 4

        /** 192 kbit/s in [KILOBITS_1]. */
        private const val SILENT_BIT_RATE = 10

        private const val MPEG_1 = 3
        private const val MPEG_2 = 2
        private const val RESERVED_VERSION = 1
        private const val LAYER_III = 1
        private const val MONO = 3
        private val RATES_1 = intArrayOf(44_100, 48_000, 32_000)
        private val KILOBITS_1 = intArrayOf(32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
        private val KILOBITS_2 = intArrayOf(8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)

        /** The header at [at] of [bytes], or null when there is none there. */
        fun parse(bytes: ByteArray, at: Int): Mp3Header? {
            if (at < 0 || at + SIZE > bytes.size || bytes[at] != 0xFF.toByte()) {
                return null
            }

            val second = bytes[at + 1].toInt() and 0xFF
            val version = (second shr 3) and 3
            val layer = (second shr 1) and 3
            if ((second shr 5) != 7 || version == RESERVED_VERSION || layer != LAYER_III) {
                return null
            }

            val third = bytes[at + 2].toInt() and 0xFF
            // Index 0 means a bit rate that the header does not tell ("free format"), which the decoder cannot read.
            val bitRateIndex = (third shr 4) - 1
            val rateIndex = (third shr 2) and 3
            if (bitRateIndex !in KILOBITS_1.indices || rateIndex !in RATES_1.indices) {
                return null
            }

            val version1 = version == MPEG_1
            val divisor =
                when (version) {
                    MPEG_1 -> 1
                    MPEG_2 -> 2
                    else -> 4
                }

            return Mp3Header(
                version1 = version1,
                sampleRate = RATES_1[rateIndex] / divisor,
                bitsPerSecond = (if (version1) KILOBITS_1 else KILOBITS_2)[bitRateIndex] * 1000,
                padding = (third shr 1) and 1,
                mono = ((bytes[at + 3].toInt() and 0xFF) shr 6) == MONO,
            )
        }
    }
}
