package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import java.io.File
import java.text.Normalizer

/**
 * The error of a reading: words for most languages, characters for Chinese and Japanese, after the rules of
 * docs/manual/m5-samples.md: lower case, no punctuation, ё as е. The models write many numbers as digits and the texts
 * spell them out; [numbers] lists the forms that occur in the fixtures (language, as written, as spoken).
 */
internal class SpeechScore(numbers: File) {
    private val spoken: List<List<String>> =
        numbers.readLines(Charsets.UTF_8).drop(1).filter { it.isNotBlank() }.map { it.split('\t') }

    fun errorRate(language: Language, expected: String, actual: String): Double {
        var written = actual
        spoken.filter { (code) -> code == language.code }.forEach { (_, asWritten, asSpoken) -> written = written.replace(asWritten, asSpoken) }

        val reference = units(language, expected)
        val read = units(language, written)
        if (reference.isEmpty()) {
            return if (read.isEmpty()) 0.0 else 1.0
        }

        return editDistance(reference, read).toDouble() / reference.size
    }

    private fun units(language: Language, text: String): List<String> {
        val plain =
            Normalizer.normalize(text, Normalizer.Form.NFKC)
                .lowercase()
                .replace('ё', 'е')
                .map { if (it.isLetterOrDigit()) it else ' ' }
                .joinToString("")
        if (language == Language.Chinese || language == Language.Japanese) {
            return plain.filterNot { it == ' ' }.map { it.toString() }
        }

        return plain.split(' ').filter { it.isNotEmpty() }
    }

    private fun editDistance(a: List<String>, b: List<String>): Int {
        var previous = IntArray(b.size + 1) { it }
        for (i in 1..a.size) {
            val current = IntArray(b.size + 1)
            current[0] = i
            for (j in 1..b.size) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }

            previous = current
        }

        return previous[b.size]
    }
}
