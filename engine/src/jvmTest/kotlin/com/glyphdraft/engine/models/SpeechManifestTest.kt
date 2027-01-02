package com.glyphdraft.engine.models

import com.glyphdraft.core.Accuracy
import com.glyphdraft.core.Language
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.knownLanguages
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SpeechManifestTest {
    private val manifests = SpeechManifest.packs
    private val files = manifests.flatMap { it.files }

    @Test
    fun everyFileIsPinnedToAnHttpsUrlAtACommitWithALowerCaseSha256() {
        for (file in files) {
            assertTrue(file.url.startsWith("https://huggingface.co/Xenova/whisper-"), file.url)
            assertTrue(Regex("/resolve/[0-9a-f]{40}/").containsMatchIn(file.url), "no commit revision in ${file.url}")
            assertEquals(file.path.endsWith(".onnx"), "/onnx/" in file.url, file.url)
            assertTrue(Regex("[0-9a-f]{64}").matches(file.sha256), "${file.path}: ${file.sha256}")
            assertTrue(file.sizeBytes > 0, file.path)
        }
    }

    @Test
    fun eachModelHasItsOwnFolderAndNothingIsSharedWithTheOtherPacks() {
        val otherPaths = (ModelManifest.packs + TranslationManifest.packs).flatMap { it.files }.map { it.path }.toSet()
        val folders = mapOf(SpeechManifest.BASE to "speech/base/", SpeechManifest.SMALL to "speech/small/")

        for (manifest in manifests) {
            val folder = folders.getValue(manifest.pack.id)
            assertTrue(manifest.files.all { it.path.startsWith(folder) && "/" !in it.path.removePrefix(folder) }, manifest.pack.id)
            assertEquals(assertNotNull(SpeechManifest.filesOf(manifest.pack.id)).all, manifest.files)
        }

        assertEquals(files.size, files.map { it.path }.toSet().size)
        assertTrue(files.none { it.path in otherPaths })
        assertNull(SpeechManifest.filesOf(ModelManifest.HEBREW))
    }

    /** The two models and what the user is told about them (decision 0032): base first, only base experimental. */
    @Test
    fun thePacksAreBaseAndTheLargerSmallForEveryLanguage() {
        val cases =
            listOf(
                Case(SpeechManifest.BASE, experimental = true, downloadMegabytes = 74L, memoryMegabytes = 1229L),
                Case(SpeechManifest.SMALL, experimental = false, downloadMegabytes = 238L, memoryMegabytes = 2662L),
            )

        assertEquals(cases.map { it.id }, manifests.map { it.pack.id })
        for ((case, manifest) in cases.zip(manifests)) {
            val pack = manifest.pack
            assertEquals(PackKind.Speech, pack.kind, case.id)
            assertEquals(Language.Supported.toSet(), pack.languages, case.id)
            assertEquals(case.experimental, pack.experimental, case.id)
            assertEquals(manifest.files.sumOf { it.sizeBytes }, pack.sizeBytes, case.id)
            assertEquals(case.downloadMegabytes, pack.sizeBytes / MB, case.id)
            assertEquals(case.memoryMegabytes * MB, pack.memoryBytes, case.id)
        }
    }

    /** The marks of decision 0032, which the screens warn from: only small is good, and only in English and Russian. */
    @Test
    fun eachModelSaysHowWellItHearsEveryLanguage() {
        val good = mapOf(SpeechManifest.BASE to emptySet(), SpeechManifest.SMALL to setOf(Language.English, Language.Russian))

        for (manifest in manifests) {
            val pack = manifest.pack
            for (language in Language.Supported) {
                val expected =
                    when {
                        language == Language.Hebrew -> Accuracy.Poor
                        language in good.getValue(pack.id) -> Accuracy.Good
                        else -> Accuracy.Experimental
                    }
                assertEquals(expected, pack.accuracy[language], "${pack.id}, ${language.code}")
            }
        }
    }

    /** What each app offers first (decision 0041); an id that is none of ours marks none. */
    @Test
    fun onlyTheAskedForPackIsPreferred() {
        val cases =
            listOf(
                SpeechManifest.BASE to listOf(SpeechManifest.BASE),
                SpeechManifest.SMALL to listOf(SpeechManifest.SMALL),
                ModelManifest.HEBREW to emptyList(),
            )

        for ((asked, preferred) in cases) {
            val packs = SpeechManifest.packsPreferring(asked)

            assertEquals(preferred, packs.filter { it.pack.preferred }.map { it.pack.id }, asked)
            assertEquals(manifests, packs.map { it.copy(pack = it.pack.copy(preferred = false)) }, asked)
        }
    }

    /** Beside the speech packs, not in them: who has one of these must not have to download it again. */
    @Test
    fun theVoiceDetectorIsAPackOfItsOwnAtAFixedCommit() {
        val file = SpeechManifest.voiceDetector.files.single()

        assertTrue(Regex("https://raw\\.githubusercontent\\.com/snakers4/silero-vad/[0-9a-f]{40}/.*").matches(file.url), file.url)
        assertTrue(file !in files)
        assertEquals(PackKind.VoiceDetection, SpeechManifest.voiceDetector.pack.kind)
        assertEquals(file.sizeBytes, SpeechManifest.voiceDetector.pack.sizeBytes)
    }

    @Test
    fun speechPacksAddNoLanguageThatCanBeReadFromAnImage() {
        val folder = Files.createTempDirectory("glyphdraft-speech")
        try {
            assertEquals(emptySet(), FileModelCatalog(manifests, folder).knownLanguages())
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    private data class Case(val id: String, val experimental: Boolean, val downloadMegabytes: Long, val memoryMegabytes: Long)

    private companion object {
        const val MB = 1024L * 1024L
    }
}
