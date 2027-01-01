package com.glyphdraft.ui

import com.glyphdraft.core.AnswerEnd
import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.DownloadProblem
import com.glyphdraft.core.ImageProblem
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.OnlineProblem
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.PlaybackProblem
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.notice_no_speech
import com.glyphdraft.ui.resources.problem_audio_damaged
import com.glyphdraft.ui.resources.problem_audio_decoder_stopped
import com.glyphdraft.ui.resources.problem_audio_mp3_rate
import com.glyphdraft.ui.resources.problem_audio_other_kind
import com.glyphdraft.ui.resources.problem_audio_samples
import com.glyphdraft.ui.resources.problem_audio_strange
import com.glyphdraft.ui.resources.problem_audio_unknown_kind
import com.glyphdraft.ui.resources.problem_audio_wav
import com.glyphdraft.ui.resources.problem_audio_wav_encoding
import com.glyphdraft.ui.resources.problem_download_checksum
import com.glyphdraft.ui.resources.problem_download_failed
import com.glyphdraft.ui.resources.problem_download_incomplete
import com.glyphdraft.ui.resources.problem_download_refused
import com.glyphdraft.ui.resources.problem_download_too_long
import com.glyphdraft.ui.resources.problem_download_unreachable
import com.glyphdraft.ui.resources.problem_image_no_text
import com.glyphdraft.ui.resources.problem_image_not_prepared
import com.glyphdraft.ui.resources.problem_image_not_prepared_detail
import com.glyphdraft.ui.resources.problem_image_too_large_for_memory
import com.glyphdraft.ui.resources.problem_image_too_many_pixels
import com.glyphdraft.ui.resources.problem_image_unknown_kind
import com.glyphdraft.ui.resources.problem_image_unreadable
import com.glyphdraft.ui.resources.problem_image_unreadable_detail
import com.glyphdraft.ui.resources.problem_key_empty
import com.glyphdraft.ui.resources.problem_key_malformed
import com.glyphdraft.ui.resources.problem_key_missing_reading
import com.glyphdraft.ui.resources.problem_key_missing_speech
import com.glyphdraft.ui.resources.problem_key_missing_translation
import com.glyphdraft.ui.resources.problem_key_not_removed
import com.glyphdraft.ui.resources.problem_key_not_saved
import com.glyphdraft.ui.resources.problem_key_unreadable
import com.glyphdraft.ui.resources.problem_library
import com.glyphdraft.ui.resources.problem_model_failed
import com.glyphdraft.ui.resources.problem_model_no_direction
import com.glyphdraft.ui.resources.problem_model_no_hebrew
import com.glyphdraft.ui.resources.problem_model_no_speech
import com.glyphdraft.ui.resources.problem_model_none
import com.glyphdraft.ui.resources.problem_model_not_installed
import com.glyphdraft.ui.resources.problem_model_not_removed
import com.glyphdraft.ui.resources.problem_model_unknown_pack
import com.glyphdraft.ui.resources.problem_model_unusable
import com.glyphdraft.ui.resources.problem_online_answer_unreadable
import com.glyphdraft.ui.resources.problem_online_billing
import com.glyphdraft.ui.resources.problem_online_billing_said
import com.glyphdraft.ui.resources.problem_online_busy
import com.glyphdraft.ui.resources.problem_online_daily_limit
import com.glyphdraft.ui.resources.problem_online_image_declined
import com.glyphdraft.ui.resources.problem_online_image_recited
import com.glyphdraft.ui.resources.problem_online_image_too_long
import com.glyphdraft.ui.resources.problem_online_image_unfinished
import com.glyphdraft.ui.resources.problem_online_image_unfinished_reason
import com.glyphdraft.ui.resources.problem_online_in_part
import com.glyphdraft.ui.resources.problem_online_key_refused
import com.glyphdraft.ui.resources.problem_online_limited
import com.glyphdraft.ui.resources.problem_online_limited_said
import com.glyphdraft.ui.resources.problem_online_lines
import com.glyphdraft.ui.resources.problem_online_no_answer_reading
import com.glyphdraft.ui.resources.problem_online_no_answer_speech
import com.glyphdraft.ui.resources.problem_online_no_answer_translation
import com.glyphdraft.ui.resources.problem_online_no_correction
import com.glyphdraft.ui.resources.problem_online_no_credit
import com.glyphdraft.ui.resources.problem_online_piece_refused
import com.glyphdraft.ui.resources.problem_online_piece_unfinished
import com.glyphdraft.ui.resources.problem_online_piece_unfinished_reason
import com.glyphdraft.ui.resources.problem_online_rejected
import com.glyphdraft.ui.resources.problem_online_rejected_said
import com.glyphdraft.ui.resources.problem_online_request_reading
import com.glyphdraft.ui.resources.problem_online_request_speech
import com.glyphdraft.ui.resources.problem_online_request_translation
import com.glyphdraft.ui.resources.problem_online_stopped_after
import com.glyphdraft.ui.resources.problem_online_text_declined
import com.glyphdraft.ui.resources.problem_online_text_recited
import com.glyphdraft.ui.resources.problem_online_text_too_long
import com.glyphdraft.ui.resources.problem_online_text_unfinished
import com.glyphdraft.ui.resources.problem_online_text_unfinished_reason
import com.glyphdraft.ui.resources.problem_recording_blocked
import com.glyphdraft.ui.resources.problem_recording_disk_full
import com.glyphdraft.ui.resources.problem_recording_lost
import com.glyphdraft.ui.resources.problem_recording_no_microphone
import com.glyphdraft.ui.resources.problem_recording_no_room
import com.glyphdraft.ui.resources.problem_recording_no_sound
import com.glyphdraft.ui.resources.problem_recording_not_written
import com.glyphdraft.ui.resources.problem_recording_taken
import com.glyphdraft.ui.resources.problem_sound_no_output
import com.glyphdraft.ui.resources.problem_sound_not_playable
import com.glyphdraft.ui.resources.problem_sound_output_taken
import com.glyphdraft.ui.resources.problem_sound_taken
import org.jetbrains.compose.resources.StringResource
import kotlin.time.Duration

