package com.glyphdraft.ui

import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.ServiceFact
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.about_app
import com.glyphdraft.ui.resources.about_license
import com.glyphdraft.ui.resources.all_stays_note
import com.glyphdraft.ui.resources.as_written
import com.glyphdraft.ui.resources.auto_detect
import com.glyphdraft.ui.resources.camera_review_question
import com.glyphdraft.ui.resources.choose_audio
import com.glyphdraft.ui.resources.choose_audio_hint
import com.glyphdraft.ui.resources.choose_image
import com.glyphdraft.ui.resources.choose_image_hint
import com.glyphdraft.ui.resources.choose_language
import com.glyphdraft.ui.resources.clear
import com.glyphdraft.ui.resources.clear_all
import com.glyphdraft.ui.resources.close
import com.glyphdraft.ui.resources.consent_given
import com.glyphdraft.ui.resources.consent_once_note
import com.glyphdraft.ui.resources.consent_scope
import com.glyphdraft.ui.resources.consent_title
import com.glyphdraft.ui.resources.consent_withdraw_for
import com.glyphdraft.ui.resources.consent_withdrawn_note
import com.glyphdraft.ui.resources.copy
import com.glyphdraft.ui.resources.copy_the_translation
import com.glyphdraft.ui.resources.copy_translation
import com.glyphdraft.ui.resources.corrected
import com.glyphdraft.ui.resources.corrected_note
import com.glyphdraft.ui.resources.correction_note
import com.glyphdraft.ui.resources.correction_online_only
import com.glyphdraft.ui.resources.correction_title
import com.glyphdraft.ui.resources.credits_reading
import com.glyphdraft.ui.resources.credits_speech
import com.glyphdraft.ui.resources.credits_translation
import com.glyphdraft.ui.resources.done
import com.glyphdraft.ui.resources.doubted_note
import com.glyphdraft.ui.resources.download_then_audio_stays
import com.glyphdraft.ui.resources.download_then_images_stay
import com.glyphdraft.ui.resources.drop_hint
import com.glyphdraft.ui.resources.fit_image
import com.glyphdraft.ui.resources.handwriting_note
import com.glyphdraft.ui.resources.heard_here
import com.glyphdraft.ui.resources.input_audio
import com.glyphdraft.ui.resources.input_image
import com.glyphdraft.ui.resources.key_enter
import com.glyphdraft.ui.resources.key_field_for
import com.glyphdraft.ui.resources.key_not_used
import com.glyphdraft.ui.resources.key_remove
import com.glyphdraft.ui.resources.key_remove_note
import com.glyphdraft.ui.resources.key_remove_title
import com.glyphdraft.ui.resources.key_save
import com.glyphdraft.ui.resources.key_save_for
import com.glyphdraft.ui.resources.key_used_for
import com.glyphdraft.ui.resources.no_translation
import com.glyphdraft.ui.resources.on_this_device
import com.glyphdraft.ui.resources.open_audio
import com.glyphdraft.ui.resources.open_audio_hint
import com.glyphdraft.ui.resources.open_image
import com.glyphdraft.ui.resources.open_image_hint
import com.glyphdraft.ui.resources.options_folded
import com.glyphdraft.ui.resources.options_open
import com.glyphdraft.ui.resources.page_lines_hide
import com.glyphdraft.ui.resources.page_lines_note
import com.glyphdraft.ui.resources.page_lines_show
import com.glyphdraft.ui.resources.pause
import com.glyphdraft.ui.resources.picture_of
import com.glyphdraft.ui.resources.place_online
import com.glyphdraft.ui.resources.play
import com.glyphdraft.ui.resources.play_or_pause
import com.glyphdraft.ui.resources.player_back
import com.glyphdraft.ui.resources.player_forward
import com.glyphdraft.ui.resources.player_position
import com.glyphdraft.ui.resources.read_here
import com.glyphdraft.ui.resources.reading_here_note
import com.glyphdraft.ui.resources.reading_model_title
import com.glyphdraft.ui.resources.recognize
import com.glyphdraft.ui.resources.recognize_and_translate
import com.glyphdraft.ui.resources.remove
import com.glyphdraft.ui.resources.replace_edited_title
import com.glyphdraft.ui.resources.replace_typed_title
import com.glyphdraft.ui.resources.retake_photo
import com.glyphdraft.ui.resources.retake_photo_note
import com.glyphdraft.ui.resources.save
import com.glyphdraft.ui.resources.save_text_as
import com.glyphdraft.ui.resources.save_translation_as
import com.glyphdraft.ui.resources.settings_title
import com.glyphdraft.ui.resources.shortcuts_title
import com.glyphdraft.ui.resources.speech_detection_note
import com.glyphdraft.ui.resources.start_languages_title
import com.glyphdraft.ui.resources.strip_folded
import com.glyphdraft.ui.resources.strip_open
import com.glyphdraft.ui.resources.take_photo
import com.glyphdraft.ui.resources.text_edited
import com.glyphdraft.ui.resources.text_empty_hint
import com.glyphdraft.ui.resources.text_own
import com.glyphdraft.ui.resources.translate
import com.glyphdraft.ui.resources.translate_again
import com.glyphdraft.ui.resources.translated_here
import com.glyphdraft.ui.resources.translation_experimental_hint
import com.glyphdraft.ui.resources.translation_model_title
import com.glyphdraft.ui.resources.translation_no_target
import com.glyphdraft.ui.resources.translation_not_made_hint
import com.glyphdraft.ui.resources.translation_outdated
import com.glyphdraft.ui.resources.translation_outdated_hint
import com.glyphdraft.ui.resources.turn_image
import com.glyphdraft.ui.resources.undo_all_edits
import com.glyphdraft.ui.resources.zoom_in
import com.glyphdraft.ui.resources.zoom_out
import com.glyphdraft.ui.state.KeyStatus
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** The English words of [text], whatever language the system or an earlier test speaks. */
internal fun english(text: StringResource, vararg values: Any): String {
    val before = Locale.getDefault()
    Locale.setDefault(Locale.ENGLISH)
    try {
        return runBlocking { getString(text, *values) }
    } finally {
        Locale.setDefault(before)
    }
}

