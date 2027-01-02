package com.glyphdraft.engine.speech

import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.core.speechPack
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.ModelFile
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.models.SpeechModelFiles
import com.glyphdraft.engine.models.fromModelFiles
import java.io.IOException
import java.nio.file.Files

/** A Whisper in memory: what reads a window with it, and the [network] that the caller closes. */
internal class OpenWhisper(val reader: WindowReader, val network: AutoCloseable)

/** The installed speech models of the [catalog]. */
internal class SpeechModels(private val catalog: FileModelCatalog) {
    /** The installed pack to hear with: the [chosen] one, else the most accurate; null when there is none. */
    fun active(chosen: String?): ModelPack? {
        val installed = catalog.installedPackIds.value

        return catalog.packs.speechPack(installed, chosen = chosen)?.takeIf { it.id in installed }
    }

    /** Loads the speech pack [packId]. Blocks. */
    fun open(packId: String): Outcome<OpenWhisper> {
        val files = SpeechManifest.filesOf(packId) ?: return Outcome.Failure(ModelProblem.UnknownPack(packId))

        return readVocabulary(files).flatMap { vocabulary ->
            OnnxWhisperNetwork.open(catalog.pathOf(files.encoder), catalog.pathOf(files.decoder))
                .map { OpenWhisper(WindowReader(it, vocabulary), it) }
        }
    }

    private fun readVocabulary(files: SpeechModelFiles): Outcome<WhisperVocabulary> =
        read(files.vocabulary).flatMap { vocabulary ->
            read(files.addedTokens).flatMap { added ->
                read(files.generationConfig).flatMap { config -> WhisperVocabularyReader.read(vocabulary, added, config).fromModelFiles() }
            }
        }

    private fun read(file: ModelFile): Outcome<String> =
        try {
            Outcome.Success(String(Files.readAllBytes(catalog.pathOf(file)), Charsets.UTF_8))
        } catch (e: IOException) {
            Outcome.Failure(ModelProblem.Unusable("${file.path}: ${e.detail}"), e)
        }
}
