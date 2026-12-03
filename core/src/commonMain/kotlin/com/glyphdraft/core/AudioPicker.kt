package com.glyphdraft.core

/** Asks the user for an audio file through the platform's own picker. Implemented by the app modules. */
interface AudioPicker {
    /** Success with null means the user cancelled; failure means no file could be chosen or described. */
    suspend fun pick(): Outcome<AudioInput?>
}
