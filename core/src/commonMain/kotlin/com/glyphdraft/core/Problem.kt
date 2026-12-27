package com.glyphdraft.core

/**
 * Why something failed: a fact with its values, not a sentence. The UI has the words for each of them, in the language of
 * the app (decision 0065). Its [toString] is what the log says, so a value must never hold an API key or the user's text.
 */
sealed interface Problem {
    /**
     * A problem that has no words of its own: the user sees [message] as it is, in English. For what only the log is told,
     * and for a fault inside the app that [ModelProblem] then has as its detail.
     */
    data class Other(val message: String) : Problem {
        override fun toString(): String = message
    }

    /** The system's own screen cannot be shown at this moment. */
    data object ScreenNotReady : Problem

    /** The settings name an online service that this version does not have. */
    data class UnknownService(val id: String) : Problem

    data object ClipboardUnreadable : Problem

    data class SettingsNotSaved(val detail: String) : Problem
}

/** A file could not be chosen, opened or saved. A name is null when it is not known; a detail is what the system said. */
sealed interface FileProblem : Problem {
    data class TooLarge(val name: String, val sizeBytes: Long) : FileProblem

    data class Missing(val name: String) : FileProblem

    data class Unreadable(val name: String?, val detail: String) : FileProblem

    data class NotOpened(val name: String) : FileProblem

    /** The system does not let the app open the file. */
    data class NotAllowed(val name: String?) : FileProblem

    data class NotSaved(val name: String?, val detail: String) : FileProblem

    /** The system gave nothing to write the text to. */
    data object NotWritable : FileProblem

    /** The [folder] that the texts go to is gone, or the system does not let the app write to it. */
    data class FolderNotWritable(val folder: String) : FileProblem

    /** The file manager could not show the [folder]. */
    data class FolderNotOpened(val folder: String, val detail: String) : FileProblem

    /** Not a kind of file that the app takes: [images] and [audio] are the name extensions that it does. */
    data class UnknownKind(val name: String, val images: List<String>, val audio: List<String>) : FileProblem

    /** Not exactly one file was dropped on the window. */
    data object NotOneDropped : FileProblem

    data class DropFailed(val detail: String) : FileProblem

    /** The system's file dialog could not be shown. */
    data class DialogFailed(val detail: String) : FileProblem

    /** The device has no app to choose a file with. */
    data object NoAppToOpen : FileProblem

    /** The device has no app to choose a place for a new file with. */
    data object NoAppToSave : FileProblem

    /** The app was closed since, and does not have the file any more. */
    data object ToChooseAgain : FileProblem
}

/** The camera gave no photo. */
sealed interface CameraProblem : Problem {
    data object NotStarted : CameraProblem

    data object NoCamera : CameraProblem

    data object NoPhoto : CameraProblem
}

/** A text could not be translated. */
sealed interface TranslationProblem : Problem {
    data class NoRoute(val from: Language, val to: Language) : TranslationProblem

    /** The language of a text that the user wrote was neither chosen nor detected. */
    data object LanguageUnclear : TranslationProblem

    data object NothingToTranslate : TranslationProblem
}

/** What the system says of this failure, for the detail of a [Problem]; its kind when it says nothing. */
val Throwable.detail: String get() = message ?: toString()
