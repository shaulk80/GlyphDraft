package com.glyphdraft.ui

import androidx.compose.material3.Text
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText

internal const val TRANSLATE_ON_DEVICE_NOTE = "Text is translated on this device; only the language models are downloaded, once."

internal const val TRANSLATION_MODEL_TITLE = "Model that translates"

internal const val TRANSLATED_HERE_LINE = "Translated on this device."

internal const val READ_HERE_LINE = "Read on this device."

internal const val HEARD_HERE_LINE = "Heard on this device; the audio was not sent."

internal fun translatingLine(translator: OnlineTranslator?): String =
    if (translator == null) "Translating…" else "Translating online with ${translator.name}…"

/** [models] are the names of those that answered; none leaves the model out. */
internal fun translatedOnlineLine(translator: OnlineTranslator, models: List<String> = emptyList()): String =
    "Translated online by ${translator.name}${withModels(models)}: the text was sent there."

internal fun readOnlineLine(readerName: String, model: String? = null): String =
    "Read online by $readerName${withModels(listOfNotNull(model))}: the image was sent there."

private fun withModels(models: List<String>): String {
    if (models.isEmpty()) {
        return ""
    }

    return ", model ${models.joinToString(" and ")}"
}

/** What the Result screen says about the step that read the text, in plain words. */
internal fun readStepLine(text: ReadText): String =
    when {
        text.isSpoken -> text.heardBy?.let { heardOnlineLine(it.name) } ?: HEARD_HERE_LINE
        text.readBy != null -> readOnlineLine(text.readBy.name, text.result.onlineModel)
        else -> READ_HERE_LINE
    }

/** What the Result screen says about the step that translated the text, in plain words. */
internal fun translationStepLine(state: AppState): String {
    val translator = state.translatedBy
    if (translator == null) {
        return TRANSLATED_HERE_LINE
    }

    return translatedOnlineLine(translator, state.session.translation?.onlineModels.orEmpty())
}
