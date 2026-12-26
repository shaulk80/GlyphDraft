package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.ui.state.InputKind
import com.glyphdraft.ui.state.Source
import java.nio.file.Path
import kotlin.io.path.extension

/** Opens a file as an image or as audio. Which of them it is follows from its name, as in the file dialogs. */
class DesktopSources(
    private val images: DesktopImagePicker,
    private val audio: DesktopAudioPicker,
) {
    /** Null for a file that the app does not take. */
    fun kindOf(file: Path): InputKind? =
        when (file.extension.lowercase()) {
            in DesktopImagePicker.IMAGE_EXTENSIONS -> InputKind.Image
            in DesktopAudioPicker.AUDIO_EXTENSIONS -> InputKind.Audio
            else -> null
        }

    suspend fun open(file: Path, kind: InputKind): Outcome<Source> =
        when (kind) {
            InputKind.Image -> images.open(file).map { Source.Image(it) }
            InputKind.Audio -> audio.open(file).map { Source.Audio(it) }
        }

    companion object {
        /** The name extensions of all files that the app takes. */
        val EXTENSIONS: Set<String> = DesktopImagePicker.IMAGE_EXTENSIONS + DesktopAudioPicker.AUDIO_EXTENSIONS
    }
}