private const val SECONDS_PER_MINUTE = 60

internal fun wordingOf(problem: ImageProblem): Wording =
    when (problem) {
        is ImageProblem.UnknownKind -> Wording(Res.string.problem_image_unknown_kind, problem.formats.joinToString())
        is ImageProblem.TooManyPixels -> Wording(Res.string.problem_image_too_many_pixels, problem.limit)
        ImageProblem.TooLargeForMemory -> Wording(Res.string.problem_image_too_large_for_memory)
        is ImageProblem.Unreadable ->
            endingWith(problem.detail, Res.string.problem_image_unreadable_detail, Res.string.problem_image_unreadable)

        is ImageProblem.NotPrepared ->
            endingWith(problem.detail, Res.string.problem_image_not_prepared_detail, Res.string.problem_image_not_prepared)

        ImageProblem.NoText -> Wording(Res.string.problem_image_no_text)
    }

internal fun wordingOf(problem: AudioProblem): Wording =
    when (problem) {
        is AudioProblem.UnknownKind -> Wording(Res.string.problem_audio_unknown_kind, problem.name, problem.formats.joinToString())
        is AudioProblem.OtherKind ->
            Wording(Res.string.problem_audio_other_kind, problem.name, problem.kind, problem.formats.joinToString())

        is AudioProblem.Damaged -> Wording(Res.string.problem_audio_damaged, problem.name)
        is AudioProblem.WavUnreadable -> Wording(Res.string.problem_audio_wav, problem.name)
        is AudioProblem.WavEncoding -> Wording(Res.string.problem_audio_wav_encoding, problem.name)
        is AudioProblem.Mp3RateTooLow -> Wording(Res.string.problem_audio_mp3_rate, problem.name, problem.sampleRate, problem.lowest)
        is AudioProblem.DecoderStopped -> Wording(Res.string.problem_audio_decoder_stopped, problem.name)
        is AudioProblem.SampleEncoding -> Wording(Res.string.problem_audio_samples, problem.name, problem.encoding)
        is AudioProblem.StrangeSound -> Wording(Res.string.problem_audio_strange, problem.channels, problem.sampleRate)
        is AudioProblem.NoSpeech -> Wording(Res.string.notice_no_speech, problem.name)
    }

