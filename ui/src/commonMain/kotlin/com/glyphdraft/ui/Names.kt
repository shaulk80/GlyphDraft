package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.PackName
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.lang_chinese
import com.glyphdraft.ui.resources.lang_english
import com.glyphdraft.ui.resources.lang_french
import com.glyphdraft.ui.resources.lang_german
import com.glyphdraft.ui.resources.lang_hebrew
import com.glyphdraft.ui.resources.lang_japanese
import com.glyphdraft.ui.resources.lang_russian
import com.glyphdraft.ui.resources.lang_spanish
import com.glyphdraft.ui.resources.pack_latin_chinese_japanese
import com.glyphdraft.ui.resources.pack_speech_more_accurate
import com.glyphdraft.ui.resources.pack_speech_smaller
import com.glyphdraft.ui.resources.pack_translation
import com.glyphdraft.ui.resources.pack_voice_detector
import com.glyphdraft.ui.resources.problem_as_told

/** The name of [language] in the language of the app. */
@Composable
internal fun nameOf(language: Language): String = textOf(wordingOf(language))

/** The name of [pack] in the language of the app. */
@Composable
internal fun nameOf(pack: ModelPack): String = textOf(wordingOf(pack.name))

/**
 * This name with a capital, as an entry of a list or a tag has it. Inside a sentence a name stays as its language writes
 * it: Russian has the names of languages in lower case.
 */
internal fun String.asEntry(): String = replaceFirstChar { it.titlecase() }

/** A language that is not in [Language.Supported] has its English name. */
internal fun wordingOf(language: Language): Wording =
    when (language) {
        Language.English -> Wording(Res.string.lang_english)
        Language.Russian -> Wording(Res.string.lang_russian)
        Language.Hebrew -> Wording(Res.string.lang_hebrew)
        Language.German -> Wording(Res.string.lang_german)
        Language.French -> Wording(Res.string.lang_french)
        Language.Spanish -> Wording(Res.string.lang_spanish)
        Language.Chinese -> Wording(Res.string.lang_chinese)
        Language.Japanese -> Wording(Res.string.lang_japanese)
        else -> Wording(Res.string.problem_as_told, language.displayName)
    }

internal fun wordingOf(name: PackName): Wording =
    when (name) {
        PackName.LatinChineseJapanese -> Wording(Res.string.pack_latin_chinese_japanese)
        is PackName.OneLanguage -> wordingOf(name.language)
        is PackName.Translation ->
            Wording(Res.string.pack_translation, wordingOf(name.direction.from), wordingOf(name.direction.to))

        PackName.SmallerSpeech -> Wording(Res.string.pack_speech_smaller)
        PackName.MoreAccurateSpeech -> Wording(Res.string.pack_speech_more_accurate)
        PackName.VoiceDetector -> Wording(Res.string.pack_voice_detector)
    }
