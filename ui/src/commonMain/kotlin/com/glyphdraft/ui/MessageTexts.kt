package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.CameraProblem
import com.glyphdraft.core.DownloadProblem
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.PlaybackProblem
import com.glyphdraft.core.Problem
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.TranslationProblem
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.notice_already_in
import com.glyphdraft.ui.resources.notice_choose_file_again
import com.glyphdraft.ui.resources.notice_cleared
import com.glyphdraft.ui.resources.notice_copied
import com.glyphdraft.ui.resources.notice_edits_undone
import com.glyphdraft.ui.resources.notice_files_left_out
import com.glyphdraft.ui.resources.notice_files_listed
import com.glyphdraft.ui.resources.notice_key_enter_again
import com.glyphdraft.ui.resources.notice_key_needed
import com.glyphdraft.ui.resources.notice_key_needed_for_batch
import com.glyphdraft.ui.resources.notice_key_needed_to_record
import com.glyphdraft.ui.resources.notice_key_removed
import com.glyphdraft.ui.resources.notice_key_saved
import com.glyphdraft.ui.resources.notice_model_removed
import com.glyphdraft.ui.resources.notice_no_speech
import com.glyphdraft.ui.resources.notice_not_sent
import com.glyphdraft.ui.resources.notice_saved
import com.glyphdraft.ui.resources.notice_spoken_language
import com.glyphdraft.ui.resources.notice_target_needed
import com.glyphdraft.ui.resources.problem_as_told
import com.glyphdraft.ui.resources.problem_camera_no_photo
import com.glyphdraft.ui.resources.problem_camera_none
import com.glyphdraft.ui.resources.problem_camera_not_started
import com.glyphdraft.ui.resources.problem_clipboard
import com.glyphdraft.ui.resources.problem_file_choose_again
import com.glyphdraft.ui.resources.problem_file_chosen_not_allowed
import com.glyphdraft.ui.resources.problem_file_chosen_not_saved
import com.glyphdraft.ui.resources.problem_file_chosen_unreadable
import com.glyphdraft.ui.resources.problem_file_dialog
import com.glyphdraft.ui.resources.problem_file_drop
import com.glyphdraft.ui.resources.problem_file_drop_one
import com.glyphdraft.ui.resources.problem_file_folder_not_opened
import com.glyphdraft.ui.resources.problem_file_folder_not_writable
import com.glyphdraft.ui.resources.problem_file_missing
import com.glyphdraft.ui.resources.problem_file_no_app_to_open
import com.glyphdraft.ui.resources.problem_file_no_app_to_save
import com.glyphdraft.ui.resources.problem_file_not_allowed
import com.glyphdraft.ui.resources.problem_file_not_opened
import com.glyphdraft.ui.resources.problem_file_not_saved
import com.glyphdraft.ui.resources.problem_file_not_writable
import com.glyphdraft.ui.resources.problem_file_too_large
import com.glyphdraft.ui.resources.problem_file_unknown_kind
import com.glyphdraft.ui.resources.problem_file_unreadable
import com.glyphdraft.ui.resources.problem_language_unclear
import com.glyphdraft.ui.resources.problem_no_route
import com.glyphdraft.ui.resources.problem_nothing_to_translate
import com.glyphdraft.ui.resources.problem_screen_not_ready
import com.glyphdraft.ui.resources.problem_settings_not_saved
import com.glyphdraft.ui.resources.problem_unknown_service
import com.glyphdraft.ui.state.Message
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private const val BYTES_PER_MB = 1024L * 1024L

/** So many names of files a message has at most; the rest would fill the screen. */
internal const val NAMES_SHOWN = 5

/** The text [resource] with the [values] that belong in it; a value may be a text of its own. */
internal class Wording(val resource: StringResource, vararg val values: Any)

@Composable
internal fun textOf(message: Message): String = textOf(wordingOf(message))

@Composable
internal fun textOf(problem: Problem): String = textOf(wordingOf(problem))

@Composable
internal fun textOf(wording: Wording): String {
    val values =
        wording.values.map {
            when (it) {
                is Wording -> textOf(it)
                is String -> isolated(it)
                else -> it
            }
        }

    return stringResource(wording.resource, *values.toTypedArray())
}

internal fun wordingOf(message: Message): Wording =
    when (message) {
        is Message.Failed -> wordingOf(message.problem)
        Message.Copied -> Wording(Res.string.notice_copied)
        Message.Saved -> Wording(Res.string.notice_saved)
        Message.KeySaved -> Wording(Res.string.notice_key_saved)
        Message.KeyRemoved -> Wording(Res.string.notice_key_removed)
        is Message.KeyNeeded -> Wording(Res.string.notice_key_needed, message.service)
        is Message.KeyNeededForBatch -> Wording(Res.string.notice_key_needed_for_batch, message.service)
        is Message.KeyNeededToRecord -> Wording(Res.string.notice_key_needed_to_record, message.service)
        is Message.SpokenLanguageChanged -> Wording(Res.string.notice_spoken_language, wordingOf(message.language))
        is Message.KeyToEnterAgain -> Wording(Res.string.notice_key_enter_again, message.service)
        is Message.PackRemoved -> Wording(Res.string.notice_model_removed, wordingOf(message.pack.name))
        Message.TargetNeeded -> Wording(Res.string.notice_target_needed)
        Message.NotSent -> Wording(Res.string.notice_not_sent)
        is Message.AlreadyIn -> Wording(Res.string.notice_already_in, wordingOf(message.language))
        is Message.NoSpeechIn -> Wording(Res.string.notice_no_speech, message.fileName)
        Message.EditsUndone -> Wording(Res.string.notice_edits_undone)
        Message.Cleared -> Wording(Res.string.notice_cleared)
        is Message.FilesLeftOut -> Wording(Res.string.notice_files_left_out, message.names.joinToString(limit = NAMES_SHOWN))
        Message.FilesListedAlready -> Wording(Res.string.notice_files_listed)
        is Message.FileToChooseAgain -> Wording(Res.string.notice_choose_file_again, message.fileName)
    }