internal fun wordingOf(problem: PlaybackProblem): Wording =
    when (problem) {
        PlaybackProblem.SoundTaken -> Wording(Res.string.problem_sound_taken)
        PlaybackProblem.OutputTaken -> Wording(Res.string.problem_sound_output_taken)
        PlaybackProblem.NoOutput -> Wording(Res.string.problem_sound_no_output)
        is PlaybackProblem.NotPlayable -> Wording(Res.string.problem_sound_not_playable, problem.name)
    }

internal fun wordingOf(problem: RecordingProblem): Wording =
    when (problem) {
        RecordingProblem.NoMicrophone -> Wording(Res.string.problem_recording_no_microphone)
        RecordingProblem.MicrophoneBlocked -> Wording(Res.string.problem_recording_blocked)
        RecordingProblem.MicrophoneTaken -> Wording(Res.string.problem_recording_taken)
        RecordingProblem.NoRoom -> Wording(Res.string.problem_recording_no_room)
        RecordingProblem.NoSound -> Wording(Res.string.problem_recording_no_sound)
        RecordingProblem.MicrophoneLost -> Wording(Res.string.problem_recording_lost)
        RecordingProblem.DiskFull -> Wording(Res.string.problem_recording_disk_full)
        is RecordingProblem.NotWritten -> Wording(Res.string.problem_recording_not_written, problem.detail)
    }

internal fun wordingOf(problem: ModelProblem): Wording =
    when (problem) {
        is ModelProblem.NotInstalled -> Wording(Res.string.problem_model_not_installed, wordingOf(problem.language))
        ModelProblem.NoneInstalled -> Wording(Res.string.problem_model_none)
        ModelProblem.SpeechNotInstalled -> Wording(Res.string.problem_model_no_speech)
        is ModelProblem.DirectionNotInstalled ->
            Wording(Res.string.problem_model_no_direction, wordingOf(problem.from), wordingOf(problem.to))

        ModelProblem.NoHebrewReader -> Wording(Res.string.problem_model_no_hebrew)
        is ModelProblem.Unusable -> Wording(Res.string.problem_model_unusable, problem.detail)
        is ModelProblem.Failed -> Wording(Res.string.problem_model_failed, problem.detail)
        is ModelProblem.LibraryNotLoaded -> Wording(Res.string.problem_library, problem.library, problem.detail)
        is ModelProblem.UnknownPack -> Wording(Res.string.problem_model_unknown_pack, problem.id)
        is ModelProblem.NotRemoved -> Wording(Res.string.problem_model_not_removed, problem.detail)
    }

internal fun wordingOf(problem: DownloadProblem): Wording =
    when (problem) {
        DownloadProblem.Unreachable -> Wording(Res.string.problem_download_unreachable)
        is DownloadProblem.Refused -> Wording(Res.string.problem_download_refused, problem.file, problem.status)
        is DownloadProblem.Failed -> Wording(Res.string.problem_download_failed, problem.file, problem.detail)
        is DownloadProblem.TooLong -> Wording(Res.string.problem_download_too_long, problem.file, problem.expectedBytes)
        is DownloadProblem.Incomplete ->
            Wording(Res.string.problem_download_incomplete, problem.file, problem.receivedBytes, problem.expectedBytes)

        is DownloadProblem.WrongChecksum -> Wording(Res.string.problem_download_checksum, problem.file)
    }

internal fun wordingOf(problem: ApiKeyProblem): Wording =
    when (problem) {
        is ApiKeyProblem.Missing -> Wording(missingKeyText(problem.step), problem.keyName)
        is ApiKeyProblem.Malformed -> Wording(Res.string.problem_key_malformed, problem.keyName)
        ApiKeyProblem.Empty -> Wording(Res.string.problem_key_empty)
        ApiKeyProblem.Unreadable -> Wording(Res.string.problem_key_unreadable)
        ApiKeyProblem.NotSaved -> Wording(Res.string.problem_key_not_saved)
        ApiKeyProblem.NotRemoved -> Wording(Res.string.problem_key_not_removed)
    }

private fun missingKeyText(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.problem_key_missing_reading
        OnlineStep.Speech -> Res.string.problem_key_missing_speech
        OnlineStep.Translation -> Res.string.problem_key_missing_translation
    }

