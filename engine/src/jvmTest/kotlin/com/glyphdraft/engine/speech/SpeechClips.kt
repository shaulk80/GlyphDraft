package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.core.map
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.ocr.TestModels
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** Who made the voice of a clip. The kinds are reported apart (as for the handwriting pages, decision 0022). */
internal enum class Source { REAL, SYNTHETIC, GENERATED }

internal enum class Recording { QUIET, NOISY, PAUSE, SILENCE }

/** One row of a speech manifest: the clip `<name>.wav` and the text spoken in it, `<name>.txt`, in the same [folder]. */
internal data class SpeechClip(
    val folder: File,
    val name: String,
    /** Null for the clip of silence. */
    val language: Language?,
    val source: Source,
    val recording: Recording,
) {
    val audio: File get() = File(folder, "$name.wav")
    val expected: File get() = File(folder, "$name.txt")
}

/**
 * A clip as a user would get it: [detected] is the language auto-detect found, [asGiven] the reading in the clip's own
 * language (the detected one, or a second one with the language chosen). For silence it is the detected one.
 */
internal class ClipReading(val detected: Language, val asGiven: RecognitionResult)

internal suspend fun SpeechRecognizer.readClip(clip: SpeechClip): Outcome<ClipReading> {
    val first =
        when (val outcome = recognize(fileAudioInput(clip.audio), null)) {
            is Outcome.Failure -> return outcome
            is Outcome.Success -> outcome.value
        }
    val given = clip.language
    if (given == null || first.language == given) {
        return Outcome.Success(ClipReading(first.language, first))
    }

    return recognize(fileAudioInput(clip.audio), given).map { ClipReading(first.language, it) }
}

/** The recognizer over one speech model of the models folder (see [TestModels]), or null when it is not installed. */
internal fun installedRecognizer(packId: String): OnDeviceSpeechRecognizer? {
    val catalog = FileModelCatalog(SpeechManifest.packs.filter { it.pack.id == packId }, TestModels.modelsFolder())
    if (packId !in catalog.installedPackIds.value) {
        return null
    }

    return OnDeviceSpeechRecognizer(catalog, JvmAudioDecoder())
}

/**
 * The speech fixtures. Two folders have the same layout (manifest, `<name>.wav`, `<name>.txt`): the one in the
 * repository (`src/test/resources/fixtures/speech`, see the README there) holds synthetic and generated clips only;
 * the recordings of a person stay on that person's machine, in the folder named by [PRIVATE_FOLDER_VARIABLE].
 */
internal object SpeechClips {
    const val MANIFEST = "manifest.tsv"
    const val PRIVATE_FOLDER_VARIABLE = "GLYPHDRAFT_PRIVATE_SPEECH_DIR"
    private const val COLUMNS = 4
    private const val NO_LANGUAGE = "none"

    val repositoryFolder = File(TestModels.fixtures, "speech")

    /** The folder of private recordings, or null when the variable is not set or the folder is missing. */
    val privateFolder: File? =
        System.getenv(PRIVATE_FOLDER_VARIABLE)
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?.takeIf { it.isDirectory }

    /** All clips of the folders that exist: the repository's and, when set, the private one. */
    fun loadAll(): List<SpeechClip> = listOfNotNull(repositoryFolder, privateFolder).flatMap { load(it) }

    fun load(folder: File): List<SpeechClip> =
        File(folder, MANIFEST)
            .readLines(Charsets.UTF_8)
            .drop(1)
            .filter { it.isNotBlank() }
            .map { clip(folder, it) }

    private fun clip(folder: File, row: String): SpeechClip {
        val cells = row.split('\t')
        assertEquals(COLUMNS, cells.size, "$MANIFEST row: $row")
        val (name, code, source, recording) = cells

        return SpeechClip(
            folder = folder,
            name = name,
            language = language(code, name),
            source = valueOf<Source>(source, name),
            recording = valueOf<Recording>(recording, name),
        )
    }

    private fun language(code: String, name: String): Language? {
        if (code == NO_LANGUAGE) {
            return null
        }

        return assertNotNull(Language.Supported.firstOrNull { it.code == code }, "$MANIFEST, $name: unknown language $code")
    }

    private inline fun <reified T : Enum<T>> valueOf(cell: String, name: String): T =
        assertNotNull(enumValues<T>().firstOrNull { it.name.lowercase() == cell }, "$MANIFEST, $name: unknown value $cell")
}
