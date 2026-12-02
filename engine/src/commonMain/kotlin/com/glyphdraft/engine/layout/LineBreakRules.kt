package com.glyphdraft.engine.layout

/** What the characters of two lines say about the break between them, with or without the places of the lines. */
internal object LineBreakRules {
    private const val CJK_CHARACTERS = 2
    private const val COLONS = ":："
    private const val DASHES = "-–—"
    private const val CONTINUING_MARKS = ",;，、；"

    /** A bullet, or a dash, asterisk or number of up to two digits that is followed by a space. */
    private val LIST_MARK = Regex("""^(?:[•‣▪●・]|(?:[-–—·*]|\d{1,2}[.)])\s)""")

    /**
     * Whether the break between [line] and [next] is meant whatever else holds: [next] is a list item, both start with a
     * dash, or [line] ends with a colon. Both lines are trimmed and not blank.
     */
    fun keepsBreak(line: String, next: String): Boolean =
        LIST_MARK.containsMatchIn(next) || (line.first() in DASHES && next.first() in DASHES) || line.last() in COLONS

    /** Whether [line] ends with a comma or a semicolon, so that the next line goes on with the sentence. */
    fun continuesSentence(line: String): Boolean = line.last() in CONTINUING_MARKS

    /** The room the beginning of [text] takes after a line: its first word and a space; two characters without spaces. */
    fun charactersNeededFor(text: String): Int {
        if (CjkText.isCjk(text.first())) {
            // Two, because punctuation rules move one more character to the next line.
            return CJK_CHARACTERS
        }

        return text.substringBefore(' ').length + 1
    }
}
