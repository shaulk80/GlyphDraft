package com.glyphdraft.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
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
import com.glyphdraft.ui.CorrectionHeader
import com.glyphdraft.ui.DoubtedReadingHint
import com.glyphdraft.ui.HintCard
import com.glyphdraft.ui.HintLine
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.ReadOnlyText
import com.glyphdraft.ui.TextAction
import com.glyphdraft.ui.TextEditor
import com.glyphdraft.ui.TranslatedWords
import com.glyphdraft.ui.asEntry
import com.glyphdraft.ui.changeHint
import com.glyphdraft.ui.isolated
import com.glyphdraft.ui.leftUntranslated
import com.glyphdraft.ui.nameOf
import com.glyphdraft.ui.phone.TypingActions
import com.glyphdraft.ui.readStepLine
import com.glyphdraft.ui.rememberCopier
import com.glyphdraft.ui.rememberTextOwner
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.clear
import com.glyphdraft.ui.resources.clear_all
import com.glyphdraft.ui.resources.copy
import com.glyphdraft.ui.resources.copy_the_translation
import com.glyphdraft.ui.resources.copy_whole_text
import com.glyphdraft.ui.resources.draft
import com.glyphdraft.ui.resources.draft_again
import com.glyphdraft.ui.resources.draft_note
import com.glyphdraft.ui.resources.draft_waits
import com.glyphdraft.ui.resources.language_chosen
import com.glyphdraft.ui.resources.language_detected
import com.glyphdraft.ui.resources.page_lines_hide
import com.glyphdraft.ui.resources.page_lines_note
import com.glyphdraft.ui.resources.page_lines_show
import com.glyphdraft.ui.resources.recognize_now
import com.glyphdraft.ui.resources.save
import com.glyphdraft.ui.resources.save_as
import com.glyphdraft.ui.resources.save_text_as
import com.glyphdraft.ui.resources.save_translation_as
import com.glyphdraft.ui.resources.text_edited
import com.glyphdraft.ui.resources.text_of_other_file
import com.glyphdraft.ui.resources.text_own
import com.glyphdraft.ui.resources.text_title
import com.glyphdraft.ui.resources.translate_again
import com.glyphdraft.ui.resources.translation_after_stop
import com.glyphdraft.ui.resources.translation_awaited
import com.glyphdraft.ui.resources.translation_experimental_hint
import com.glyphdraft.ui.resources.translation_later
import com.glyphdraft.ui.resources.translation_no_target
import com.glyphdraft.ui.resources.translation_not_made_hint
import com.glyphdraft.ui.resources.translation_outdated
import com.glyphdraft.ui.resources.translation_title
import com.glyphdraft.ui.resources.undo_all_edits
import com.glyphdraft.ui.speechAccuracyNote
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.routeInfo
import com.glyphdraft.ui.state.shownWords
import com.glyphdraft.ui.translationStepLine
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** A phone has room for the words only, and marks an outdated translation on its tab. */
private val AppState.isOnPhone: Boolean get() = layout == AppLayout.Phone

private fun headIcon(icon: ImageVector, state: AppState): ImageVector? = icon.takeUnless { state.isOnPhone }

private fun saveLabel(state: AppState): StringResource = if (state.isOnPhone) Res.string.save else Res.string.save_as

/** On a phone the pane that a step fills shows only how far the step is. */
private val AppState.hidesText: Boolean get() = isOnPhone && activity == Activity.Recognizing

private val AppState.hidesTranslation: Boolean
    get() = isOnPhone && (activity == Activity.Translating || (activity == Activity.Recognizing && translatesAfter && target != null))

/**
 * The text to read, correct or write. While the user is [typing] on the keyboard of a phone there is little height, so only
 * the text shows.
 */
@Composable
internal fun TextPane(state: AppState, controller: AppController, lines: PageLines, modifier: Modifier, typing: Boolean = false) {
    val read = state.session.read
    Pane(modifier) {
        PaneHead(
            stringResource(Res.string.text_title),
            tags = {
                read?.let { Tag(languageTag(it)) }
                if (read?.isDraft == true) {
                    Tag(stringResource(Res.string.draft), if (state.busy) TagTone.Good else TagTone.Warning)
                }
                if (read?.isEdited == true && !state.isOnPhone) {
                    Tag(stringResource(Res.string.text_edited))
                }
            },
        ) {
            if (typing) {
                TypingActions(state, controller)
            } else {
                TextActions(state, controller)
            }
        }
        if (state.hidesText) {
            PaneBusy(state, Modifier.weight(1f))
        } else {
            TextBody(state, controller, lines, typing)
        }
    }
}

@Composable
internal fun TextActions(state: AppState, controller: AppController) {
    val copy = rememberCopier(controller)
    val text = state.shownWords
    val shown = !state.hidesText
    HeadAction(Res.string.copy, Res.string.copy_whole_text, shown && text.isNotEmpty(), headIcon(AppIcons.Copy, state)) { copy(text) }
    HeadAction(
        saveLabel(state),
        Res.string.save_text_as,
        shown && state.canSaveText,
        headIcon(AppIcons.Save, state),
        controller::saveText,
    )
    HeadAction(
        Res.string.clear,
        Res.string.clear_all,
        shown && state.canClear,
        headIcon(AppIcons.Clear, state),
        controller.edits::clear,
    )
}

