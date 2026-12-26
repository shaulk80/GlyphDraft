package com.glyphdraft.desktop

import com.glyphdraft.core.Language

internal const val TEXT_SUFFIX = ".txt"

/** For a name of which nothing is left. */
private const val NAMELESS = "texts"

/** What Windows does not allow in a file name. Taken out on Linux, too: the folder may be on a Windows disk. */
private val FORBIDDEN = Regex("""[<>:"/\\|?*\p{Cntrl}]""")

/** Names of devices in Windows, whatever follows after a dot. */
private val DEVICE = Regex("(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?", RegexOption.IGNORE_CASE)

/**
 * Most systems take 255 bytes (Linux) or characters (Windows) for a name; this leaves room for " (12).de.txt" and the
 * longer name of a file that is still being written.
 */
private const val MAX_BYTES = 180

/** The name of a result, without its suffix, for the input file [name]. */
internal fun baseNameFor(name: String): String = safeName(name.substringBeforeLast('.'))

/** The name of the joined result, without its suffix, as the user [typed] it, with or without ".txt". */
internal fun joinedBaseName(typed: String): String {
    val name = typed.trim()
    val base = if (name.endsWith(TEXT_SUFFIX, ignoreCase = true)) name.dropLast(TEXT_SUFFIX.length) else name
    return safeName(base)
}

private fun safeName(name: String): String {
    val allowed = shortened(name.replace(FORBIDDEN, "_")).trim().trimEnd('.', ' ')
    return when {
        allowed.isEmpty() -> NAMELESS
        DEVICE.matches(allowed) -> "_$allowed"
        else -> allowed
    }
}

/** Cut between two characters, never within one that takes two places in a string. */
private fun shortened(name: String): String {
    var bytes = 0
    var end = 0
    while (end < name.length) {
        val character = name.codePointAt(end)
        bytes += Character.toString(character).toByteArray().size
        if (bytes > MAX_BYTES) {
            break
        }

        end += Character.charCount(character)
    }

    return name.substring(0, end)
}

/** "scan", then "scan (2)", "scan (3)" and so on, for a name that is taken. */
internal fun numbered(base: String): Sequence<String> = sequenceOf(base) + generateSequence(2) { it + 1 }.map { "$base ($it)" }

/** The file of the translation of the text in the file [text]: "scan.de.txt" beside "scan.txt". */
internal fun translationName(text: String, language: Language): String = "${text.removeSuffix(TEXT_SUFFIX)}.${language.code}$TEXT_SUFFIX"
