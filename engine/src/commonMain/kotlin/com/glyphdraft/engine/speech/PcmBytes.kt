package com.glyphdraft.engine.speech

private const val BYTE_MASK = 0xFF
private const val BYTE_BITS = 8
private const val FULL_SCALE_16 = 32768f

/** Little-endian signed 16 bit samples, the first [length] bytes of [bytes], as floats between -1 and 1. */
fun pcm16ToFloats(bytes: ByteArray, length: Int = bytes.size): FloatArray =
    FloatArray(length / Short.SIZE_BYTES) { index ->
        val at = index * Short.SIZE_BYTES
        val low = bytes[at].toInt() and BYTE_MASK
        val high = bytes[at + 1].toInt()
        ((high shl BYTE_BITS) or low) / FULL_SCALE_16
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
