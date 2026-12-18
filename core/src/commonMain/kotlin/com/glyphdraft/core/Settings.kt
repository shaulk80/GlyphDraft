package com.glyphdraft.core

enum class ThemeMode { System, Light, Dark }

/** What the user can set; kept between runs by a [SettingsStore]. */
data class Settings(
    val theme: ThemeMode = ThemeMode.System,
    /** Language preselected on the Home screen; null means "auto-detect". */
    val defaultLanguage: Language? = null,
    /** Language to translate into after reading; null means "do not translate". */
    val defaultTarget: Language? = null,
    /** [OnlineReader.id] of the service that reads images; null means they are read on the device. */
    val onlineReader: String? = null,
    /** [OnlineModel.id] that reads online; null, or one that the reader does not offer, means its default. */
    val readingModel: String? = null,
    /** [OnlineReader.id]s the user agreed to send images to; each is asked once, before its first upload. */
    val onlineConsents: Set<String> = emptySet(),
    /** Asks an online reader for a text with the writer's mistakes corrected, too; reading on the device ignores it. */
    val correctMistakes: Boolean = false,
    /** [OnlineTranslator.id] of the service that translates text; null means it is translated on the device. */
    val onlineTranslator: String? = null,
    /** [OnlineModel.id] that translates online; null, or one that the translator does not offer, means its default. */
    val translationModel: String? = null,
    /**
     * [OnlineTranslator.id]s the user agreed to send the text of images to; each is asked once, apart from the consent for
     * the images themselves.
     */
    val translationConsents: Set<String> = emptySet(),
    /** [OnlineTranslator.id]s the user agreed to send the text of audio to; asked apart from [translationConsents]. */
    val audioTranslationConsents: Set<String> = emptySet(),
    /** [OnlineTranslator.id]s the user agreed to send text to that they typed or pasted; asked apart from the other two. */
    val typedTranslationConsents: Set<String> = emptySet(),
    /**
     * [ModelPack.id] of the speech model the user chose; null means the most accurate one that is installed. A choice that
     * is not installed (removed since) counts as none.
     */
    val speechModel: String? = null,
    /** [OnlineRecognizer.id] of the service that writes down speech; null means it is heard on the device. */
    val onlineRecognizer: String? = null,
    /** [OnlineRecognizer.id]s the user agreed to send audio to; each is asked once, before its first upload. */
    val recognitionConsents: Set<String> = emptySet(),
)

/**
 * Keeps [Settings] between runs. Both calls do I/O, so they suspend. A missing or unreadable store is not an error for
 * the user: [load] then returns the defaults and the problem goes to the log; only [save] reports a failure, so the
 * screen can tell the user that a change will not survive a restart.
 */
interface SettingsStore {
    suspend fun load(): Settings

    suspend fun save(settings: Settings): Outcome<Unit>
}
