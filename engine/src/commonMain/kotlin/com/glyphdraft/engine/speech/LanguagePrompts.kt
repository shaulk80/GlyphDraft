package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.engine.translation.SentenceSplitter

/**
 * The sentences put before a window, which tell the model how to write. Left to itself it writes Chinese in traditional
 * characters as often as not, and Chinese and Japanese now and then without punctuation; the translator then takes
 * several sentences for one and loses some of them (#96, decision 0040). The ids are the models' own tokens.
 */
internal object LanguagePrompts {
    /** 以下是简体中文的句子。 ("what follows are sentences in simplified Chinese") */
    val SIMPLIFIED_CHINESE = intArrayOf(3588, 4438, 1541, 11249, 222, 29485, 5975, 17174, 1546, 34592, 7626, 1543)

    /** 好的。那么，我们开始吧。首先，有一个通知。 ("Good. Then let us begin. First, there is a notice.") */
    val PUNCTUATED_CHINESE =
        intArrayOf(20715, 1543, 35693, 171, 120, 234, 15003, 45213, 6062, 1543, 36490, 171, 120, 234, 32241, 7549, 19550, 6498, 1543)

    /** そうですね。では、始めましょう。まず、お知らせがあります。 (the same in Japanese) */
    val PUNCTUATED_JAPANESE =
        intArrayOf(46210, 1543, 16719, 1231, 15476, 11429, 26513, 1543, 34690, 1231, 6117, 6498, 5154, 13702, 5142, 37020, 1543)

    /** Longer than this, a sentence is likely several with no marks between them. */
    private const val LONG_SENTENCE = 40

    /** Another writing with less text than this share of the first has likely left something out. */
    private const val KEPT_ENOUGH = 0.8

    /**
     * What to put before a window in [language]: the usual sentence first, then those to try while the window comes out
     * with an overlong sentence ([isRunOn]). An empty one is no sentence at all. Chinese keeps its usual one because the
     * punctuated one costs the default model some accuracy.
     */
    fun of(language: Language): List<IntArray> =
        when (language) {
            Language.Chinese -> listOf(SIMPLIFIED_CHINESE, PUNCTUATED_CHINESE)
            Language.Japanese -> listOf(PUNCTUATED_JAPANESE)
            else -> listOf(IntArray(0))
        }

    fun isRunOn(text: String): Boolean = longestSentence(text) > LONG_SENTENCE

    /** Whether [other] is the better writing of what [text] says: shorter sentences, and about as much of it. */
    fun isBetterMarked(other: String, text: String): Boolean =
        longestSentence(other) < longestSentence(text) && other.length >= text.length * KEPT_ENOUGH

    /** The longest sentence as the translator will cut [text]. */
    private fun longestSentence(text: String): Int = SentenceSplitter.split(text).maxOfOrNull { it.length } ?: 0
}
