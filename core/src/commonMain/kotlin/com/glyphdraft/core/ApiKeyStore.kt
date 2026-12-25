package com.glyphdraft.core

/**
 * Keeps the user's own API key of each online service between runs, apart from the settings. A service has one key for
 * all its steps: [readerId] is the id of its [OnlineReader], [OnlineTranslator] or [OnlineRecognizer]. The calls do
 * I/O, so they suspend. A key is never logged and never part of a failure message.
 */
interface ApiKeyStore {
    /** The key of the reader [readerId]; null when none is stored. A stored key that cannot be read is a failure. */
    suspend fun load(readerId: String): Outcome<String?>

    /** Stores [key] without the blanks around it, in place of an earlier one. A blank key is a failure. */
    suspend fun save(readerId: String, key: String): Outcome<Unit>

    /** Forgets the key of [readerId]; nothing to forget is not a failure. */
    suspend fun remove(readerId: String): Outcome<Unit>

    /**
     * Brings the keys that an earlier version of the app stored with less protection into the form of this one. An app
     * calls it once at start. After a failure the keys are as they were and can still be loaded.
     */
    suspend fun sealStored(): Outcome<Unit> = Outcome.Success(Unit)
}
