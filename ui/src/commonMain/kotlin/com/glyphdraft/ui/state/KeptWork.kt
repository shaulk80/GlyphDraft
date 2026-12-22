package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation

/*
 * The user's work as names and texts, for a system that closes the app in the background and starts it again (Android):
 * the text with its origin and edits, the translation, the chosen languages and the open tab. Not in it are the chosen
 * files, the steps of Undo, and a step that was running.
 */

private const val TAB = "tab"
private const val INPUT = "input"
private const val LANGUAGE = "language"
private const val TARGET = "target"
private const val FILE = "file"
private const val TYPED = "typed"
private const val DETECTED = "typed.detected"
private const val NAME = "read.name"
private const val SPOKEN = "read.spoken"
private const val READ_LANGUAGE = "read.language"
private const val READ_DETECTED = "read.detected"
private const val DOUBTED = "read.doubted"
private const val LINES = "read.lines"
private const val RUNNING = "read.running"
private const val CORRECTED_LINES = "read.corrected.lines"
private const val CORRECTED_RUNNING = "read.corrected.running"
private const val NOT_CORRECTED = "read.corrected.problem"
private const val MODEL = "read.model"
private const val READER = "read.reader"
private const val RECOGNIZER = "read.recognizer"
private const val VARIANT = "read.variant"
private const val EDITED = "read.edited."
private const val TRANSLATION = "translation"
private const val TRANSLATION_OF = "translation.of"
private const val TRANSLATION_NAME = "translation.name"
private const val ROUTE = "translation.route"
private const val TRANSLATION_FROM = "translation.from"
private const val TRANSLATION_TO = "translation.to"
private const val TRANSLATOR = "translation.service"
private const val TRANSLATION_MODELS = "translation.models"

private const val SEPARATOR = "\n"

private const val GONE = "The file has to be chosen again."

internal fun chooseAgainNotice(fileName: String): String = "The system closed the app in the background. Choose $fileName again to work on with it."

/** The work of this moment, to be given to the next [AppController] as its kept work. */
fun AppState.workToKeep(): Map<String, String> =
    buildMap {
        put(TAB, tab.name)
        put(INPUT, session.inputKind.name)
        putIfThere(LANGUAGE, language?.code)
        putIfThere(TARGET, target?.code)
        putIfThere(FILE, session.source?.name)
        when (val text = session.text) {
            is ReadText -> putRead(text)
            is TypedText -> {
                put(TYPED, text.working)
                putIfThere(DETECTED, text.detected?.code)
            }
            null -> Unit
        }
        session.translated?.let { putTranslated(it, session.working) }
    }

private fun MutableMap<String, String>.putIfThere(key: String, value: String?) {
    if (value != null) {
        put(key, value)
    }
}

/** A text that is there already is not kept twice, because long ones are what takes the place. */
private fun MutableMap<String, String>.putUnlessSame(key: String, value: String, same: String) = putIfThere(key, value.takeIf { it != same })

private fun MutableMap<String, String>.putRead(text: ReadText) {
    val result = text.result
    put(NAME, text.name)
    put(SPOKEN, text.isSpoken.toString())
    put(READ_LANGUAGE, result.language.code)
    put(READ_DETECTED, result.detected.toString())
    put(DOUBTED, result.lowQuality.toString())
    put(LINES, result.text)
    putUnlessSame(RUNNING, result.runningText, result.text)
    when (val corrected = result.corrected) {
        is Outcome.Success -> {
            put(CORRECTED_LINES, corrected.value.text)
            putUnlessSame(CORRECTED_RUNNING, corrected.value.runningText, corrected.value.text)
        }
        is Outcome.Failure -> put(NOT_CORRECTED, corrected.message)
        null -> Unit
    }
    putIfThere(MODEL, result.onlineModel)
    putIfThere(READER, text.readBy?.id)
    putIfThere(RECOGNIZER, text.heardBy?.id)
    put(VARIANT, text.variant.name)
    text.edits.forEach { (variant, edited) -> put(EDITED + variant.name, edited) }
}

