package com.glyphdraft.ui

import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.about_app
import com.glyphdraft.ui.resources.all_stays_note
import com.glyphdraft.ui.resources.as_written
import com.glyphdraft.ui.resources.auto_detect
import com.glyphdraft.ui.resources.choose_audio
import com.glyphdraft.ui.resources.choose_audio_hint
import com.glyphdraft.ui.resources.choose_image
import com.glyphdraft.ui.resources.choose_image_hint
import com.glyphdraft.ui.resources.choose_language
import com.glyphdraft.ui.resources.clear
import com.glyphdraft.ui.resources.clear_all
import com.glyphdraft.ui.resources.close
import com.glyphdraft.ui.resources.copy
import com.glyphdraft.ui.resources.copy_the_translation
import com.glyphdraft.ui.resources.copy_translation
import com.glyphdraft.ui.resources.corrected
import com.glyphdraft.ui.resources.corrected_note
import com.glyphdraft.ui.resources.correction_note
import com.glyphdraft.ui.resources.correction_online_only
import com.glyphdraft.ui.resources.correction_title
import com.glyphdraft.ui.resources.done
import com.glyphdraft.ui.resources.doubted_note
import com.glyphdraft.ui.resources.drop_hint
import com.glyphdraft.ui.resources.fit_image
import com.glyphdraft.ui.resources.heard_here
import com.glyphdraft.ui.resources.input_audio
import com.glyphdraft.ui.resources.input_image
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
import com.glyphdraft.ui.resources.play
import com.glyphdraft.ui.resources.play_or_pause
import com.glyphdraft.ui.resources.player_back
import com.glyphdraft.ui.resources.player_forward
import com.glyphdraft.ui.resources.player_position
import com.glyphdraft.ui.resources.read_here
import com.glyphdraft.ui.resources.recognize
import com.glyphdraft.ui.resources.recognize_and_translate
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
import com.glyphdraft.ui.resources.translation_no_target
import com.glyphdraft.ui.resources.translation_not_made_hint
import com.glyphdraft.ui.resources.translation_outdated
import com.glyphdraft.ui.resources.translation_outdated_hint
import com.glyphdraft.ui.resources.turn_image
import com.glyphdraft.ui.resources.undo_all_edits
import com.glyphdraft.ui.resources.zoom_in
import com.glyphdraft.ui.resources.zoom_out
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

/** The title of the block of start languages, by which tests know that the General page shows. */
internal val START_LANGUAGES_TITLE = english(Res.string.start_languages_title)
