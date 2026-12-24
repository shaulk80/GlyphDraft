package com.glyphdraft.core

/**
 * Something is wrong with the models on the device, or with what runs them. A detail is for whoever looks into it: what
 * the runtime or the system said, or what does not fit in the files, in English.
 */
sealed interface ModelProblem : Problem {
    /** The models that read [language]. */
    data class NotInstalled(val language: Language) : ModelProblem

    /** No model that reads is installed. */
    data object NoneInstalled : ModelProblem

    data object SpeechNotInstalled : ModelProblem

    data class DirectionNotInstalled(val from: Language, val to: Language) : ModelProblem

    data object NoHebrewReader : ModelProblem

    /** The files are there, but no model can be made of them. */
    data class Unusable(val detail: String) : ModelProblem

    /** The model stopped while it worked. */
    data class Failed(val detail: String) : ModelProblem

    /** A native library of the app, such as Tesseract. */
    data class LibraryNotLoaded(val library: String, val detail: String) : ModelProblem

    data class UnknownPack(val id: String) : ModelProblem

    data class NotRemoved(val detail: String) : ModelProblem
}

/** A model could not be downloaded. A file is named by its path in the models folder. */
sealed interface DownloadProblem : Problem {
    data object Unreachable : DownloadProblem

    /** The server answered with an HTTP [status] in place of the file. */
    data class Refused(val file: String, val status: Int) : DownloadProblem

    data class Failed(val file: String, val detail: String) : DownloadProblem

    data class TooLong(val file: String, val expectedBytes: Long) : DownloadProblem

    data class Incomplete(val file: String, val receivedBytes: Long, val expectedBytes: Long) : DownloadProblem

    data class WrongChecksum(val file: String) : DownloadProblem
}
