package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.heard_here
import com.glyphdraft.ui.resources.heard_online
import com.glyphdraft.ui.resources.read_here
import com.glyphdraft.ui.resources.read_online
import com.glyphdraft.ui.resources.read_online_with_model
import com.glyphdraft.ui.resources.translated_here
import com.glyphdraft.ui.resources.translated_here_via
import com.glyphdraft.ui.resources.translated_online
import com.glyphdraft.ui.resources.translated_online_with_model
import com.glyphdraft.ui.resources.translating
import com.glyphdraft.ui.resources.translating_online
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.routeInfo
import org.jetbrains.compose.resources.stringResource

internal const val TRANSLATE_ON_DEVICE_NOTE = "Text is translated on this device; only the language models are downloaded, once."

internal const val TRANSLATION_MODEL_TITLE = "Model that translates"

@Composable
internal fun translatingLine(translator: OnlineTranslator?): String =
    if (translator == null) {
        stringResource(Res.string.translating)
    } else {
        stringResource(Res.string.translating_online, translator.name)
    }

/** What the app says about the step that read or heard the text, in plain words. */
@Composable
internal fun readStepLine(text: ReadText): String {
    val model = text.result.onlineModel
    return when {
        text.heardBy != null -> stringResource(Res.string.heard_online, text.heardBy.name)
        text.isSpoken -> stringResource(Res.string.heard_here)
        text.readBy == null -> stringResource(Res.string.read_here)
        model == null -> stringResource(Res.string.read_online, text.readBy.name)
        else -> stringResource(Res.string.read_online_with_model, text.readBy.name, model)
    }
}

/** What the app says about the step that translated the text: who did it and, on the device, through which languages. */
@Composable
internal fun translationStepLine(state: AppState): String {
    val translation = state.session.translation
    val translator = state.translatedBy
    if (translator != null) {
        val models = translation?.onlineModels.orEmpty()
        return if (models.isEmpty()) {
            stringResource(Res.string.translated_online, translator.name)
        } else {
            stringResource(Res.string.translated_online_with_model, translator.name, joinedNames(models))
        }
    }

    val via = translation?.let { state.routeInfo(it.from, it.to) }?.via.orEmpty()
    return if (via.isEmpty()) stringResource(Res.string.translated_here) else stringResource(Res.string.translated_here_via, namesOf(via))
}
