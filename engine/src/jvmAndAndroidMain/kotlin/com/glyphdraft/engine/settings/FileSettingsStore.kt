package com.glyphdraft.engine.settings

import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineModels
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SettingsStore
import com.glyphdraft.core.ThemeMode
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.online.OnlineReaderList
import com.glyphdraft.engine.online.OnlineRecognizerList
import com.glyphdraft.engine.online.OnlineTranslatorList
import java.nio.file.Path
import java.util.Properties
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [Settings] as a small properties file in the data folder (`settings.properties`). Unknown keys and values are
 * ignored so that a file from another version still loads; a language code that [languages] does not know counts as
 * "auto-detect", and an online reader that [readers] does not hold as reading on the device (and as not agreed to); an
 * online translator that [translators] does not hold counts the same way for translation, and an online recognizer that
 * [recognizers] does not hold for speech. A model that no reader or translator offers counts as none, which means the
 * default model. A failed save leaves the previous settings intact ([PropertiesFile]).
 */
class FileSettingsStore(
    private val file: Path,
    private val languages: List<Language>,
    private val log: FileLog,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val readers: List<OnlineReader> = OnlineReaderList.all,
    private val translators: List<OnlineTranslator> = OnlineTranslatorList.all,
    private val recognizers: List<OnlineRecognizer> = OnlineRecognizerList.all,
) : SettingsStore {
    private val properties = PropertiesFile(file)

    override suspend fun load(): Settings =
        withContext(dispatcher) {
            when (val read = properties.read()) {
                is Outcome.Failure -> {
                    report(read, "using the default settings")
                    Settings()
                }
                is Outcome.Success -> parse(read.value)
            }
        }

    override suspend fun save(settings: Settings): Outcome<Unit> =
        withContext(dispatcher) {
            when (val written = properties.write(serialize(settings))) {
                is Outcome.Failure -> {
                    report(written, "the settings are not saved")
                    Outcome.Failure("Cannot save the settings: ${written.cause?.message}", written.cause)
                }
                is Outcome.Success -> written
            }
        }

    private fun report(failure: Outcome.Failure, consequence: String) {
        val message = "${failure.message} ($consequence, $file)"
        val cause = failure.cause
        if (cause == null) {
            log.info(message)
        } else {
            log.error(message, cause)
        }
    }

    private fun parse(stored: Properties): Settings {
        val theme = ThemeMode.entries.firstOrNull { it.name == stored.getProperty(THEME) } ?: ThemeMode.System
        return Settings(
            theme = theme,
            defaultLanguage = language(stored, DEFAULT_LANGUAGE),
            defaultTarget = language(stored, DEFAULT_TARGET),
            onlineReader = readerId(stored.getProperty(ONLINE_READER)),
            readingModel = modelId(stored.getProperty(READING_MODEL), readers.map { it.models }),
            onlineConsents = ids(stored, ONLINE_CONSENTS, ::readerId),
            correctMistakes = stored.getProperty(CORRECT_MISTAKES)?.trim() == true.toString(),
            onlineTranslator = translatorId(stored.getProperty(ONLINE_TRANSLATOR)),
            translationModel = modelId(stored.getProperty(TRANSLATION_MODEL), translators.map { it.models }),
            translationConsents = ids(stored, TRANSLATION_CONSENTS, ::translatorId),
            audioTranslationConsents = ids(stored, AUDIO_TRANSLATION_CONSENTS, ::translatorId),
            typedTranslationConsents = ids(stored, TYPED_TRANSLATION_CONSENTS, ::translatorId),
            speechModel = stored.getProperty(SPEECH_MODEL)?.trim()?.takeIf { it.isNotEmpty() },
            onlineRecognizer = recognizerId(stored.getProperty(ONLINE_RECOGNIZER)),
            recognitionConsents = ids(stored, RECOGNITION_CONSENTS, ::recognizerId),
        )
    }

    /** The ids of the list under [key] that [known] takes. */
    private fun ids(
        stored: Properties,
        key: String,
        known: (String) -> String?,
    ): Set<String> = stored.getProperty(key).orEmpty().split(LIST_SEPARATOR).mapNotNull(known).toSet()

    /** [stored] as the id of a reader of this version; null when it is none. */
    private fun readerId(stored: String?): String? {
        val id = stored?.trim()
        return readers.firstOrNull { it.id == id }?.id
    }

    /** [stored] as the id of a translator of this version; null when it is none. */
    private fun translatorId(stored: String?): String? {
        val id = stored?.trim()
        return translators.firstOrNull { it.id == id }?.id
    }

    /** [stored] as the id of a recognizer of this version; null when it is none. */
    private fun recognizerId(stored: String?): String? {
        val id = stored?.trim()
        return recognizers.firstOrNull { it.id == id }?.id
    }

    /** [stored] as the id of a model that one of [offered] holds; null when it is none. */
    private fun modelId(stored: String?, offered: List<OnlineModels>): String? {
        val id = stored?.trim()
        return offered.flatMap { it.all }.firstOrNull { it.id == id }?.id
    }

    private fun language(stored: Properties, key: String): Language? {
        val code = stored.getProperty(key)?.trim()
        return languages.firstOrNull { it.code == code }
    }

    private fun serialize(settings: Settings): Properties {
        val stored = Properties()
        stored.setProperty(THEME, settings.theme.name)
        settings.defaultLanguage?.let { stored.setProperty(DEFAULT_LANGUAGE, it.code) }
        settings.defaultTarget?.let { stored.setProperty(DEFAULT_TARGET, it.code) }
        settings.onlineReader?.let { stored.setProperty(ONLINE_READER, it) }
        settings.readingModel?.let { stored.setProperty(READING_MODEL, it) }
        storeIds(stored, ONLINE_CONSENTS, settings.onlineConsents)
        if (settings.correctMistakes) {
            stored.setProperty(CORRECT_MISTAKES, true.toString())
        }
        settings.onlineTranslator?.let { stored.setProperty(ONLINE_TRANSLATOR, it) }
        settings.translationModel?.let { stored.setProperty(TRANSLATION_MODEL, it) }
        storeIds(stored, TRANSLATION_CONSENTS, settings.translationConsents)
        storeIds(stored, AUDIO_TRANSLATION_CONSENTS, settings.audioTranslationConsents)
        storeIds(stored, TYPED_TRANSLATION_CONSENTS, settings.typedTranslationConsents)
        settings.speechModel?.let { stored.setProperty(SPEECH_MODEL, it) }
        settings.onlineRecognizer?.let { stored.setProperty(ONLINE_RECOGNIZER, it) }
        storeIds(stored, RECOGNITION_CONSENTS, settings.recognitionConsents)
        return stored
    }

    /** Sorted, so that the file does not change with the order of a set; no ids, no line. */
    private fun storeIds(
        stored: Properties,
        key: String,
        ids: Set<String>,
    ) {
        if (ids.isNotEmpty()) {
            stored.setProperty(key, ids.sorted().joinToString(LIST_SEPARATOR))
        }
    }

    private companion object {
        const val THEME = "theme"
        const val DEFAULT_LANGUAGE = "defaultLanguage"
        const val DEFAULT_TARGET = "defaultTarget"
        const val ONLINE_READER = "onlineReader"
        const val READING_MODEL = "readingModel"
        const val ONLINE_CONSENTS = "onlineConsents"
        const val CORRECT_MISTAKES = "correctMistakes"
        const val ONLINE_TRANSLATOR = "onlineTranslator"
        const val TRANSLATION_MODEL = "translationModel"
        const val TRANSLATION_CONSENTS = "translationConsents"
        const val AUDIO_TRANSLATION_CONSENTS = "audioTranslationConsents"
        const val TYPED_TRANSLATION_CONSENTS = "typedTranslationConsents"
        const val SPEECH_MODEL = "speechModel"
        const val ONLINE_RECOGNIZER = "onlineRecognizer"
        const val RECOGNITION_CONSENTS = "recognitionConsents"
        const val LIST_SEPARATOR = ","
    }
}
