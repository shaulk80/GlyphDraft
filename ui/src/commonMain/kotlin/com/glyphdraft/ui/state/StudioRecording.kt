package com.glyphdraft.ui.state

import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Recording
import com.glyphdraft.core.RecordingState
import kotlinx.coroutines.flow.StateFlow

/**
 * What is done with a recording, settled before it starts, so that nothing has to be asked after it (decision 0077):
 * [live] text while it goes on, and afterwards to [write] it down and to [translate] the text.
 */
data class RecordingPlan(val live: Boolean, val write: Boolean, val translate: Boolean)

/**
 * The recording that runs now. Its [sound] (time, loudness) changes many times a second, so it is told apart from the
 * rest: only what shows it is drawn again. [live] is null when no live text is made.
 */
data class StudioRecording(val plan: RecordingPlan, val sound: StateFlow<RecordingState>, val live: LiveSpeechState? = null)

/** The last [recording], which is temporary: it is gone with the app, or with the next one, unless the user saved it. */
data class KeptRecording(val recording: Recording, val isSaved: Boolean = false) {
    val name: String get() = recording.audio.name
}

/** What the user is asked because of a recording; all but the last come before it starts. */
sealed interface RecordingQuestion {
    /** The recording that is there would be lost: save it? "Other" lets it go. */
    data class SaveFirst(val kept: KeptRecording) : RecordingQuestion

    /** May the recording take the place of the user's own words? [typed] when there is no text of a file under them. */
    data class ReplaceWords(val typed: Boolean) : RecordingQuestion

    data class Consent(val request: ConsentRequest) : RecordingQuestion

    /** The models that are missing for live text ([speech]) and for the [translation]. "Other" records without them. */
    data class Download(val speech: List<ModelPack>, val translation: List<ModelPack>) : RecordingQuestion

    /** The app is to be closed while it records. "Yes" saves the recording, "Other" drops it, "Cancel" goes on recording. */
    data object CloseWhileRecording : RecordingQuestion
}

enum class RecordingAnswer { Yes, Other, Cancel }

/** The recording that is the audio file of the studio; null when that is a file of the user, or none. */
val AppState.chosenRecording: KeptRecording? get() = keptRecording?.takeIf { it.recording.audio === session.audio?.input }

val AppState.canRecord: Boolean get() = offersRecording && screen == Screen.Home && !busy && !asking

val AppState.canSaveRecording: Boolean get() = keptRecording != null && !busy && !asking

/** The language that was detected while recording, which the user is asked about until they chose one; else null. */
val AppState.languageToConfirm: Language? get() = recording?.live?.language.takeIf { language == null }

/** The words on the screen: the live text while one is recorded, else the text of the session. */
val AppState.shownWords: String get() = if (recording == null) session.working else recording.live?.text.orEmpty()
