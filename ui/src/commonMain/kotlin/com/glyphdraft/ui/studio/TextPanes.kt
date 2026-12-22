package com.glyphdraft.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Translation
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.CLEAR_LABEL
import com.glyphdraft.ui.COPY_LABEL
import com.glyphdraft.ui.CorrectionHeader
import com.glyphdraft.ui.DoubtedReadingHint
import com.glyphdraft.ui.EXPERIMENTAL_HINT
import com.glyphdraft.ui.HIDE_LINES_LABEL
import com.glyphdraft.ui.HintCard
import com.glyphdraft.ui.HintLine
import com.glyphdraft.ui.NOT_TRANSLATED_HINT
import com.glyphdraft.ui.OWN_TEXT_LINE
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.PAGE_LINES_NOTE
import com.glyphdraft.ui.ReadOnlyText
import com.glyphdraft.ui.SAVE_LABEL
import com.glyphdraft.ui.SHOW_LINES_LABEL
import com.glyphdraft.ui.TRANSLATED_HERE_LINE
import com.glyphdraft.ui.TRANSLATE_AGAIN_LABEL
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.TextEditor
import com.glyphdraft.ui.TranslatedWords
import com.glyphdraft.ui.UNDO_EDITS_LABEL
import com.glyphdraft.ui.changeHint
import com.glyphdraft.ui.leftUntranslated
import com.glyphdraft.ui.readStepLine
import com.glyphdraft.ui.rememberCopier
import com.glyphdraft.ui.rememberTextOwner
import com.glyphdraft.ui.speechAccuracyNote
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.routeInfo
import com.glyphdraft.ui.translationStepLine

internal const val EDITED_TAG = "Edited"
internal const val SHORT_SAVE_LABEL = "Save"
internal const val OUTDATED_TAG = "Outdated"
internal const val RECOGNIZE_NOW_LABEL = "Recognize now"
internal const val NO_TARGET_HINT = "No language to translate into is chosen."

/** A phone has room for the words only, and marks an outdated translation on its tab. */
private val AppState.isOnPhone: Boolean get() = layout == AppLayout.Phone

private fun headIcon(icon: ImageVector, state: AppState): ImageVector? = icon.takeUnless { state.isOnPhone }

private fun saveLabel(state: AppState): String = if (state.isOnPhone) SHORT_SAVE_LABEL else SAVE_LABEL

/**
 * The text to read, correct or write. While the user is [typing] on the keyboard of a phone there is little height, so only
 * the text shows.
 */
@Composable
internal fun TextPane(state: AppState, controller: AppController, lines: PageLines, modifier: Modifier, typing: Boolean = false) {
    val read = state.session.read
    Pane(modifier) {
        val copy = rememberCopier(controller)
        val text = state.session.working
        PaneHead(
            "Text",
            tags = {
                read?.let { Tag(languageTag(it)) }
                if (read?.isEdited == true && !state.isOnPhone) {
                    Tag(EDITED_TAG)
                }
            },
        ) {
            TextAction(COPY_LABEL, { copy(text) }, text.isNotEmpty(), headIcon(AppIcons.Copy, state), COPY_TEXT_ITEM)
            TextAction(saveLabel(state), controller::saveText, state.canSaveText, headIcon(AppIcons.Save, state), SAVE_TEXT_ITEM)
            TextAction(CLEAR_LABEL, controller.edits::clear, state.canClear, headIcon(AppIcons.Clear, state), CLEAR_ITEM)
        }
        PaneProgress(state, Activity.Recognizing)
        if (!typing) {
            CorrectionHeader(state, controller)
        }
        key(rememberTextOwner(state)) {
            TextArea(Modifier.weight(1f)) { height ->
                if (!typing) {
                    OtherFileHint(state, controller)
                    read?.let { DoubtedReadingHint(it.result, state, controller) }
                }
                if (read != null && lines.showFor(read)) {
                    ReadOnlyText(read.shown.text)
                } else {
                    TextEditor(state, controller, minHeight = height)
                }
            }
        }
        if (!typing) {
            TextFoot(state, controller, lines)
        }
    }
}

private fun languageTag(read: ReadText): String {
    val how = if (read.result.detected) "detected" else "chosen"
    return "${read.result.language.displayName}, $how"
}

