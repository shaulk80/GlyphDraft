package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.ImageInput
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

    /** [isPhoto] is true when the image was taken with the camera, not picked. */
    data class Image(val input: ImageInput, val isPhoto: Boolean = false) : Source {
        override val name: String get() = input.name
    }

    data class Audio(val input: AudioInput) : Source {
        override val name: String get() = input.name
    }
}

/** The texts of one reading: the writer's own words, and the same with the mistakes corrected. */
enum class TextVariant { AsWritten, Corrected }

/**
 * A text, where it came from and what the user changed in it. [readBy] is the reader that read it online and [heardBy]
 * the service that wrote it down online; both are null when that was done on the device. [edits] holds what the user made
 * of the running text of a variant; a variant that was not changed has no entry.
 */
data class SessionText(
    val source: Source,
    val result: RecognitionResult,
    val readBy: OnlineReader? = null,
    val heardBy: OnlineRecognizer? = null,
    val variant: TextVariant = if (result.corrected?.valueOrNull() == null) TextVariant.AsWritten else TextVariant.Corrected,
    val edits: Map<TextVariant, String> = emptyMap(),
) {
    /** True for a text that was heard, not read: what may be done with it is agreed to apart (decision 0051). */
    val isSpoken: Boolean get() = source is Source.Audio

    /** The corrected text; null when there is none to choose. */
    val corrected: PageText? get() = result.corrected?.valueOrNull()

    /** The text as the engine gave it, in the [variant] that is shown. */
    val shown: PageText get() = corrected?.takeIf { variant == TextVariant.Corrected } ?: result.asWritten

    /** The running text with the user's changes: what is translated. */
    val working: String get() = edits[variant] ?: shown.runningText

    val isEdited: Boolean get() = edits.isNotEmpty()

    /** The same with [text] as the running text of the shown variant; the text as it was read is no change. */
    fun edited(text: String): SessionText =
        copy(edits = if (text == shown.runningText) edits - variant else edits + (variant to text))
}

/**
 * The user's work on one text: the files to take it from, the text with the user's changes, and its translation. It
 * knows nothing of screens, settings or running jobs, so that an app can hold several of them.
 *
 * The [text] stays until another one takes its place: choosing a file or the other kind of input does not drop it, so it
 * may come from another file than the one chosen now ([textIsOfSource]).
 */
data class WorkSession(
    /** Which of the two files is read next. [image] and [audio] are both kept, so switching back and forth loses neither. */
    val inputKind: InputKind = InputKind.Image,
    val image: Source.Image? = null,
    val audio: Source.Audio? = null,
    val text: SessionText? = null,
    /** The translation of [text]; null until it is made, and after the other variant of the text is chosen. */
    val translation: Translation? = null,
) {
    /** The file that is read next; null while none of the chosen kind was picked. */
    val source: Source? get() = if (inputKind == InputKind.Audio) audio else image

    val result: RecognitionResult? get() = text?.result

    /** True when [text] came from the file chosen now, so that taking the text again gives a new version of it. */
    val textIsOfSource: Boolean get() = text != null && text.source == source

    /** The result of a doubted reading of the chosen image, which the hints offer to read again; else null. */
    val doubtedReading: RecognitionResult?
        get() = result?.takeIf { it.lowQuality && textIsOfSource && source is Source.Image }

    /** A new text takes the place of the old one and of its translation. */
    fun withText(newText: SessionText): WorkSession = copy(text = newText, translation = null)

    /**
     * Shows the other [variant] of the text, if it has one. The translation was made from the one shown before, so it goes.
     */
    fun showing(variant: TextVariant): WorkSession {
        val missing = variant == TextVariant.Corrected && text?.corrected == null
        if (text == null || missing || text.variant == variant) {
            return this
        }

        return copy(text = text.copy(variant = variant), translation = null)
    }
}