internal fun english(wording: Wording): String {
    val values = wording.values.map { if (it is Wording) english(it) else it }

    return english(wording.resource, *values.toTypedArray())
}

internal fun english(fact: ServiceFact): String = english(textOf(fact))

internal fun english(pack: ModelPack): String = english(wordingOf(pack.name))

internal fun pictureOf(fileName: String): String = english(Res.string.picture_of, fileName)

// The steps of the work.
internal val RECOGNIZE_LABEL = english(Res.string.recognize)
internal val RECOGNIZE_AND_TRANSLATE_LABEL = english(Res.string.recognize_and_translate)
internal val TRANSLATE_LABEL = english(Res.string.translate)
internal val TRANSLATE_AGAIN_LABEL = english(Res.string.translate_again)

// The file.
internal val IMAGE_CHOICE = english(Res.string.input_image)
internal val AUDIO_CHOICE = english(Res.string.input_audio)
internal val OPEN_IMAGE_LABEL = english(Res.string.open_image)
internal val OPEN_AUDIO_LABEL = english(Res.string.open_audio)
internal val CHOOSE_IMAGE_LABEL = english(Res.string.choose_image)
internal val CHOOSE_AUDIO_LABEL = english(Res.string.choose_audio)
internal val TAKE_PHOTO_LABEL = english(Res.string.take_photo)
internal val OPEN_IMAGE_HINT = english(Res.string.open_image_hint)
internal val OPEN_AUDIO_HINT = english(Res.string.open_audio_hint)
internal val NO_IMAGE_HINT = english(Res.string.choose_image_hint)
internal val NO_AUDIO_HINT = english(Res.string.choose_audio_hint)
internal val DROP_HINT = english(Res.string.drop_hint)
internal val STRIP_OPEN = english(Res.string.strip_open)
internal val STRIP_FOLDED = english(Res.string.strip_folded)