internal fun wordingOf(problem: Problem): Wording =
    when (problem) {
        is Problem.Other -> Wording(Res.string.problem_as_told, problem.message)
        Problem.ScreenNotReady -> Wording(Res.string.problem_screen_not_ready)
        is Problem.UnknownService -> Wording(Res.string.problem_unknown_service, problem.id)
        is Problem.SettingsNotSaved -> Wording(Res.string.problem_settings_not_saved, problem.detail)
        Problem.ClipboardUnreadable -> Wording(Res.string.problem_clipboard)
        is FileProblem -> wordingOf(problem)
        is CameraProblem -> wordingOf(problem)
        is TranslationProblem -> wordingOf(problem)
        is ImageProblem -> wordingOf(problem)
        is AudioProblem -> wordingOf(problem)
        is PlaybackProblem -> wordingOf(problem)
        is RecordingProblem -> wordingOf(problem)
        is ModelProblem -> wordingOf(problem)
        is DownloadProblem -> wordingOf(problem)
        is ApiKeyProblem -> wordingOf(problem)
        is OnlineProblem -> wordingOf(problem)
    }

private fun wordingOf(problem: FileProblem): Wording =
    when (problem) {
        is FileProblem.TooLarge ->
            Wording(Res.string.problem_file_too_large, problem.name, problem.sizeBytes / BYTES_PER_MB, ImageInput.MAX_BYTES / BYTES_PER_MB)

        is FileProblem.Missing -> Wording(Res.string.problem_file_missing, problem.name)
        is FileProblem.Unreadable ->
            withNameIfKnown(problem.name, Res.string.problem_file_unreadable, Res.string.problem_file_chosen_unreadable, problem.detail)

        is FileProblem.NotOpened -> Wording(Res.string.problem_file_not_opened, problem.name)
        is FileProblem.NotAllowed ->
            withNameIfKnown(problem.name, Res.string.problem_file_not_allowed, Res.string.problem_file_chosen_not_allowed)

        is FileProblem.NotSaved ->
            withNameIfKnown(problem.name, Res.string.problem_file_not_saved, Res.string.problem_file_chosen_not_saved, problem.detail)

        FileProblem.NotWritable -> Wording(Res.string.problem_file_not_writable)
        is FileProblem.FolderNotWritable -> Wording(Res.string.problem_file_folder_not_writable, problem.folder)
        is FileProblem.FolderNotOpened -> Wording(Res.string.problem_file_folder_not_opened, problem.folder, problem.detail)
        is FileProblem.UnknownKind ->
            Wording(Res.string.problem_file_unknown_kind, problem.name, problem.images.joinToString(), problem.audio.joinToString())

        FileProblem.NotOneDropped -> Wording(Res.string.problem_file_drop_one)
        is FileProblem.DropFailed -> Wording(Res.string.problem_file_drop, problem.detail)
        is FileProblem.DialogFailed -> Wording(Res.string.problem_file_dialog, problem.detail)
        FileProblem.NoAppToOpen -> Wording(Res.string.problem_file_no_app_to_open)
        FileProblem.NoAppToSave -> Wording(Res.string.problem_file_no_app_to_save)
        FileProblem.ToChooseAgain -> Wording(Res.string.problem_file_choose_again)
    }

/** [named] with the [name] before the [others]; without a name [unnamed], which has the others only. */
private fun withNameIfKnown(name: String?, named: StringResource, unnamed: StringResource, vararg others: Any): Wording =
    if (name == null) Wording(unnamed, *others) else Wording(named, name, *others)

private fun wordingOf(problem: CameraProblem): Wording =
    when (problem) {
        CameraProblem.NotStarted -> Wording(Res.string.problem_camera_not_started)
        CameraProblem.NoCamera -> Wording(Res.string.problem_camera_none)
        CameraProblem.NoPhoto -> Wording(Res.string.problem_camera_no_photo)
    }

private fun wordingOf(problem: TranslationProblem): Wording =
    when (problem) {
        is TranslationProblem.NoRoute -> Wording(Res.string.problem_no_route, wordingOf(problem.from), wordingOf(problem.to))
        TranslationProblem.LanguageUnclear -> Wording(Res.string.problem_language_unclear)
        TranslationProblem.NothingToTranslate -> Wording(Res.string.problem_nothing_to_translate)
    }
