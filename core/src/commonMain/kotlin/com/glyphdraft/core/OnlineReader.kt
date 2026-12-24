package com.glyphdraft.core

/**
 * One online service of the provider list that can read an image, as the user gets to know it (decisions 0022 and 0024).
 * Each has an [OcrEngine] for each of its models, an API key in the [ApiKeyStore] and a consent that count for every step of the same service.
 */
data class OnlineReader(
    /** Kept in the settings and with the key, so it never changes. */
    val id: String,
    val name: String,
    /** The models that can read, as the user chooses between them. */
    val models: OnlineModels,
    val termsUrl: String,
    /** What happens to an image that is sent there, for the user to read before the first upload. */
    val dataUse: ServiceFact,
    /** What the user should know when choosing it, the price first; null when its models say it. */
    val note: ServiceFact? = null,
    /** The conditions of the service; shown in Settings and before the first upload. */
    val conditions: List<ServiceFact> = emptyList(),
)
