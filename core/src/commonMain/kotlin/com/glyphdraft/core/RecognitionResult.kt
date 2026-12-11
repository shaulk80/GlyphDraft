package com.glyphdraft.core

/**
 * Text read from an image or heard in audio (a [SpeechRecognizer] has no lines or page: its line breaks are all meant).
 * [text] keeps the lines of the image, with an empty line where the image has a gap between
 * blocks. [runningText] is the same text with the lines that the page wrapped joined, so that every line break left in
 * it is meant: it is what gets translated (decision 0021). [language] is the language of the text: the hint when one was
 * given, else the detected one. [lowQuality] is true when the engine doubts the text, typically because the models of the
 * page's language are not installed or another language was chosen: the screen then tells the user so instead of showing
 * the text as a result. [corrected] is the same page with the writer's mistakes corrected (decision 0026): null unless
 * that was asked for and the engine can correct, and a failure with a message for the user when it was asked for and no
 * corrected text came. [onlineModel] is the name of the model that answered an online reading, which is not always the
 * one that was asked (a declined request is answered by another); null for reading on the device.
 */
data class RecognitionResult(
    val text: String,
    val language: Language,
    val detected: Boolean,
    val lowQuality: Boolean = false,
    val runningText: String = text,
    val corrected: Outcome<PageText>? = null,
    val onlineModel: String? = null,
) {
    /** The text as the engine read it, the writer's mistakes included. */
    val asWritten: PageText get() = PageText(text, runningText)
}