private fun MutableMap<String, String>.putTranslated(translated: TranslatedText, working: String) {
    val translation = translated.translation
    put(TRANSLATION, translation.text)
    putUnlessSame(TRANSLATION_OF, translated.of, working)
    put(TRANSLATION_NAME, translated.name)
    put(TRANSLATION_FROM, translation.from.code)
    put(TRANSLATION_TO, translation.to.code)
    put(ROUTE, translation.route.joinToString(SEPARATOR) { it.code })
    putIfThere(TRANSLATOR, translation.onlineService)
    putIfThere(TRANSLATION_MODELS, translation.onlineModels.joinToString(SEPARATOR).ifEmpty { null })
}

/** The state of a new start with the [kept] work in it; the same state when nothing was kept. */
internal fun AppState.withKeptWork(kept: Map<String, String>): AppState {
    if (kept.isEmpty()) {
        return this
    }

    val text = keptText(kept)
    val session = WorkSession(inputKind = keptEnum(kept[INPUT], InputKind.Image), text = text)
    val tab = keptEnum(kept[TAB], WorkTab.Source)
    return copy(
        session = session.copy(translated = keptTranslation(kept, session.working)),
        language = languageOf(kept[LANGUAGE]),
        target = languageOf(kept[TARGET]),
        // The file is gone from the first tab, which would look as if all was lost.
        tab = if (tab == WorkTab.Source && text != null) WorkTab.Text else tab,
        notice = kept[FILE]?.let { Notice(chooseAgainNotice(it), isError = false) },
    )
}

private inline fun <reified T : Enum<T>> keptEnum(name: String?, default: T): T = enumValues<T>().firstOrNull { it.name == name } ?: default

private fun AppState.languageOf(code: String?): Language? = (languages + Language.Supported).firstOrNull { it.code == code }

private fun AppState.keptText(kept: Map<String, String>): SessionText? {
    val typed = kept[TYPED]
    if (typed != null) {
        return TypedText(typed, languageOf(kept[DETECTED]))
    }

    val lines = kept[LINES] ?: return null
    val variant = keptEnum(kept[VARIANT], TextVariant.AsWritten)
    val edits = TextVariant.entries.mapNotNull { edited -> kept[EDITED + edited.name]?.let { edited to it } }.toMap()
    val running = kept[RUNNING] ?: lines
    // The words matter more than where they came from.
    val language = languageOf(kept[READ_LANGUAGE]) ?: return TypedText(edits[variant] ?: running)
    val result =
        RecognitionResult(
            text = lines,
            language = language,
            detected = kept[READ_DETECTED].toBoolean(),
            lowQuality = kept[DOUBTED].toBoolean(),
            runningText = running,
            corrected = keptCorrection(kept),
            onlineModel = kept[MODEL],
        )
    return ReadText(
        source = goneSource(kept[NAME].orEmpty(), spoken = kept[SPOKEN].toBoolean()),
        result = result,
        readBy = onlineReaders.firstOrNull { it.id == kept[READER] },
        heardBy = onlineRecognizers.firstOrNull { it.id == kept[RECOGNIZER] },
        variant = variant,
        edits = edits,
    )
}

private fun keptCorrection(kept: Map<String, String>): Outcome<PageText>? {
    val lines = kept[CORRECTED_LINES]
    if (lines != null) {
        return Outcome.Success(PageText(lines, kept[CORRECTED_RUNNING] ?: lines))
    }

    return kept[NOT_CORRECTED]?.let { Outcome.Failure(it) }
}

/** Says only what the text came from. It is never read again: the session has no file until the user chooses one. */
private fun goneSource(name: String, spoken: Boolean): Source =
    if (spoken) {
        Source.Audio(AudioInput(name, sizeBytes = null) { Outcome.Failure(GONE) })
    } else {
        Source.Image(ImageInput(name, ByteArray(0)))
    }

private fun AppState.keptTranslation(kept: Map<String, String>, working: String): TranslatedText? {
    val text = kept[TRANSLATION] ?: return null
    val from = languageOf(kept[TRANSLATION_FROM]) ?: return null
    val to = languageOf(kept[TRANSLATION_TO]) ?: return null
    val translation =
        Translation(
            text = text,
            from = from,
            to = to,
            route = kept[ROUTE].orEmpty().split(SEPARATOR).mapNotNull(::languageOf),
            onlineService = kept[TRANSLATOR],
            onlineModels = kept[TRANSLATION_MODELS]?.split(SEPARATOR).orEmpty(),
        )
    return TranslatedText(translation, of = kept[TRANSLATION_OF] ?: working, name = kept[TRANSLATION_NAME].orEmpty())
}
