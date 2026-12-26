package com.glyphdraft.ui.state

import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Problem
import com.glyphdraft.core.Translation

/** How taking the text from a file ended. */
internal sealed interface TextResult

/** How translating a text ended. */
internal sealed interface TranslationResult

/** The [text] of the file; the engine may doubt it ([com.glyphdraft.core.RecognitionResult.lowQuality]). */
internal data class TextTaken(val text: ReadText) : TextResult

/** Nobody speaks in the audio. Its language is then a guess, so there is no text to show or to save. */
internal data object NoSpeech : TextResult

internal data class Translated(val translation: Translation) : TranslationResult

/** The text is in the target language, so there was nothing to do. */
internal data object AlreadyInTarget : TranslationResult

/** The translation on the device needs [packs], which are not installed. Nothing was translated. */
internal data class ModelsMissing(val packs: List<ModelPack>) : TranslationResult

/** The step would send something to a service that the user did not agree to. Nothing was sent. */
internal data class ConsentMissing(val request: ConsentRequest) : TextResult, TranslationResult

internal data class StepFailed(val problem: Problem) : TextResult, TranslationResult
