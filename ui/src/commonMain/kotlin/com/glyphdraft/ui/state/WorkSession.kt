package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.PageText
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation
import com.glyphdraft.core.valueOrNull

/** What the text comes from: the text in an image, or the speech in an audio file. */
enum class InputKind { Image, Audio }

/** A file that the user chose to take a text from. */
sealed interface Source {
    /** The file name. */
    val name: String

    /** True when [other] is the same file; an image may be turned since. */
    fun isSameFileAs(other: Source?): Boolean = this == other

    /** [isPhoto] is true when the image was taken with the camera, not picked. */
    data class Image(val input: ImageInput, val isPhoto: Boolean = false) : Source {
        override val name: String get() = input.name

        override fun isSameFileAs(other: Source?): Boolean = other is Image && input.isSameFileAs(other.input)
    }

    data class Audio(val input: AudioInput) : Source {
        override val name: String get() = input.name
    }
}

/** The texts of one reading: the writer's own words, and the same with the mistakes corrected. */
enum class TextVariant { AsWritten, Corrected }

/** Where a text came from. What may be sent to an online translator is agreed to apart for each (decisions 0051, 0054). */
enum class TextOrigin { Image, Audio, Typed }

/** The text the user works on: taken from a file ([ReadText]) or the user's own ([TypedText]). */
sealed interface SessionText {
    val origin: TextOrigin

    /** What the text is called when it is saved, like a file name. */
    val name: String

    /** The running text with the user's changes: what is shown for editing, translated, copied and saved. */
    val working: String
}

/** A text that the user typed or pasted. [detected] is the language that the last translation found it to be in. */
data class TypedText(
    override val working: String,
    val detected: Language? = null,
) : SessionText {
    override val origin: TextOrigin get() = TextOrigin.Typed

    override val name: String get() = "text"
}

/**
 * A text that was read or heard, where it came from and what the user changed in it. [readBy] is the reader that read it
 * online and [heardBy] the service that wrote it down online; both are null when that was done on the device. [edits]
 * holds what the user made of the running text of a variant; a variant that was not changed has no entry.
 */
data class ReadText(
    val source: Source,
    val result: RecognitionResult,
    val readBy: OnlineReader? = null,
    val heardBy: OnlineRecognizer? = null,
    val variant: TextVariant = if (result.corrected?.valueOrNull() == null) TextVariant.AsWritten else TextVariant.Corrected,
    val edits: Map<TextVariant, String> = emptyMap(),
) : SessionText {
    override val origin: TextOrigin get() = if (isSpoken) TextOrigin.Audio else TextOrigin.Image

    override val name: String get() = source.name

    /** True for a text that was heard, not read. */
    val isSpoken: Boolean get() = source is Source.Audio

    /** The corrected text; null when there is none to choose. */
    val corrected: PageText? get() = result.corrected?.valueOrNull()

    /** The text as the engine gave it, in the [variant] that is shown. */
    val shown: PageText get() = corrected?.takeIf { variant == TextVariant.Corrected } ?: result.asWritten

    override val working: String get() = edits[variant] ?: shown.runningText

    val isEdited: Boolean get() = edits.isNotEmpty()

    /** True when the page breaks its lines elsewhere than the running text, so that they are worth a look of their own. */
    val hasPageLines: Boolean get() = !isSpoken && shown.text != shown.runningText

    /** The same with [text] as the running text of the shown variant; the text as it was read is no change. */
    fun edited(text: String): ReadText =
        copy(edits = if (text == shown.runningText) edits - variant else edits + (variant to text))
}

/** A translation, with the text it was made [of] and the [name] of that text: both stay when the text changes. */
data class TranslatedText(val translation: Translation, val of: String, val name: String)

