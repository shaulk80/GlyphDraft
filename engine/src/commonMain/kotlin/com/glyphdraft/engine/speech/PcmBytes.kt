package com.glyphdraft.engine.speech

private const val BYTE_MASK = 0xFF
private const val BYTE_BITS = 8
private const val FULL_SCALE_16 = 32768f
internal const val WAV_HEADER_SIZE = 44

/** The name and the length in front of every part of a RIFF file. */
private const val CHUNK_HEADER_SIZE = 8
private const val FORMAT_SIZE = 16
private const val FORMAT_PCM = 1

/** Little-endian signed 16 bit samples, the first [length] bytes of [bytes], as floats between -1 and 1. */
fun pcm16ToFloats(bytes: ByteArray, length: Int = bytes.size): FloatArray =
    FloatArray(length / Short.SIZE_BYTES) { index ->
        val at = index * Short.SIZE_BYTES
        val low = bytes[at].toInt() and BYTE_MASK
        val high = bytes[at + 1].toInt()
        ((high shl BYTE_BITS) or low) / FULL_SCALE_16
    }

/** [samples] as little-endian signed 16 bit samples; what lies beyond -1 and 1 is cut off there. */
fun floatsToPcm16(samples: FloatArray): ByteArray {
    val bytes = ByteArray(samples.size * Short.SIZE_BYTES)
    for ((index, sample) in samples.withIndex()) {
        val value = (sample * FULL_SCALE_16).coerceIn(-FULL_SCALE_16, FULL_SCALE_16 - 1).toInt()
        bytes[index * Short.SIZE_BYTES] = value.toByte()
        bytes[index * Short.SIZE_BYTES + 1] = (value shr BYTE_BITS).toByte()
    }

    return bytes
}

/** A mono 16 bit WAV file of [samples] at [sampleRate]; what lies beyond -1 and 1 is cut off there. */
fun wavOf(samples: FloatArray, sampleRate: Int): ByteArray {
    val sound = floatsToPcm16(samples)

    return wavHeader(sound.size, sampleRate) + sound
}

/** The first [WAV_HEADER_SIZE] bytes of a mono 16 bit WAV file with [dataSize] bytes of sound at [sampleRate]. */
internal fun wavHeader(dataSize: Int, sampleRate: Int): ByteArray {
    val header = ByteArray(WAV_HEADER_SIZE)
    var at = 0

    fun ascii(text: String) {
        text.forEach { header[at++] = it.code.toByte() }
    }

    fun number(value: Int, bytes: Int) {
        for (byte in 0 until bytes) {
            header[at++] = (value shr (byte * BYTE_BITS)).toByte()
        }
    }

    ascii("RIFF")
    number(WAV_HEADER_SIZE - CHUNK_HEADER_SIZE + dataSize, Int.SIZE_BYTES)
    ascii("WAVE")
    ascii("fmt ")
    number(FORMAT_SIZE, Int.SIZE_BYTES)
    number(FORMAT_PCM, Short.SIZE_BYTES)
    number(1, Short.SIZE_BYTES)
    number(sampleRate, Int.SIZE_BYTES)
    number(sampleRate * Short.SIZE_BYTES, Int.SIZE_BYTES)
    number(Short.SIZE_BYTES, Short.SIZE_BYTES)
    number(Short.SIZE_BITS, Short.SIZE_BYTES)
    ascii("data")
    number(dataSize, Int.SIZE_BYTES)

    return header
}

/** Little-endian 32 bit float samples, the first [length] bytes of [bytes]. */
fun pcmFloatToFloats(bytes: ByteArray, length: Int = bytes.size): FloatArray =
    FloatArray(length / Float.SIZE_BYTES) { index ->
        val at = index * Float.SIZE_BYTES
        var bits = 0
        for (byte in Float.SIZE_BYTES - 1 downTo 0) {
            bits = (bits shl BYTE_BITS) or (bytes[at + byte].toInt() and BYTE_MASK)
        }

        Float.fromBits(bits)
    }
