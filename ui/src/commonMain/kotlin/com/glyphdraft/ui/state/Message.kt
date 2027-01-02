package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Problem

/** What a [Notice] tells the user: a fact with its values, which the screens word in the language of the app. */
sealed interface Message {
    data class Failed(val problem: Problem) : Message

    data object Copied : Message

    data object Saved : Message

    data object KeySaved : Message

    data object KeyRemoved : Message

    /** Reading online with [service] was asked for, and there is no key for it. */
    data class KeyNeeded(val service: String) : Message

    /** A run of the batch would send something to [service], and there is no key for it. */
    data class KeyNeededForBatch(val service: String) : Message

    /** A recording would send something to [service], and there is no key for it. */
    data class KeyNeededToRecord(val service: String) : Message

    /** The language spoken was changed while recording: [language] counts from the last words on. */
    data class SpokenLanguageChanged(val language: Language) : Message

    /** As [KeyNeeded], but there is a key that cannot be read. */
    data class KeyToEnterAgain(val service: String) : Message

    data class PackRemoved(val pack: ModelPack) : Message

    /** Translating was asked for without a language to translate into. */
    data object TargetNeeded : Message

    /** The user did not agree to send the text, so there is no translation. */
    data object NotSent : Message

    /** The text needs no translation. */
    data class AlreadyIn(val language: Language) : Message

    data class NoSpeechIn(val fileName: String) : Message

    data object EditsUndone : Message

    data object Cleared : Message

    /** The batch does not take the files [names]: they are neither images nor audio. */
    data class FilesLeftOut(val names: List<String>) : Message

    /** Every file that was chosen for the batch is in its list already. */
    data object FilesListedAlready : Message

    /** The system closed the app in the background, and the chosen file is gone. */
    data class FileToChooseAgain(val fileName: String) : Message
}
