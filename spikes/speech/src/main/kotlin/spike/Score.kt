package spike

import java.io.File
import java.text.Normalizer

/**
 * Word error rate, or character error rate for Chinese and Japanese, after the rules of docs/manual/m5-samples.md:
 * lower case, no punctuation, digits written as words (the forms that occur are listed in numbers.tsv).
 */
class Score(numbers: File) {
    private val spoken: List<Triple<String, String, String>> =
        if (numbers.exists()) {
            numbers.readLines(Charsets.UTF_8).drop(1).filter { it.isNotBlank() }
                .map { it.split('\t') }.map { Triple(it[0], it[1], it[2]) }
        } else {
            emptyList()
        }

    fun errorRate(language: String, expected: String, actual: String): Double {
        var written = actual
        spoken.filter { it.first == language }.forEach { written = written.replace(it.second, it.third) }
        val a = units(language, expected)
        val b = units(language, written)
        if (a.isEmpty()) {
            return if (b.isEmpty()) 0.0 else 1.0
        }

        return editDistance(a, b).toDouble() / a.size
    }

    private fun units(language: String, text: String): List<String> {
        val plain = Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase()
            .replace('ё', 'е')
            .map { if (Character.isLetterOrDigit(it)) it else ' ' }
            .joinToString("")
        if (language == "zh" || language == "ja") {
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
