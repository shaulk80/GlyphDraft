package com.glyphdraft.core

/**
 * One online service of the provider list that can read an image, as the user gets to know it (decisions 0022 and 0024).
 * Each has an [OcrEngine] of its own, its own API key in the [ApiKeyStore] and its own consent.
 */
data class OnlineReader(
    /** Kept in the settings and with the key, so it never changes. */
    val id: String,
    val name: String,
    /** The model that reads, as the provider calls it. */
    val model: String,
    val termsUrl: String,
    /** What happens to an image that is sent there, for the user to read before the first upload. */
    val dataUse: String,
)