/** The two panes have the same short words in their heads, so the [description] says which text is meant. */
@Composable
private fun HeadAction(label: StringResource, description: StringResource, enabled: Boolean, icon: ImageVector?, onClick: () -> Unit) {
    TextAction(stringResource(label), onClick, enabled, icon, stringResource(description))
}

/** The text with what is said about it above and below. */
@Composable
private fun ColumnScope.TextBody(state: AppState, controller: AppController, lines: PageLines, typing: Boolean) {
    val read = state.session.read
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

@Composable
private fun languageTag(read: ReadText): String {
    val tag = if (read.result.detected) Res.string.language_detected else Res.string.language_chosen
    return stringResource(tag, nameOf(read.result.language))
}

/** Where the text came from, what to expect of it, and the other ways to look at it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextFoot(state: AppState, controller: AppController, lines: PageLines) {
    val read = state.session.read
    if (read == null) {
        if (state.session.text != null) {
            SmallText(stringResource(Res.string.text_own))
        }
        return
    }

    val showsLines = lines.showFor(read)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        SmallText(if (showsLines) stringResource(Res.string.page_lines_note) else footLine(state, read))
        if (read.hasPageLines) {
            val label = if (showsLines) Res.string.page_lines_hide else Res.string.page_lines_show
            TextAction(stringResource(label), { lines.switch(read) })
        }
        if (read.isDraft && state.session.textIsOfSource && !state.busy) {
            TextAction(stringResource(Res.string.draft_again), controller::recognize, enabled = state.canRecognize)
        }
        if (read.isEdited) {
            TextAction(stringResource(Res.string.undo_all_edits), controller.edits::undoAll, enabled = state.canUndoAll)
        }
    }
}

@Composable
private fun footLine(state: AppState, read: ReadText): String {
    if (read.isDraft) {
        return stringResource(if (state.activity == Activity.Recognizing) Res.string.draft_waits else Res.string.draft_note)
    }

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

    HintLine(stringResource(Res.string.text_of_other_file, isolated(read.name), isolated(chosen))) {
        OutlinedAction(
            stringResource(Res.string.recognize_now),
            controller::recognize,
            enabled = state.canRecognize,
            icon = AppIcons.Recognize,
        )
    }
}

/** The translation of the text, which stays, marked as outdated, until a new one is made. */
@Composable
internal fun TranslationPane(state: AppState, controller: AppController, modifier: Modifier) {
    val translation = state.session.translation
    val shown = !state.hidesTranslation
    Pane(modifier) {
        val copy = rememberCopier(controller)
        PaneHead(
            stringResource(Res.string.translation_title),
            tags = {
                translation?.let { Tag(nameOf(it.to).asEntry()) }
                if (state.session.isOutdated && !state.isOnPhone) {
                    Tag(stringResource(Res.string.translation_outdated), TagTone.Warning)
                }
            },
        ) {
            HeadAction(
                Res.string.copy,
                Res.string.copy_the_translation,
                shown && translation != null,
                headIcon(AppIcons.Copy, state),
            ) { copy(translation?.text.orEmpty()) }
            HeadAction(
                saveLabel(state),
                Res.string.save_translation_as,
                shown && state.canSaveTranslation,
                headIcon(AppIcons.Save, state),
                controller::saveTranslation,
            )
        }
        if (shown) {
            TranslationBody(state, controller)
        } else {
            PaneBusy(state, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ColumnScope.TranslationBody(state: AppState, controller: AppController) {
    val translation = state.session.translation
    PaneProgress(state, Activity.Translating)
    // Keyed, so that a new translation shows from its top.
    key(translation) {
        TextArea(Modifier.weight(1f), isOutput = true) { height ->
            if (state.leftUntranslated) {
                HintCard(stringResource(Res.string.translation_not_made_hint))
            }
            if (translation == null) {
                EmptyTranslation(state, height)
            } else {
                TranslationHints(translation, state, controller)
                TranslatedWords(translation.text, state.session.isOutdated)
            }
        }
    }
    if (translation != null) {
        SmallText(translationStepLine(state))
    }
}

@Composable
private fun EmptyTranslation(state: AppState, height: Dp) {
    if (state.leftUntranslated) {
        return
    }

    val target = state.target
    val plan = state.recording?.plan
    val text =
        when {
            target == null -> stringResource(Res.string.translation_no_target)
            plan == null -> stringResource(Res.string.translation_awaited, nameOf(target))
            plan.translate -> stringResource(Res.string.translation_after_stop, nameOf(target))
            else -> stringResource(Res.string.translation_later)
        }
    Box(Modifier.fillMaxWidth().heightIn(min = height), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center)
    }
}

/**
 * What to know before relying on the translation, with the way to a new one when the text or the language has changed; a
 * phone has that among its fixed buttons.
 */
@Composable
private fun TranslationHints(translation: Translation, state: AppState, controller: AppController) {
    if (state.activity != Activity.Translating && state.activity != Activity.Recording) {
        changeHint(state, translation)?.let { hint ->
            if (state.isOnPhone) {
                HintCard(hint)
            } else {
                HintLine(hint) {
                    OutlinedAction(
                        stringResource(Res.string.translate_again),
                        controller::translate,
                        enabled = state.canTranslate,
                        icon = AppIcons.Translate,
                    )
                }
            }
        }
    }
    if (state.routeInfo(translation.from, translation.to)?.experimental == true) {
        HintCard(stringResource(Res.string.translation_experimental_hint))
    }
}
