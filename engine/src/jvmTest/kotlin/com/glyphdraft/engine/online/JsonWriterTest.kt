package com.glyphdraft.engine.online

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.translation.JsonReader
import kotlin.test.Test
import kotlin.test.assertEquals

class JsonWriterTest {
    @Test
    fun valuesAreWrittenAsJson() {
        val cases =
            listOf<Pair<Any?, String>>(
                null to "null",
                true to "true",
                16000 to "16000",
                "plain" to "\"plain\"",
                "a \"quote\" and a \\" to "\"a \\\"quote\\\" and a \\\\\"",
                "two\nlines\twith a tab" to "\"two\\nlines\\u0009with a tab\"",
                "שלום, 世界" to "\"שלום, 世界\"",
                emptyList<Any>() to "[]",
                listOf(1, "a", null) to "[1,\"a\",null]",
                emptyMap<String, Any>() to "{}",
                mapOf("a" to 1, "b" to mapOf("c" to listOf(false))) to "{\"a\":1,\"b\":{\"c\":[false]}}",
            )

        for ((value, json) in cases) {
            assertEquals(json, JsonWriter.write(value), "value $value")
        }
    }

    @Test
    fun anyStringComesBackFromTheReader() {
        val text = (0..0x7F).map { it.toChar() }.joinToString("") + "é „ß“ 𝄞"

        val read = JsonReader.parse(JsonWriter.write(text))

        assertEquals(Outcome.Success(text), read)
    }
}