// The picture and the player.
internal val ZOOM_IN_LABEL = english(Res.string.zoom_in)
internal val ZOOM_OUT_LABEL = english(Res.string.zoom_out)
internal val FIT_LABEL = english(Res.string.fit_image)
internal val TURN_ITEM = english(Res.string.turn_image)
internal val PLAY_LABEL = english(Res.string.play)
internal val PAUSE_LABEL = english(Res.string.pause)
internal val PLAY_ITEM = english(Res.string.play_or_pause)
internal val BACK_LABEL = english(Res.string.player_back)
internal val FORWARD_LABEL = english(Res.string.player_forward)
internal val POSITION_LABEL = english(Res.string.player_position)

// The options.
internal val OPTIONS_OPEN = english(Res.string.options_open)
internal val OPTIONS_FOLDED = english(Res.string.options_folded)
internal val AUTO_DETECT_LABEL = english(Res.string.auto_detect)
internal val NO_TRANSLATION_LABEL = english(Res.string.no_translation)
internal val CHOOSE_LANGUAGE_LABEL = english(Res.string.choose_language)
internal val ON_DEVICE_LABEL = english(Res.string.on_this_device)
internal val STAYS_NOTE = english(Res.string.all_stays_note)
internal val DETECTION_NOTE = english(Res.string.speech_detection_note)
internal val CORRECTION_LABEL = english(Res.string.correction_title)
internal val CORRECTION_SETTING_NOTE = english(Res.string.correction_note)
internal val ONLINE_ONLY_NOTE = english(Res.string.correction_online_only)

// The text.
internal val EMPTY_TEXT_HINT = english(Res.string.text_empty_hint)
internal val OWN_TEXT_LINE = english(Res.string.text_own)
internal val EDITED_TAG = english(Res.string.text_edited)
internal val READ_HERE_LINE = english(Res.string.read_here)
internal val HEARD_HERE_LINE = english(Res.string.heard_here)
internal val COPY_LABEL = english(Res.string.copy)
internal val SHORT_SAVE_LABEL = english(Res.string.save)
internal val CLEAR_LABEL = english(Res.string.clear)
internal val DONE_LABEL = english(Res.string.done)
internal val UNDO_EDITS_LABEL = english(Res.string.undo_all_edits)
internal val SHOW_LINES_LABEL = english(Res.string.page_lines_show)
internal val HIDE_LINES_LABEL = english(Res.string.page_lines_hide)
internal val PAGE_LINES_NOTE = english(Res.string.page_lines_note)
internal val AS_WRITTEN_LABEL = english(Res.string.as_written)
internal val CORRECTED_LABEL = english(Res.string.corrected)
internal val CORRECTION_RESULT_NOTE = english(Res.string.corrected_note)
internal val LOW_QUALITY_HINT = english(Res.string.doubted_note)
internal val RETAKE_LABEL = english(Res.string.retake_photo)
internal val RETAKE_NOTE = english(Res.string.retake_photo_note)
internal val REPLACE_TYPED_TITLE = english(Res.string.replace_typed_title)
internal val REPLACE_EDITED_TITLE = english(Res.string.replace_edited_title)

// The translation.
internal val NO_TARGET_HINT = english(Res.string.translation_no_target)
internal val OUTDATED_TAG = english(Res.string.translation_outdated)
internal val OUTDATED_HINT = english(Res.string.translation_outdated_hint)
internal val EXPERIMENTAL_HINT = english(Res.string.translation_experimental_hint)
internal val NOT_TRANSLATED_HINT = english(Res.string.translation_not_made_hint)
internal val TRANSLATED_HERE_LINE = english(Res.string.translated_here)
internal val COPY_TRANSLATION_LABEL = english(Res.string.copy_translation)

