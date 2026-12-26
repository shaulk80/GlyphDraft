package com.glyphdraft.ui.batch

private val PARTS = Regex("[0-9]+|[^0-9]+")

/** Names in the order a reader expects: "page 2" before "page 10", capitals and small letters alike. */
internal object NaturalOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        val left = partsOf(a)
        val right = partsOf(b)
        val difference = left.zip(right).firstNotNullOfOrNull { (one, other) -> comparePart(one, other).takeIf { it != 0 } }
        return difference ?: left.size.compareTo(right.size)
    }

    private fun partsOf(name: String): List<String> = PARTS.findAll(name.lowercase()).map { it.value }.toList()

    private fun comparePart(one: String, other: String): Int =
        if (one.isNumber() && other.isNumber()) {
            compareNumbers(one.trimStart('0'), other.trimStart('0'))
        } else {
            one.compareTo(other)
        }

    private fun String.isNumber(): Boolean = first() in '0'..'9'

    /** As text, because a number in a file name can be longer than any number type. */
    private fun compareNumbers(one: String, other: String): Int =
        if (one.length == other.length) one.compareTo(other) else one.length.compareTo(other.length)
}
