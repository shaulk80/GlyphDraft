package com.glyphdraft.ui

import androidx.compose.runtime.Composable
import com.glyphdraft.core.AudioInput
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.image_file
import com.glyphdraft.ui.state.Source
import org.jetbrains.compose.resources.pluralStringResource

/** The name and the size of a file. */
@Composable
internal fun describe(source: Source): String =
    when (source) {
        is Source.Image -> source.input.bytes.size.let { pluralStringResource(Res.plurals.image_file, it, isolated(source.name), it) }
        is Source.Audio -> describe(source.input)
    }

/** "talk.wav (3.2 MB)"; the size is left out where the platform does not tell it. */
@Composable
private fun describe(audio: AudioInput): String {
    val size = audio.sizeBytes ?: return isolated(audio.name)
    return "${isolated(audio.name)} (${megabytes(size)})"
}
