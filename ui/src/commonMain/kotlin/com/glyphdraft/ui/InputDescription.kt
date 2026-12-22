package com.glyphdraft.ui

import com.glyphdraft.core.ImageInput
import com.glyphdraft.ui.state.AppState

/** The name and the size of the file that is read next. */
internal fun describeInput(state: AppState): String = if (state.takesAudio) describeAudio(state.session.audio?.input) else describe(state.session.image?.input)

private fun describe(image: ImageInput?): String =
    if (image == null) {
        "No image chosen yet."
    } else {
        "${image.name} (${image.bytes.size} bytes)"
    }