/**
 * The user's work on one text: the files to take it from, the text with the user's changes, and its translation. It
 * knows nothing of screens, settings or running jobs, so that an app can hold several of them.
 *
 * The [text] stays until another one takes its place: choosing a file or the other kind of input does not drop it, so it
 * may come from another file than the one chosen now ([textIsOfSource]). The translation stays until a new one is made,
 * so it may be of an earlier text ([isOutdated]).
 */
data class WorkSession(
    /** Which of the two files is read next. [image] and [audio] are both kept, so switching back and forth loses neither. */
    val inputKind: InputKind = InputKind.Image,
    val image: Source.Image? = null,
    val audio: Source.Audio? = null,
    /** Null while there is no text, also after the user emptied it: what is typed next is then the user's own. */
    val text: SessionText? = null,
    val translated: TranslatedText? = null,
    /** What Undo and Redo go through. It starts anew with each text that is taken from a file. */
    val history: TextHistory = TextHistory(),
) {
    /** [newSource] is read next; the chosen file of the other kind stays. */
    fun withSource(newSource: Source): WorkSession =
        when (newSource) {
            is Source.Image -> copy(inputKind = InputKind.Image, image = newSource)
            is Source.Audio -> copy(inputKind = InputKind.Audio, audio = newSource)
        }

    /** The image is read turned by 90 degrees clockwise from now on; the text that was read from it stays. */
    fun withImageTurned(): WorkSession = copy(image = image?.let { it.copy(input = it.input.turned()) })

    /** The file that is read next; null while none of the chosen kind was picked. */
    val source: Source? get() = if (inputKind == InputKind.Audio) audio else image

    /** The text when it was taken from a file. */
    val read: ReadText? get() = text as? ReadText

    val result: RecognitionResult? get() = read?.result

    val working: String get() = text?.working.orEmpty()

    val translation: Translation? get() = translated?.translation

    /** True when the text is no longer the one that the translation was made of. */
    val isOutdated: Boolean get() = translated != null && translated.of != working

    /** True when taking a text from a file would lose words of the user: edits, or a text of the user's own. */
    val hasOwnWords: Boolean get() = read?.isEdited ?: working.isNotBlank()

    /** True when [text] came from the file chosen now, so that taking the text again gives a new version of it. */
    val textIsOfSource: Boolean get() = read?.source?.isSameFileAs(source) == true

    /** The result of a doubted reading of the chosen image, which the hints offer to read again; else null. */
    val doubtedReading: RecognitionResult?
        get() = result?.takeIf { it.lowQuality && textIsOfSource && source is Source.Image }

    /** A text taken from a file takes the place of the old one, which Undo does not bring back: the user was asked before. */
    fun withText(newText: ReadText): WorkSession = copy(text = newText, history = TextHistory())

    /** [translation] was made of [of]. */
    fun withTranslation(translation: Translation, of: SessionText): WorkSession =
        copy(translated = TranslatedText(translation, of.working, of.name))

    /** Shows the other [variant] of the text, if it has one. */
    fun showing(variant: TextVariant): WorkSession {
        val shown = read
        val missing = variant == TextVariant.Corrected && shown?.corrected == null
        if (shown == null || missing || shown.variant == variant) {
            return this
        }

        return copy(text = shown.copy(variant = variant))
    }

    /**
     * The user changed the text to [newText]. What is written into an empty text is the user's own, whatever was there
     * before: an emptied text is a new start, with its own consent to send it.
     */
    fun editedTo(newText: String): WorkSession {
        if (newText == working) {
            return this
        }

        if (newText.isEmpty()) {
            return copy(text = null)
        }

        return when {
            working.isEmpty() -> copy(text = TypedText(newText))
            text is ReadText -> copy(text = text.edited(newText))
            text is TypedText -> copy(text = text.copy(working = newText))
            else -> this
        }
    }

    /** The text as it was read, in both variants. */
    fun withoutEdits(): WorkSession = read?.let { copy(text = it.copy(edits = emptyMap())) } ?: this

    /** No text and no translation; the chosen files stay. */
    fun cleared(): WorkSession = copy(text = null, translated = null)
}
