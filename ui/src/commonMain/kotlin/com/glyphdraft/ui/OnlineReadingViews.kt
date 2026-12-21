package com.glyphdraft.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

internal const val ON_DEVICE_NOTE = "Images are never uploaded; only the language models are downloaded, once."

internal const val HANDWRITING_NOTE =
    "Handwriting read on this device is experimental in Russian, German, French, Spanish, Chinese and Japanese, and poor in Hebrew."

internal const val READING_MODEL_TITLE = "Model that reads"

/** What the user should know when choosing a service, above its terms in the question before the first upload. */
@Composable
internal fun ServiceNote(note: String) {
    if (note.isNotEmpty()) {
        Text(note)
    }
}
