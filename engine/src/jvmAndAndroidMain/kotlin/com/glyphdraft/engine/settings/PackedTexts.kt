package com.glyphdraft.engine.settings

import com.glyphdraft.core.Outcome
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Named texts as few bytes, for a place that takes little: what an Android app hands to the system when it goes to the
 * background is limited to about 1 MB for the whole app. An hour of speech with its translation is about 100 KB of text.
 */
object PackedTexts {
    /** The most bytes that [pack] gives; compressed text of about three times as much. */
    const val MAX_BYTES = 256 * 1024

    /** Fails when the [texts] are too long. */
    fun pack(texts: Map<String, String>, maxBytes: Int = MAX_BYTES): Outcome<ByteArray> {
        val packed = ByteArrayOutputStream()
        DataOutputStream(GZIPOutputStream(packed)).use { output ->
            output.writeInt(texts.size)
            for ((name, text) in texts) {
                output.writeText(name)
                output.writeText(text)
            }
        }
        if (packed.size() > maxBytes) {
            return Outcome.Failure("The texts take ${packed.size()} bytes; the limit is $maxBytes.")
        }

        return Outcome.Success(packed.toByteArray())
    }

    /** What [pack] was given; fails for bytes that it did not make. */
    fun unpack(packed: ByteArray): Outcome<Map<String, String>> =
        try {
            DataInputStream(GZIPInputStream(ByteArrayInputStream(packed))).use { input ->
                Outcome.Success(List(input.readInt()) { input.readText() to input.readText() }.toMap())
            }
        } catch (e: IOException) {
            Outcome.Failure("The packed texts cannot be read.", e)
        }

    /** `writeUTF` would stop at 64 KB. */
    private fun DataOutputStream.writeText(text: String) {
        val bytes = text.encodeToByteArray()
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readText(): String {
        val bytes = ByteArray(readInt())
        readFully(bytes)
        return bytes.decodeToString()
    }
}
