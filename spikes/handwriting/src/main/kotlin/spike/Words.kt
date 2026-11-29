package spike

/** Word-level comparisons, for the languages that put blanks between words. */
object Words {
    private val word = Regex("[\\p{L}\\p{N}]+")
    private val blank = Regex("\\s+")

    /** The words of [text] in lower case, punctuation left out. */
    fun of(text: String): List<String> = word.findAll(text.lowercase()).map { it.value }.toList()

    /** How many words of [read] the [expected] text does not have, each expected word counting once. */
    fun notIn(expected: List<String>, read: List<String>): Int {
        val left = expected.groupingBy { it }.eachCount().toMutableMap()

        return read.count { candidate ->
            val count = left.getOrDefault(candidate, 0)
            left[candidate] = count - 1
            count <= 0
        }
    }

    /** The runs of words that differ between two texts, as `old -> new`; a missing side reads `(nothing)`. */
    fun changes(before: String, after: String): List<String> {
        val old = tokens(before)
        val new = tokens(after)
        // common[i][j] is the length of the longest common subsequence of old from i and new from j.
        val common = Array(old.size + 1) { IntArray(new.size + 1) }
        for (i in old.indices.reversed()) {
            for (j in new.indices.reversed()) {
                common[i][j] =
                    if (old[i] == new[j]) common[i + 1][j + 1] + 1 else maxOf(common[i + 1][j], common[i][j + 1])
            }
        }

        val changes = ArrayList<String>()
        val removed = ArrayList<String>()
        val added = ArrayList<String>()
        var i = 0
        var j = 0
        while (i < old.size || j < new.size) {
            if (i < old.size && j < new.size && old[i] == new[j]) {
                flush(removed, added, changes)
                i++
                j++
            } else if (j == new.size || (i < old.size && common[i + 1][j] >= common[i][j + 1])) {
                removed.add(old[i++])
            } else {
                added.add(new[j++])
            }
        }
        flush(removed, added, changes)

        return changes
    }

    private fun tokens(text: String): List<String> = text.split(blank).filter { it.isNotEmpty() }

    private fun flush(removed: MutableList<String>, added: MutableList<String>, changes: MutableList<String>) {
        if (removed.isEmpty() && added.isEmpty()) {
            return
        }

        changes.add("${side(removed)} -> ${side(added)}")
        removed.clear()
        added.clear()
    }

    private fun side(words: List<String>): String = if (words.isEmpty()) "(nothing)" else words.joinToString(" ")
}