// The menus and Settings.
internal val SAVE_TEXT_ITEM = english(Res.string.save_text_as)
internal val SAVE_TRANSLATION_ITEM = english(Res.string.save_translation_as)
internal val COPY_TRANSLATION_ITEM = english(Res.string.copy_the_translation)
internal val CLEAR_ITEM = english(Res.string.clear_all)
internal val ABOUT_ITEM = english(Res.string.about_app)
internal val SHORTCUTS_ITEM = english(Res.string.shortcuts_title)
internal val CLOSE_LABEL = english(Res.string.close)
internal val SETTINGS_LABEL = english(Res.string.settings_title)

// Settings: the steps and their services.
internal val ON_DEVICE_NOTE = english(Res.string.reading_here_note)
internal val HANDWRITING_NOTE = english(Res.string.handwriting_note)
internal val READING_MODEL_TITLE = english(Res.string.reading_model_title)
internal val TRANSLATION_MODEL_TITLE = english(Res.string.translation_model_title)

internal fun onlineLabel(serviceName: String): String = english(Res.string.place_online, serviceName)

internal fun leavesDeviceNote(step: OnlineStep, serviceName: String): String = english(leavesDeviceNote(step), serviceName)

internal fun termsTitle(step: OnlineStep, serviceName: String): String = english(termsTitle(step), serviceName)

// Settings: the API keys.
internal val ENTER_KEY_LABEL = english(Res.string.key_enter)
internal val SAVE_KEY_LABEL = english(Res.string.key_save)
internal val REMOVE_KEY_LABEL = english(Res.string.key_remove)
internal val REMOVE_KEY_TITLE = english(Res.string.key_remove_title)
internal val CONFIRM_REMOVE_LABEL = english(Res.string.remove)

internal fun keyFieldDescription(serviceName: String): String = english(Res.string.key_field_for, serviceName)

internal fun saveKeyDescription(serviceName: String): String = english(Res.string.key_save_for, serviceName)

internal fun removeKeyQuestion(serviceName: String): String = english(Res.string.key_remove_note, serviceName)

internal fun keyUseLine(serviceName: String, status: KeyStatus?): String = english(keyUseLine(status), serviceName)

internal fun keyLine(status: KeyStatus?, steps: List<OnlineStep>): String {
    val names = steps.joinToString { english(titleOf(it)) }
    val used = if (steps.isEmpty()) english(Res.string.key_not_used) else english(Res.string.key_used_for, names)
    return "${english(storedLine(status))} $used"
}

// The consent.
internal val ASKED_ONCE_NOTE = english(Res.string.consent_once_note)
internal val WITHDRAWN_NOTE = english(Res.string.consent_withdrawn_note)

internal fun consentTitle(serviceName: String): String = english(Res.string.consent_title, serviceName)

/** The [sent] things are named in the order of the steps. */
internal fun consentScope(serviceName: String, vararg sent: StringResource): String =
    english(Res.string.consent_scope, serviceName, sent.joinToString { english(it) })

internal fun consentLine(serviceName: String, agreed: Boolean): String = english(consentLine(agreed), serviceName)

internal fun agreedLine(serviceName: String): String = english(Res.string.consent_given, serviceName)

internal fun withdrawDescription(serviceName: String): String = english(Res.string.consent_withdraw_for, serviceName)

// Downloads, About and the camera.
internal val IMAGES_STAY_NOTE = english(Res.string.download_then_images_stay)
internal val AUDIO_STAYS_NOTE = english(Res.string.download_then_audio_stays)
internal val LICENSE_LINE = english(Res.string.about_license, SOURCE_ADDRESS)
internal val TRANSLATION_CREDITS = english(Res.string.credits_translation)
internal val SPEECH_CREDITS = english(Res.string.credits_speech)
internal val READING_CREDITS = english(Res.string.credits_reading)
internal val REVIEW_QUESTION = english(Res.string.camera_review_question)

/** The title of the block of start languages, by which tests know that the General page shows. */
internal val START_LANGUAGES_TITLE = english(Res.string.start_languages_title)
