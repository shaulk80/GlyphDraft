package com.glyphdraft.core

import kotlinx.coroutines.flow.StateFlow

/** What the models of a pack do: read images, translate text, or turn speech into text. */
enum class PackKind { Reading, Translation, Speech }

/**
 * One downloadable unit of models. [id] is stable (it names the folder in the data folder); [languages] are the
 * languages the pack lets the engine read; [sizeBytes] is the download size shown to the user before installing.
 *
 * A translation model is a pack too, so that the manifest, installer and model list serve both (decision 0013): it has a
 * [direction], an empty [languages] (it reads nothing, so the pickers of readable languages ignore it), and may be
 * [experimental] (decision 0012: weak quality, shown with a mark). Reading and speech packs have no direction.
 *
 * A speech pack (decision 0033) has the [languages] it hears and the [kind] [PackKind.Speech], so that it never counts
 * as a reader of images. [memoryBytes] is the memory its models take while they work; null when that is not worth saying.
 */
data class ModelPack(
    val id: String,
    val displayName: String,
    val languages: Set<Language>,
    val sizeBytes: Long,
    val direction: TranslationDirection? = null,
    val experimental: Boolean = false,
    val kind: PackKind = if (direction == null) PackKind.Reading else PackKind.Translation,
    val memoryBytes: Long? = null,
)

/** The packs that read images, in the same order. */
fun List<ModelPack>.reading(): List<ModelPack> = filter { it.kind == PackKind.Reading }

/** Which model packs exist and which of them are installed on this device. */
interface ModelCatalog {
    /** Every pack the app knows, installed or not, in the order the UI shows them. */
    val packs: List<ModelPack>

    /** Ids of the installed packs; emits again after an install finishes. */
    val installedPackIds: StateFlow<Set<String>>

    /**
     * Ids of the packs that an earlier version of the app had installed and that this one cannot use without a download,
     * because it reads with other models. Empty after a fresh install.
     */
    val outdatedPackIds: Set<String>
        get() = emptySet()
}

/** The packs of [ModelCatalog.outdatedPackIds], in catalog order. */
fun ModelCatalog.outdatedPacks(): List<ModelPack> {
    val outdated = outdatedPackIds
    return packs.filter { it.id in outdated }
}

/** Installed packs, in catalog order. */
fun ModelCatalog.installedPacks(): List<ModelPack> {
    val installed = installedPackIds.value
    return packs.filter { it.id in installed }
}

/** Languages that can be read from an image right now, without any download. */
fun ModelCatalog.usableLanguages(): Set<Language> = installedPacks().reading().flatMapTo(mutableSetOf()) { it.languages }

/** Languages the app can read once the right pack is installed (installed or not). */
fun ModelCatalog.knownLanguages(): Set<Language> = packs.reading().flatMapTo(mutableSetOf()) { it.languages }

/** The installed pack that reads [language], else the first pack that would read it, else null. */
fun ModelCatalog.packFor(language: Language): ModelPack? {
    val serving = packs.reading().filter { language in it.languages }
    val installed = installedPackIds.value
    return serving.firstOrNull { it.id in installed } ?: serving.firstOrNull()
}

fun ModelCatalog.isInstalled(pack: ModelPack): Boolean = pack.id in installedPackIds.value

/** Every translation model the app knows, installed or not, in catalog order. */
fun ModelCatalog.translationPacks(): List<ModelPack> = packs.filter { it.direction != null }

/** The translation model of [direction], installed or not; null when the app has none for it. */
fun ModelCatalog.packFor(direction: TranslationDirection): ModelPack? = packs.firstOrNull { it.direction == direction }

/** Directions that can be translated right now, without any download. */
fun ModelCatalog.usableDirections(): Set<TranslationDirection> =
    installedPacks().mapNotNullTo(mutableSetOf()) { it.direction }
