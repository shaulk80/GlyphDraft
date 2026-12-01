package com.glyphdraft.engine.translation

/**
 * The models translate text written in capitals badly: they repeat words, make others up or leave the text
 * untranslated (decision 0028). A sentence in capitals is therefore given to them in normal letter case, and its
 * translation comes out in normal letter case too. E-mail addresses and web links stay as they are.
 */
internal object Capitals {
    /** The share of the letters that must be capitals; under 1, so that a few misread letters do not matter. */
    private const val MIN_CAPITAL_SHARE = 0.8

    /** Fewer letters are more likely an abbreviation ("USA") than a sentence in capitals. */
    private const val MIN_LETTERS = 4

    /** [sentence] in normal letter case when it is written in capitals, else as it is. */
    fun toNormalCase(sentence: String): String {
        val around = AddressShield.textAround(sentence)
        if (!isInCapitals(around.joinToString(""))) {
            return sentence
        }

        val lower = AddressShield.changeAround(sentence, String::lowercase)
        // A sentence that begins with an address gets no capital: the word after the address does not begin it.
        return withFirstLetterCapital(lower, within = around.first().length)
    }

    private fun isInCapitals(text: String): Boolean {
        val letters = text.count { it.isLetter() }
        return letters >= MIN_LETTERS && text.count { it.isUpperCase() } >= letters * MIN_CAPITAL_SHARE
    }

    /** [text] with a capital for the first letter among its first [within] characters, if there is one. */
    private fun withFirstLetterCapital(text: String, within: Int): String {
        val first = text.take(within).indexOfFirst { it.isLetter() }
        if (first < 0) {
            return text
        }

        return text.substring(0, first) + text[first].uppercaseChar() + text.substring(first + 1)
    }
}