internal fun wordingOf(problem: OnlineProblem): Wording =
    when (problem) {
        is OnlineProblem.NoAnswer -> Wording(noAnswerText(problem.step))
        is OnlineProblem.RequestFailed -> Wording(requestFailedText(problem.step), problem.detail)
        is OnlineProblem.KeyRefused -> Wording(Res.string.problem_online_key_refused, problem.service)
        is OnlineProblem.Billing ->
            endingWith(problem.said, Res.string.problem_online_billing_said, Res.string.problem_online_billing, problem.service)

        is OnlineProblem.NoCredit -> Wording(Res.string.problem_online_no_credit, problem.service)
        is OnlineProblem.TooManyRequests ->
            endingWith(problem.said, Res.string.problem_online_limited_said, Res.string.problem_online_limited, problem.service)

        is OnlineProblem.DailyLimit -> Wording(Res.string.problem_online_daily_limit, problem.service)
        is OnlineProblem.Busy -> Wording(Res.string.problem_online_busy, problem.service, problem.status)
        is OnlineProblem.Rejected ->
            endingWith(
                problem.said,
                Res.string.problem_online_rejected_said,
                Res.string.problem_online_rejected,
                problem.service,
                problem.status,
            )

        is OnlineProblem.AnswerUnreadable -> Wording(Res.string.problem_online_answer_unreadable, problem.service)
        is OnlineProblem.ImageNotRead -> imageNotRead(problem.service, problem.end)
        is OnlineProblem.TextNotTranslated -> textNotTranslated(problem.service, problem.end)
        is OnlineProblem.PieceRefused -> Wording(Res.string.problem_online_piece_refused, problem.service, problem.reason)
        is OnlineProblem.PieceNotFinished ->
            endingWith(
                problem.reason,
                Res.string.problem_online_piece_unfinished_reason,
                Res.string.problem_online_piece_unfinished,
                problem.service,
            )

        is OnlineProblem.LinesNotKept -> Wording(Res.string.problem_online_lines, problem.service)
        is OnlineProblem.NoCorrection -> Wording(Res.string.problem_online_no_correction, problem.service)
        is OnlineProblem.InPart -> Wording(Res.string.problem_online_in_part, wordingOf(problem.problem), problem.part, problem.parts)
        is OnlineProblem.StoppedAfter ->
            Wording(Res.string.problem_online_stopped_after, wordingOf(problem.problem), minutesAndSeconds(problem.done))
    }

private fun noAnswerText(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.problem_online_no_answer_reading
        OnlineStep.Speech -> Res.string.problem_online_no_answer_speech
        OnlineStep.Translation -> Res.string.problem_online_no_answer_translation
    }

private fun requestFailedText(step: OnlineStep): StringResource =
    when (step) {
        OnlineStep.Reading -> Res.string.problem_online_request_reading
        OnlineStep.Speech -> Res.string.problem_online_request_speech
        OnlineStep.Translation -> Res.string.problem_online_request_translation
    }

private fun imageNotRead(service: String, end: AnswerEnd): Wording =
    when (end) {
        AnswerEnd.Declined -> Wording(Res.string.problem_online_image_declined, service)
        AnswerEnd.TooLong -> Wording(Res.string.problem_online_image_too_long)
        AnswerEnd.Recited -> Wording(Res.string.problem_online_image_recited, service)
        is AnswerEnd.Other ->
            endingWith(
                end.reason,
                Res.string.problem_online_image_unfinished_reason,
                Res.string.problem_online_image_unfinished,
                service,
            )
    }

private fun textNotTranslated(service: String, end: AnswerEnd): Wording =
    when (end) {
        AnswerEnd.Declined -> Wording(Res.string.problem_online_text_declined, service)
        AnswerEnd.TooLong -> Wording(Res.string.problem_online_text_too_long)
        AnswerEnd.Recited -> Wording(Res.string.problem_online_text_recited, service)
        is AnswerEnd.Other ->
            endingWith(
                end.reason,
                Res.string.problem_online_text_unfinished_reason,
                Res.string.problem_online_text_unfinished,
                service,
            )
    }

private fun minutesAndSeconds(time: Duration): String {
    val seconds = time.inWholeSeconds % SECONDS_PER_MINUTE

    return "${time.inWholeMinutes}:${seconds.toString().padStart(2, '0')}"
}

/** [withIt] with the [values] and then the [detail]; without a detail [without], which has the values only. */
private fun endingWith(detail: String?, withIt: StringResource, without: StringResource, vararg values: Any): Wording =
    if (detail == null) Wording(without, *values) else Wording(withIt, *values, detail)
