package com.glyphdraft.engine.ocr

/** A stretch of a Hebrew line to read again with `eng`: the [words] of the line (indices) and the [area] of the page. */
internal data class LatinSpot(val words: IntRange, val area: WordBox)

/**
 * Finds the Latin words of a Hebrew line and puts them back (decision 0047). The `heb` data has no Latin letters, so it
 * writes symbols, digits or doubtful Hebrew for them. Each stretch of such words is read again with `eng`, which sees
 * only that piece of the page: given the whole page it makes nonsense of the Hebrew and cuts the words elsewhere.
 */
internal object LatinWords {
    /** Tesseract reads printed Hebrew words with 90 or more; the Hebrew it writes for Latin letters stays under this. */
    private const val MIN_TRUSTED_HEBREW = 80f

    /** Confidence an English reading needs to be taken; over Hebrew that a reflection washed out, `eng` gave up to 46. */
    private const val MIN_ENGLISH = 50f

    /** An e-mail or web address: taken with any confidence, because noise does not look like one. */
    private val ADDRESS = Regex("([A-Za-z0-9._-]+@|www\\.)[A-Za-z0-9-]+\\.[A-Za-z]{2,}")

    private const val SENTENCE_MARKS = ".,:;!?"

    /** What `eng` writes for a full stop at the left end of a word. */
    private const val MISREAD_STOPS = "-_"

    /** A one-letter Hebrew prefix or two, joined to a foreign word or number by a hyphen, as in "in-Windows". */
    private val PREFIX = Regex("^[א-ת]{1,3}[-־](?=.)")

    /** The stretches of [line] that may hold Latin words; a Hebrew prefix is left outside its area. */
    fun spots(line: ReadLine): List<LatinSpot> {
        val spots = ArrayList<LatinSpot>()
        var start: Int? = null
        for ((index, word) in line.words.withIndex()) {
            val doubtful = isDoubtful(word)
            // A prefix stands between its word and the one before, so it starts a stretch of its own.
            if (start != null && (!doubtful || prefixOf(word).isNotEmpty())) {
                spots.add(spotOf(line.words, start until index))
                start = null
            }

            if (doubtful && start == null) {
                start = index
            }
        }

        if (start != null) {
            spots.add(spotOf(line.words, start..line.words.lastIndex))
        }

        return spots
    }

    /** The text of [line] with the stretches that [readings] holds an English text for replaced by it. */
    fun restore(line: ReadLine, readings: List<Pair<LatinSpot, AreaText>>): String {
        val replaced = HashMap<Int, Pair<IntRange, String>>()
        for ((spot, read) in readings) {
            val latin = latinOf(line.words.slice(spot.words), read) ?: continue
            replaced[spot.words.first] = spot.words to latin
        }

        if (replaced.isEmpty()) {
            return line.text
        }

        val parts = ArrayList<String>()
        var index = 0
        while (index < line.words.size) {
            val replacement = replaced[index]
            if (replacement == null) {
                parts.add(line.words[index].text)
                index++
            } else {
                parts.add(replacement.second)
                index = replacement.first.last + 1
            }
        }

        return parts.joinToString(" ")
    }

    private fun isDoubtful(word: ReadWord): Boolean {
        val rest = word.text.removePrefix(prefixOf(word))
        return !hasHebrew(rest) || word.confidence < MIN_TRUSTED_HEBREW
    }

    private fun prefixOf(word: ReadWord): String {
        if (word.hyphenLeft == null) {
            return ""
        }

        return PREFIX.find(word.text)?.value.orEmpty()
    }

    /** The area of the [range] of [words], with a margin so that no letter is cut, up to the hyphen of a prefix. */
    private fun spotOf(words: List<ReadWord>, range: IntRange): LatinSpot {
        val stretch = words.slice(range)
        val top = stretch.minOf { it.box.top }
        val bottom = stretch.maxOf { it.box.bottom }
        val height = bottom - top
        val side = height / 4
        val tall = height / 3
        val right = hyphenOf(stretch.first()) ?: (stretch.maxOf { it.box.right } + side)

        return LatinSpot(range, WordBox(stretch.minOf { it.box.left } - side, top - tall, right, bottom + tall))
    }

    private fun hyphenOf(word: ReadWord): Int? = word.hyphenLeft.takeIf { prefixOf(word).isNotEmpty() }

    /** The text that takes the place of [words], read as [read] by `eng`; null when they are to stay. */
    private fun latinOf(words: List<ReadWord>, read: AreaText): String? {
        if (!read.text.any(::isLatinLetter)) {
            return null
        }

        if (read.confidence < MIN_ENGLISH && !ADDRESS.containsMatchIn(read.text)) {
            return null
        }

        val text = if (isOneLetterReadTwice(words, read.text)) read.text.take(1) else read.text
        return prefixOf(words.first()) + marksAtEnd(text, words.last().text)
    }

    /** `eng` can write a lone capital whose small letter has the same shape twice, as "Cc". */
    private fun isOneLetterReadTwice(words: List<ReadWord>, text: String): Boolean {
        if (words.size != 1 || text.length != 2 || !text[0].isUpperCase() || text[1] != text[0].lowercaseChar()) {
            return false
        }

        val box = words.first().box
        val width = (hyphenOf(words.first()) ?: box.right) - box.left
        // No wider than 1.2 times its height: two letters would be wider.
        return width * 5 <= (box.bottom - box.top) * 6
    }

    /**
     * The mark that ends a Hebrew sentence stands at the left of a Latin word, so `eng` reads it first; it goes to the
     * end. A full stop read there as a hyphen is told by the mark that [leftmost], the Hebrew word at that end, ends with.
     */
    private fun marksAtEnd(text: String, leftmost: String): String {
        val mark = text.takeWhile { it in SENTENCE_MARKS }
        if (mark.isNotEmpty() && mark.length < text.length) {
            return text.drop(mark.length).trimStart() + mark
        }

        val stop = leftmost.lastOrNull()
        if (text.length > 1 && text.first() in MISREAD_STOPS && stop != null && stop in SENTENCE_MARKS) {
            return text.drop(1).trimStart() + stop
        }

        return text
    }

    private fun hasHebrew(text: String): Boolean = text.any { it in '֐'..'׿' }

    private fun isLatinLetter(char: Char): Boolean = char in 'a'..'z' || char in 'A'..'Z' || char in 'À'..'ɏ'
}
