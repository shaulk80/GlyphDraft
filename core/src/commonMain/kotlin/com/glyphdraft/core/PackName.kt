package com.glyphdraft.core

/** What a [ModelPack] is called; the screens have the words (decision 0066). */
sealed interface PackName {
    /** The models that read Latin letters, Chinese and Japanese. */
    data object LatinChineseJapanese : PackName

    /** The models that read [language] alone. */
    data class OneLanguage(val language: Language) : PackName

    data class Translation(val direction: TranslationDirection) : PackName

    /** The smaller of the two speech models. */
    data object SmallerSpeech : PackName

    /** The more accurate of the two speech models. */
    data object MoreAccurateSpeech : PackName

    /** The model that tells speech from other sound, for live text. */
    data object VoiceDetector : PackName
}
