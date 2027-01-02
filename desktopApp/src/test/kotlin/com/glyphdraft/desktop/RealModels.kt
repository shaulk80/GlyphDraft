package com.glyphdraft.desktop

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.HttpModelInstaller
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.models.TranslationManifest
import java.nio.file.Path
import kotlin.test.assertIs
import kotlinx.coroutines.runBlocking

/** The real models of the engine's tests: `engine/build/test-models`, or `GLYPHDRAFT_MODELS_DIR`. */
internal object RealModels {
    private const val NETWORK = "GLYPHDRAFT_NETWORK_TESTS"

    val folder: Path = System.getenv("GLYPHDRAFT_MODELS_DIR")?.takeIf { it.isNotBlank() }?.let(Path::of) ?: Path.of("..", "engine", "build", "test-models")
    val fixtures: Path = Path.of("..", "engine", "src", "test", "resources", "fixtures")

    /** False when one of the packs [needed] is missing and may not be downloaded; [test] then says that it does nothing. */
    fun areThere(test: String, needed: List<String>): Boolean {
        val catalog = FileModelCatalog(ModelManifest.packs + SpeechManifest.packs + SpeechManifest.voiceDetector + TranslationManifest.packs, folder)
        val missing = catalog.packs.filter { it.id in needed && it.id !in catalog.installedPackIds.value }
        if (missing.isNotEmpty() && System.getenv(NETWORK).isNullOrBlank()) {
            println("$test skipped: models are not installed (set $NETWORK=1 to download them).")
            return false
        }

        val installer = HttpModelInstaller(catalog)
        missing.forEach { pack -> assertIs<Outcome.Success<*>>(runBlocking { installer.install(pack) {} }, "Installing ${pack.id}") }
        return true
    }
}
