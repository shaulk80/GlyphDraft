package com.glyphdraft.desktop

import com.glyphdraft.core.Language
import com.glyphdraft.ui.batch.BatchEntry
import com.glyphdraft.ui.batch.FileState
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.batch_gap_not_recognized
import com.glyphdraft.ui.resources.batch_gap_not_translated
import org.jetbrains.compose.resources.getString

private const val BETWEEN_TEXTS = "\n\n"

/**
 * The texts of the [entries] in one, in the order of the list, with an empty line between them. A file that failed is a
 * line with its name; one that had no turn yet is not mentioned. The same for the translation into [target].
 */
internal suspend fun joinedTexts(entries: List<BatchEntry>, target: Language?): ResultTexts {
    val texts = entries.mapNotNull { textPart(it) }
    val translations = target?.let { language -> entries.mapNotNull { translationPart(it, language) } }
    return ResultTexts(texts.joinToString(BETWEEN_TEXTS), translations?.joinToString(BETWEEN_TEXTS), target)
}

private suspend fun textPart(entry: BatchEntry): String? {
    val text = entry.text
    return when {
        text != null -> text.working.trim()
        entry.isPending -> null
        else -> getString(Res.string.batch_gap_not_recognized, entry.file.name)
    }
}

private suspend fun translationPart(entry: BatchEntry, target: Language): String? {
    val text = entry.text ?: return textPart(entry)
    val translation = entry.translation?.takeIf { it.to == target }
    return when {
        translation != null -> translation.text.trim()
        text.result.language == target -> text.working.trim()
        entry.isPending -> null
        else -> getString(Res.string.batch_gap_not_translated, entry.file.name)
    }
}

/** True while nothing went wrong and the turn is not over. A file that is to be tried again keeps its line until then. */
private val BatchEntry.isPending: Boolean
    get() = state in setOf(FileState.Waiting, FileState.Running) && problem == null && missing.isEmpty()
