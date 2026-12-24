package com.glyphdraft.engine.models

import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The catalog over the models folder: a pack is installed when every file of its manifest is there with the size the
 * manifest says. A file only gets its final name after its checksum matched (see [HttpModelInstaller]), so a file of
 * the right size is a verified one; the check at start is by size only, which keeps the start fast.
 */
class FileModelCatalog(
    private val manifests: List<PackManifest>,
    private val modelsDirectory: Path,
) : ModelCatalog {
    private val installedIds = MutableStateFlow(findInstalled())

    override val packs: List<ModelPack> = manifests.map { it.pack }

    override val installedPackIds: StateFlow<Set<String>> = installedIds

    override val outdatedPackIds: Set<String>
        get() = outdated().mapTo(mutableSetOf()) { it.pack.id }

    /** Of the [retired] files, those that may be deleted: all but the ones that tell that a pack waits for its download. */
    fun removable(retired: List<String>): List<String> {
        val telling = outdated().flatMapTo(mutableSetOf()) { it.earlierPaths }
        return retired.filterNot { it in telling }
    }

    /** Where [file] lives (or will live) on disk. */
    fun pathOf(file: ModelFile): Path = modelsDirectory.resolve(file.path)

    fun manifestOf(packId: String): PackManifest? = manifests.firstOrNull { it.pack.id == packId }

    /** True when [file] is on disk with the expected size. */
    fun hasFile(file: ModelFile): Boolean {
        val path = pathOf(file)
        return Files.isRegularFile(path) && Files.size(path) == file.sizeBytes
    }

    /**
     * Deletes the files of the pack [packId] that no other installed pack needs (the text detector is shared), and the
     * folders left empty. An unknown or not installed pack is no problem. Looks at the disk again afterwards, also after a
     * failure, because some of the files may be gone.
     */
    fun remove(packId: String): Outcome<Unit> {
        val manifest = manifestOf(packId)
        if (manifest == null) {
            return Outcome.Failure(ModelProblem.UnknownPack(packId))
        }

        if (packId !in installedIds.value) {
            return Outcome.Success(Unit)
        }

        val others = manifests.filter { it.pack.id != packId && it.pack.id in installedIds.value }
        val needed = others.flatMapTo(mutableSetOf()) { other -> other.files.map { it.path } }
        val paths = manifest.files.map { it.path }.filterNot { it in needed }
        val outcome = RetiredModelFiles(modelsDirectory, paths).remove()
        refresh()
        return when (outcome) {
            is Outcome.Failure -> outcome
            is Outcome.Success -> Outcome.Success(Unit)
        }
    }

    /** Looks at the disk again; called by the installer after it finished a pack. */
    fun refresh() {
        installedIds.value = findInstalled()
    }

    private fun outdated(): List<PackManifest> =
        manifests.filter { manifest ->
            manifest.pack.id !in installedIds.value && manifest.earlierPaths.any { Files.exists(modelsDirectory.resolve(it)) }
        }

    private fun findInstalled(): Set<String> =
        manifests
            .filter { manifest -> manifest.files.all(::hasFile) }
            .mapTo(mutableSetOf()) { it.pack.id }
}
