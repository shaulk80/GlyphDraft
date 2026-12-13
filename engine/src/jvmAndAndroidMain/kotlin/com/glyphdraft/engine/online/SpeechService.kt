package com.glyphdraft.engine.online

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome

/** The app's language for a code that a service names (`he`, `zh-CN`); null for none that the app knows. */
internal fun appLanguageOf(code: String?): Language? = Language.Supported.firstOrNull { it.code == code?.substringBefore('-') }

/** What a service heard in one piece of audio. [language] is null when it named none that the app knows. */
internal class HeardPiece(val text: String, val language: Language?)

/** Writes down the pieces of one recording, with the user's key. */
internal fun interface PieceWriter {
    /** What is said in [wav], a WAV file; [languageHint] is the language the user chose, if any. */
    suspend fun write(wav: ByteArray, languageHint: Language?): Outcome<HeardPiece>
}

/** One online service that writes down speech: what differs from vendor to vendor. */
internal fun interface SpeechService {
    /** A writer for one recording, or why the service cannot be asked (no key stored). Nothing is sent. */
    suspend fun connect(): Outcome<PieceWriter>
}
