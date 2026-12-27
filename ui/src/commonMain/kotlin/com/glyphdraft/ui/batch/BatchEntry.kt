package com.glyphdraft.ui.batch

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.Translation
import com.glyphdraft.core.valueOrNull
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.ReadText
import com.glyphdraft.ui.state.Source

/**
 * A file that was chosen for the batch. [id] tells it from the others, so it is not a mere name: two folders can hold a
 * file of the same name. The file is opened only when its turn comes, because an image is held whole in memory.
 */
class BatchFile(
    val id: String,
    val name: String,
    val kind: InputKind,
    /** Null when it is not known. */
    val sizeBytes: Long? = null,
    private val opener: suspend () -> Outcome<Source>,
) {
    suspend fun open(): Outcome<Source> = opener()

    override fun toString(): String = "BatchFile(name=$name, kind=$kind)"
}

/** What became of a file. */
enum class FileState {
    /** Still to do; a file that a run was stopped at waits again. */
    Waiting,
    Running,

    /** Has everything that was asked for. A text that is in the target language already needs no translation. */
    Done,

    /** The engine doubts the text: it is saved, but not translated (decision 0054). */
    Doubtful,

    /** The text is saved, the translation could not be made: [BatchEntry.missing] or [BatchEntry.problem] says why. */
    Untranslated,

    /** There is no text; [BatchEntry.problem] says why. */
    Failed,
}

/** The text of a file and who took it, as in [ReadText], but without the file: fifty images would not fit in memory. */
data class BatchText(
    val result: RecognitionResult,
    val readBy: OnlineReader? = null,
    val heardBy: OnlineRecognizer? = null,
) {
    /** What is saved and translated: the running text, the corrected one when there is one. */
    val working: String get() = (result.corrected?.valueOrNull() ?: result.asWritten).runningText
}

/**
 * A file in the list and what became of it. A text or a translation that is there stays when the run stops before the file
 * is finished, so that it is not made, and paid for, a second time.
 */
data class BatchEntry(
    val file: BatchFile,
    val state: FileState = FileState.Waiting,
    val text: BatchText? = null,
    /** The language the file was to be translated into when its turn came; null for no translation. */
    val target: Language? = null,
    val translation: Translation? = null,
    /** Why there is no text, or no translation. */
    val problem: Problem? = null,
    /** The models that the translation on the device lacks. */
    val missing: List<ModelPack> = emptyList(),
    /** The files that hold the result, as [BatchResults.save] named them; null when nothing was written. */
    val saved: SavedFiles? = null,
) {
    val id: String get() = file.id
}

/** The turn of the file has come. What the last try left to say goes, and so does a translation into another language. */
internal fun BatchEntry.started(target: Language?): BatchEntry =
    copy(
        state = FileState.Running,
        target = target,
        translation = translation?.takeIf { it.to == target },
        problem = null,
        missing = emptyList(),
    )

/** [text] was taken; the file is still [FileState.Running] when the text is to be translated now. */
internal fun BatchEntry.withText(text: BatchText): BatchEntry {
    val state =
        when {
            text.result.lowQuality -> FileState.Doubtful
            target == null || target == text.result.language -> FileState.Done
            else -> FileState.Running
        }

    return copy(state = state, text = text)
}
