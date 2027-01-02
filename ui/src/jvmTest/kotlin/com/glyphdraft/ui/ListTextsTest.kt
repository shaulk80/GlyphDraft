package com.glyphdraft.ui

import com.glyphdraft.core.Language
import com.glyphdraft.core.PackName
import com.glyphdraft.core.Script
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.core.TranslationDirection
import kotlin.test.Test
import kotlin.test.assertEquals

/** The names of languages and models, and what is said about the online services. */
class ListTextsTest {
    @Test
    fun everyLanguageThatIsOfferedHasItsNameInTheTexts() {
        val names = Language.Supported.map { wordingOf(it) }

        assertEquals(Language.Supported.map { it.displayName }, names.map { english(it) })
        // A text of its own each, not the one that takes over the English name.
        assertEquals(Language.Supported.size, names.map { it.resource }.toSet().size)
    }

    @Test
    fun aLanguageWithoutATextKeepsItsEnglishName() {
        assertEquals("Italian", english(wordingOf(Language("it", "Italian", Script.LATIN))))
    }

    @Test
    fun modelsAreNamedByWhatTheyDo() {
        val cases =
            listOf(
                PackName.LatinChineseJapanese to "Latin scripts, Chinese and Japanese",
                PackName.OneLanguage(Language.Hebrew) to "Hebrew",
                PackName.Translation(TranslationDirection(Language.Hebrew, Language.English)) to "Hebrew to English",
                PackName.SmallerSpeech to "Speech (smaller)",
                PackName.MoreAccurateSpeech to "Speech (more accurate)",
                PackName.VoiceDetector to "Voice detector",
            )

        assertEquals(cases.map { it.second }, cases.map { (name) -> english(wordingOf(name)) })
    }

    @Test
    fun everyFactAboutAServiceHasATextOfItsOwn() {
        val texts = ServiceFact.entries.map { english(it) }

        assertEquals(texts.size, texts.toSet().size)
    }
}