/** Where the text came from, what to expect of it, and the other ways to look at it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextFoot(state: AppState, controller: AppController, lines: PageLines) {
    val read = state.session.read
    if (read == null) {
        if (state.session.text != null) {
            SmallText(OWN_TEXT_LINE)
        }
        return
    }

    val showsLines = lines.showFor(read)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SmallText(if (showsLines) PAGE_LINES_NOTE else footLine(state, read))
        if (read.hasPageLines) {
            TextAction(if (showsLines) HIDE_LINES_LABEL else SHOW_LINES_LABEL, { lines.switch(read) })
        }
        if (read.isEdited) {
            TextAction(UNDO_EDITS_LABEL, controller.edits::undoAll, enabled = state.canUndoAll)
        }
    }
}

private fun footLine(state: AppState, read: ReadText): String {
    val accuracy = if (read.isSpoken && read.heardBy == null) speechAccuracyNote(state, read.result.language) else null
    return listOfNotNull(readStepLine(read), accuracy).joinToString(" ")
}

/** Says that the text is not of the file beside it, which is easy to miss, and offers to recognize that file. */
@Composable
private fun OtherFileHint(state: AppState, controller: AppController) {
    val read = state.session.read
    val chosen = state.inputName
    if (read == null || chosen == null || state.session.textIsOfSource || state.activity == Activity.Recognizing) {
        return
    }

    HintLine(otherFileNote(read.name, chosen)) {
        OutlinedAction(RECOGNIZE_NOW_LABEL, controller::recognize, enabled = state.canRecognize, icon = AppIcons.Recognize)
    }
}

internal fun otherFileNote(textName: String, chosenName: String): String =
    "This text is from $textName; $chosenName is not recognized yet."

/** The translation of the text, which stays, marked as outdated, until a new one is made. */
@Composable
internal fun TranslationPane(state: AppState, controller: AppController, modifier: Modifier) {
    val translation = state.session.translation
    Pane(modifier) {
        val copy = rememberCopier(controller)
        PaneHead(
            "Translation",
            tags = {
                translation?.let { Tag(it.to.displayName) }
                if (state.session.isOutdated && !state.isOnPhone) {
                    Tag(OUTDATED_TAG, warns = true)
                }
            },
        ) {
            TextAction(COPY_LABEL, { copy(translation?.text.orEmpty()) }, translation != null, headIcon(AppIcons.Copy, state), COPY_TRANSLATION_ITEM)
            TextAction(
                saveLabel(state),
                controller::saveTranslation,
                state.canSaveTranslation,
                headIcon(AppIcons.Save, state),
                SAVE_TRANSLATION_ITEM,
            )
        }
        PaneProgress(state, Activity.Translating)
        // Keyed, so that a new translation shows from its top.
        key(translation) {
            TextArea(Modifier.weight(1f), isOutput = true) { height ->
                if (state.leftUntranslated) {
                    HintCard(NOT_TRANSLATED_HINT)
                }
                if (translation == null) {
                    EmptyTranslation(state, height)
                } else {
                    TranslationHints(translation, state, controller)
                    TranslatedWords(translation.text, state.session.isOutdated)
                }
            }
        }
        translation?.let { SmallText(translatedLine(state, it)) }
    }
}

@Composable
private fun EmptyTranslation(state: AppState, height: Dp) {
    if (state.leftUntranslated) {
        return
    }

    val target = state.target
    val text = if (target == null) NO_TARGET_HINT else awaitedTranslation(target.displayName)
    Box(Modifier.fillMaxWidth().heightIn(min = height), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}

internal fun awaitedTranslation(language: String): String = "The translation into $language appears here."

/**
 * What to know before relying on the translation, with the way to a new one when the text or the language has changed; a
 * phone has that among its fixed buttons.
 */
@Composable
private fun TranslationHints(translation: Translation, state: AppState, controller: AppController) {
    if (state.activity != Activity.Translating) {
        changeHint(state, translation)?.let { hint ->
            if (state.isOnPhone) {
                HintCard(hint)
            } else {
                HintLine(hint) {
                    OutlinedAction(TRANSLATE_AGAIN_LABEL, controller::translate, enabled = state.canTranslate, icon = AppIcons.Translate)
                }
            }
        }
    }
    if (state.routeInfo(translation.from, translation.to)?.experimental == true) {
        HintCard(EXPERIMENTAL_HINT)
    }
}

/** Who translated it, and through which languages. */
private fun translatedLine(state: AppState, translation: Translation): String {
    val via = state.routeInfo(translation.from, translation.to)?.viaPhrase
    if (state.translatedBy != null || via == null) {
        return translationStepLine(state)
    }

    return "${TRANSLATED_HERE_LINE.removeSuffix(".")}, $via."
}
