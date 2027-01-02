package com.glyphdraft.core

/** Copies an audio file to a place the user chooses through the platform's own dialog. Implemented by the app modules. */
interface AudioSaver {
    /** Success with false means the user cancelled; failure means the file could not be written. */
    suspend fun save(suggestedName: String, audio: AudioInput): Outcome<Boolean>
}
