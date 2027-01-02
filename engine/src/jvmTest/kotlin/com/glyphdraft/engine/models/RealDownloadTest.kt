package com.glyphdraft.engine.models

import com.glyphdraft.core.DownloadProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlinx.coroutines.runBlocking

/**
 * Downloads two small real packs from the real servers, to catch a manifest URL that no longer works. It uses the
 * network, so it runs only when the environment variable [ENABLE_VARIABLE] is set (`scripts/build.ps1` sets it for the desktop
 * targets, so CI runs it):
 * `$env:GLYPHDRAFT_NETWORK_TESTS = "1"; .\gradlew :engine:jvmTest --tests "*RealDownloadTest*"`.
 */
class RealDownloadTest {
    @Test
    fun smallPacksDownloadFromTheRealServersAndMatchTheirChecksums() {
        if (System.getenv(ENABLE_VARIABLE).isNullOrBlank()) {
            return
        }

        val folder = Files.createTempDirectory("glyphdraft-real-models")
        try {
            val catalog = FileModelCatalog(ModelManifest.packs, folder)
            val installer = HttpModelInstaller(catalog)

            // Hebrew comes from GitHub, Russian from Hugging Face (which redirects to its CDN).
            val ids = listOf(ModelManifest.HEBREW, ModelManifest.ESLAV)
            val outcomes =
                NetworkRetry.outcomesOf(ids) { id ->
                    val pack = ModelManifest.packs.first { it.pack.id == id }.pack
                    runBlocking { installer.install(pack) {} }
                }

            for ((id, outcome) in outcomes) {
                assertIs<Outcome.Success<*>>(outcome, "$id: $outcome")
            }
            assertEquals(ids.toSet(), catalog.installedPackIds.value)
        } finally {
            folder.toFile().deleteRecursively()
        }
    }

    /**
     * The translation models are 1.2 GB together and the speech models 330 MB, so each of their files is asked for its
     * size (HEAD) instead of downloaded.
     */
    @Test
    fun everyTranslationAndSpeechFileExistsOnTheRealServerWithThePinnedSize() {
        if (System.getenv(ENABLE_VARIABLE).isNullOrBlank()) {
            return
        }

        val files = (TranslationManifest.packs + SpeechManifest.packs + SpeechManifest.voiceDetector).flatMap { it.files }
        val wrong =
            NetworkRetry.outcomesOf(files, ask = ::sizeOnServer)
                .filter { (file, size) -> size != Outcome.Success(file.sizeBytes) }
                .map { (file, size) -> "${file.url}: server says $size, manifest ${file.sizeBytes}" }

        assertEquals(emptyList(), wrong)
    }

    private fun sizeOnServer(file: ModelFile): Outcome<Long> {
        val connection = URI(file.url).toURL().openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "HEAD"
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return Outcome.Failure(DownloadProblem.Refused(file.path, connection.responseCode))
            }

            return Outcome.Success(connection.contentLengthLong)
        } catch (e: IOException) {
            return Outcome.Failure(DownloadProblem.Failed(file.path, e.detail), e)
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val ENABLE_VARIABLE = "GLYPHDRAFT_NETWORK_TESTS"
    }
}
