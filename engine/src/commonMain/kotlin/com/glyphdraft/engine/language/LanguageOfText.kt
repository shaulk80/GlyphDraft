package com.glyphdraft.engine.language

import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector

/**
 * The language of a text that was read, among [candidates]. When the detector cannot tell (no marker words), the first
 * candidate written in the script of the text; failing that, [otherwise].
 */
internal suspend fun LanguageDetector.languageOf(text: String, candidates: List<Language>, otherwise: Language): Language {
    val guess = detect(text, candidates.toSet())
    if (guess != null) {
        return guess.language
    }

    val script = TextScripts.profile(text).dominant
    return candidates.firstOrNull { it.script == script } ?: otherwise
}
