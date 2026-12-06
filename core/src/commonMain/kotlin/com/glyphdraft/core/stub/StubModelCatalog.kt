package com.glyphdraft.core.stub

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelPack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * In-memory catalog for tests and the skeleton: nothing is persisted. Packs listed in [installed] start installed; those
 * listed in [outdated] count as installed by an earlier version until they are installed.
 */
class StubModelCatalog(
    override val packs: List<ModelPack> = defaultPacks(),
    installed: Set<String> = packs.mapTo(mutableSetOf()) { it.id },
    private val outdated: Set<String> = emptySet(),
) : ModelCatalog {
    private val installedIds = MutableStateFlow(installed)

    override val installedPackIds: StateFlow<Set<String>> = installedIds

    override val outdatedPackIds: Set<String>
        get() = outdated - installedIds.value

    fun markInstalled(packId: String) {
        installedIds.value = installedIds.value + packId
    }

    fun markRemoved(packId: String) {
        installedIds.value = installedIds.value - packId
    }

    companion object {
        private const val MB = 1024L * 1024L

        fun defaultPacks(): List<ModelPack> =
            listOf(
                ModelPack(
                    "latin-cjk",
                    "Latin scripts, Chinese and Japanese",
                    setOf(Language.English, Language.German, Language.French, Language.Spanish, Language.Chinese, Language.Japanese),
                    30 * MB,
                ),
                ModelPack("eslav", "Russian", setOf(Language.Russian), 17 * MB),
                ModelPack("hebrew", "Hebrew", setOf(Language.Hebrew), 2 * MB),
            )
    }
}
