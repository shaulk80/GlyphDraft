package com.glyphdraft.engine.settings

import com.glyphdraft.core.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class PackedTextsTest {
    @Test
    fun whatIsPackedComesBack() {
        val cases =
            listOf(
                emptyMap(),
                mapOf("text" to ""),
                mapOf("text" to "שלום עולם.\nПривет, мир.\n日本語 😀", "tab" to "Text"),
                // Longer than the 64 KB of a string in Java's own format.
                mapOf("text" to "A long text. ".repeat(20_000)),
            )

        for (texts in cases) {
            val packed = assertIs<Outcome.Success<ByteArray>>(PackedTexts.pack(texts)).value
            assertEquals(Outcome.Success(texts), PackedTexts.unpack(packed))
        }
    }

    @Test
    fun textsOverTheLimitAreRefused() {
        assertIs<Outcome.Failure>(PackedTexts.pack(mapOf("text" to "words"), maxBytes = 10))
    }

    @Test
    fun otherBytesAreAFailure() {
        val packed = assertIs<Outcome.Success<ByteArray>>(PackedTexts.pack(mapOf("text" to "words"))).value

        for (bytes in listOf(ByteArray(0), byteArrayOf(1, 2, 3), packed.copyOf(packed.size / 2))) {
            assertIs<Outcome.Failure>(PackedTexts.unpack(bytes))
        }
    }
}
