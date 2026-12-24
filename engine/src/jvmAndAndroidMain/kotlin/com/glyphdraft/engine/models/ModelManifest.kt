package com.glyphdraft.engine.models

import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.PackName

/**
 * One file of a model pack. [path] is relative to the models folder and uses '/'; files that several packs need (the
 * text detector) have the same [path] in each pack and are downloaded once. [sha256] is lower-case hex.
 */
data class ModelFile(val path: String, val url: String, val sha256: String, val sizeBytes: Long)

/**
 * A [pack] and the [files] that have to be on disk for it to work. [earlierPaths] (paths as in [ModelFile.path]) tell an
 * update from a fresh install: when one of them is on disk and the pack is not complete, an earlier version had
 * installed this pack, or one that it replaces.
 */
data class PackManifest(
    val pack: ModelPack,
    val files: List<ModelFile>,
    val earlierPaths: List<String> = emptyList(),
)

/**
 * The models the app can download, pinned: every URL names a fixed revision of the model repository and every file
 * has the SHA-256 it had when it was reviewed, so a changed file on the server is refused, not installed. To update a
 * model, change revision, hash and size here together (docs/spikes/m4-handwriting.md says how they were chosen); a
 * changed detector also needs its values in `DetectionPostProcessor`. All of these are Apache 2.0.
 */
object ModelManifest {
    private const val PADDLE_BASE = "https://huggingface.co/PaddlePaddle"
    private const val TESSERACT_BASE = "https://raw.githubusercontent.com/tesseract-ocr/tessdata_fast"

    private const val DET_REPO = "PP-OCRv6_small_det_onnx"
    private const val DET_REVISION = "28fe5895c24fd108c19eb3e8479f4ab385fbfc62"
    private const val LATIN_CJK_REPO = "PP-OCRv6_small_rec_onnx"
    private const val LATIN_CJK_REVISION = "b8f84f0b80c529de40b4fbb3544b84fa7233a513"
    private const val ESLAV_REPO = "eslav_PP-OCRv5_mobile_rec_onnx"
    private const val ESLAV_REVISION = "9a32171fc5718746875e1a261818884517975013"
    private const val TESSDATA_FAST_REVISION = "923915d4ced2a7235221788285785a29c4a42d4a"

    /** Pack ids are folder-safe and stable; the apps and the engines refer to them. */
    const val LATIN_CJK = "latin-cjk"
    const val ESLAV = "eslav"
    const val HEBREW = "hebrew"

    /** Text detection shared by every PP-OCR pack. */
    val detectorModel = paddleFile("ppocrv6/det/inference.onnx", DET_REPO, DET_REVISION, "inference.onnx", "d73e0058b7a8086bbd57f3d10b8bcd4ff95363f67e06e2762b5e814fe9c9410e", 9_880_512)
    val detectorConfig = paddleFile("ppocrv6/det/inference.yml", DET_REPO, DET_REVISION, "inference.yml", "193f435274bf9f0b5f71a929bbfbcf148282df7e633b34e7c373e8f44741b516", 885)

    /** One recognizer for Latin letters, Chinese and Japanese. */
    val latinCjkModel = paddleFile("ppocrv6/rec/inference.onnx", LATIN_CJK_REPO, LATIN_CJK_REVISION, "inference.onnx", "5435fd747c9e0efe15a96d0b378d5bd157e9492ed8fd80edf08f30d02fa24634", 21_159_378)
    val latinCjkConfig = paddleFile("ppocrv6/rec/inference.yml", LATIN_CJK_REPO, LATIN_CJK_REVISION, "inference.yml", "ab078671bb49f06228eadccd34f1bb501e157f7a047095ffb943ba81512c77d1", 150_579)

    val eslavModel = paddleFile("ppocrv5/eslav/inference.onnx", ESLAV_REPO, ESLAV_REVISION, "inference.onnx", "b3018ef2b09a0250b6e0c8e871c927098363e5fd4df890cc68e8358eb0aaf1bd", 7_887_627)
    val eslavConfig = paddleFile("ppocrv5/eslav/inference.yml", ESLAV_REPO, ESLAV_REVISION, "inference.yml", "025039bac23eb4a308efcefa4d58eab3af440767815c6ba6938468bf6353ee5a", 4_538)

    /**
     * Files that earlier versions downloaded and this one no longer reads (paths as in [ModelFile.path]); the apps
     * delete them at start ([RetiredModelFiles]), except those that still tell that a pack waits for its download
     * ([PackManifest.earlierPaths]). A path that returns to the manifest has to leave this list.
     */
    val retiredPaths: List<String> =
        listOf("ppocrv5/det", "ppocrv5/latin", "ppocrv5/cjk").flatMap { listOf("$it/inference.onnx", "$it/inference.yml") }

    val hebrewData = tesseractFile("heb", "11f9e43ab227f786352a50f75c94c2e9906f1baba86d93276da19da7ce0904db", 961_404)

    /** For the Latin letters inside a Hebrew page, which `heb` cannot read (decision 0047). */
    val englishData = tesseractFile("eng", "7d4322bd2a7749724879683fc3912cb542f19906c83bcc1a52132556427170b2", 4_113_088)

    /** In the order the UI shows them. The download size of a pack includes the shared detector. */
    val packs: List<PackManifest> =
        listOf(
            packOf(
                LATIN_CJK,
                PackName.LatinChineseJapanese,
                setOf(Language.English, Language.German, Language.French, Language.Spanish, Language.Chinese, Language.Japanese),
                listOf(detectorModel, detectorConfig, latinCjkModel, latinCjkConfig),
                // The recognizers of the packs `latin` and `cjk` of 0.1 and 0.2.
                earlierPaths = listOf("ppocrv5/latin/inference.onnx", "ppocrv5/cjk/inference.onnx"),
            ),
            packOf(
                ESLAV,
                PackName.OneLanguage(Language.Russian),
                setOf(Language.Russian),
                listOf(detectorModel, detectorConfig, eslavModel, eslavConfig),
                // Its recognizer is the same as before M4, the detector it needs is not.
                earlierPaths = listOf(eslavModel.path),
            ),
            packOf(
                HEBREW,
                PackName.OneLanguage(Language.Hebrew),
                setOf(Language.Hebrew),
                listOf(hebrewData, englishData),
                // Up to 0.5 the pack was the Hebrew data alone.
                earlierPaths = listOf(hebrewData.path),
            ),
        )

    private fun packOf(
        id: String,
        name: PackName,
        languages: Set<Language>,
        files: List<ModelFile>,
        earlierPaths: List<String> = emptyList(),
    ): PackManifest = PackManifest(ModelPack(id, name, languages, files.sumOf { it.sizeBytes }), files, earlierPaths)

    private fun tesseractFile(language: String, sha256: String, sizeBytes: Long): ModelFile =
        ModelFile("tessdata/$language.traineddata", "$TESSERACT_BASE/$TESSDATA_FAST_REVISION/$language.traineddata", sha256, sizeBytes)

    private fun paddleFile(path: String, repo: String, revision: String, remoteName: String, sha256: String, sizeBytes: Long): ModelFile =
        ModelFile(path, "$PADDLE_BASE/$repo/resolve/$revision/$remoteName", sha256, sizeBytes)
}
