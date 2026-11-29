package com.glyphdraft.engine.online

/**
 * Writes plain Kotlin values as JSON: `Map` with string keys, `List`, `String`, `Int`, `Long`, `Boolean` and null, the
 * counterpart of the reader that the translation models use. Any other value is written as the string it prints as.
 */
internal object JsonWriter {
    private const val FIRST_PRINTABLE = ' '

    fun write(value: Any?): String = buildString { appendValue(value) }

    private fun StringBuilder.appendValue(value: Any?) {
        when (value) {
            null, is Boolean, is Int, is Long -> append(value.toString())
            is Map<*, *> -> appendObject(value)
            is List<*> -> appendArray(value)
            else -> appendString(value.toString())
        }
    }

    private fun StringBuilder.appendObject(members: Map<*, *>) {
        append('{')
        members.entries.forEachIndexed { index, (name, value) ->
            if (index > 0) {
                append(',')
            }
            appendString(name.toString())
            append(':')
            appendValue(value)
        }
        append('}')
    }

    private fun StringBuilder.appendArray(items: List<*>) {
        append('[')
        items.forEachIndexed { index, item ->
            if (index > 0) {
                append(',')
            }
            appendValue(item)
        }
        append(']')
    }

    private fun StringBuilder.appendString(text: String) {
        append('"')
        for (character in text) {
            when {
                character == '"' || character == '\\' -> append('\\').append(character)
                character == '\n' -> append("\\n")
                character < FIRST_PRINTABLE -> append("\\u").append(character.code.toString(16).padStart(4, '0'))
                else -> append(character)
            }
        }
        append('"')
    }
}
