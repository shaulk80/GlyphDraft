package com.glyphdraft.desktop

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.HttpModelInstaller
import com.glyphdraft.engine.models.ModelManifest
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.models.TranslationManifest
import java.awt.Color
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.concurrent.thread
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.DurationUnit
import kotlin.time.measureTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The whole batch with the real models of the engine's tests (`engine/build/test-models`, or `GLYPHDRAFT_MODELS_DIR`).
 * Without them, and without `GLYPHDRAFT_NETWORK_TESTS=1`, which downloads what is missing, it does nothing and says so.
 *
 * `GLYPHDRAFT_BATCH_FOLDER` runs over the files of a folder of your own, too, translates them into German and writes the
 * time and the memory it took to `build/reports/batch/run.md`. That fails only when the run does not come to its end.
 */
@OptIn(ExperimentalTestApi::class)
class RealBatchTest {
    private val work = Files.createTempDirectory("glyphdraft-real-batch")
    private val source = Files.createDirectory(work.resolve("source"))
    private val results = Files.createDirectory(work.resolve("results"))

    @Test
    fun aMixedBatchGivesATextForEachFileAndThenOneForAll() {
        if (!modelsAreThere("aMixedBatchGivesATextForEachFileAndThenOneForAll")) {
            return
        }

        val files = mixedFiles()
        runBatch(files, results, testTime = RUN_TIME * 2) { app ->
            app.prepare(this, "German")
            click("Start (5 files)")
            waitForText("Finished.", RUN_TIME)
            waitForText("Done 3", RUN_TIME)
            waitForText("Failed 2", RUN_TIME)
            assertEquals(setOf("page 1.txt", "page 1.de.txt", "page 2.txt", "talk.txt", "talk.de.txt"), namesIn(results))
            assertContains(textOf("page 1.txt"), "quick brown fox")
            assertContains(textOf("talk.txt"), "ice cream")
            val separate = namesIn(results).associateWith(::textOf)

            click("Do all again")
            click("One joined file")
            click("Start (5 files)")
            waitForText("Finished.", RUN_TIME)
            assertEquals(separate, separate.keys.associateWith(::textOf), "the texts of the first run")
            assertEquals(setOf("texts.txt", "texts.de.txt"), namesIn(results) - separate.keys)
            val gaps = "[page 10.png: not recognized]"
            val texts = listOf("page 1.txt", "page 2.txt").map(::textOf) + gaps + textOf("talk.txt") + "[torn.mp3: not recognized]"
            assertEquals(texts.joinToString("\n\n") { it.trim() }, textOf("texts.txt"))
            val german = listOf("page 1.de.txt", "page 2.txt").map(::textOf) + gaps + textOf("talk.de.txt") + "[torn.mp3: not recognized]"
            assertEquals(german.joinToString("\n\n") { it.trim() }, textOf("texts.de.txt"))
        }
    }

    /** A model that is released while an engine works with it can crash the process, and this test with it. */
    @Test
    fun theModelsCanBeReleasedInTheMiddleOfARun() {
        if (!modelsAreThere("theModelsCanBeReleasedInTheMiddleOfARun")) {
            return
        }

        val files = (1..20).map { Files.copy(fixtures.resolve("en-clean.png"), source.resolve("page $it.png")) }
        runBatch(files, results, testTime = RUN_TIME) { app ->
            app.prepare(this, "German")
            click("Start (20 files)")
            waitForText("Done 2", RUN_TIME)
            val stopped = CoroutineScope(Dispatchers.Unconfined).launch { app.stopWork() }
            waitUntil("the end of the work", RUN_TIME.inWholeMilliseconds) { stopped.isCompleted }
            app.close()
            waitForText("Cancelled.", RUN_TIME)
        }
        assertTrue(namesIn(results).size < 2 * files.size)
    }

    /** English, German, no text at all, speech, and a file that is not what its name says. */
    private fun mixedFiles(): List<Path> {
        val blank = BufferedImage(400, 300, BufferedImage.TYPE_INT_RGB)
        blank.createGraphics().apply {
            color = Color.WHITE
            fillRect(0, 0, blank.width, blank.height)
            dispose()
        }
        ImageIO.write(blank, "png", source.resolve("page 10.png").toFile())
        return listOf(
            Files.write(source.resolve("torn.mp3"), ByteArray(5_000) { (it % 7).toByte() }),
            Files.copy(fixtures.resolve("speech/en-s01.wav"), source.resolve("talk.wav")),
            source.resolve("page 10.png"),
            Files.copy(fixtures.resolve("de-clean.png"), source.resolve("page 2.png")),
            Files.copy(fixtures.resolve("en-clean.png"), source.resolve("page 1.png")),
        )
    }

    private fun namesIn(folder: Path): Set<String> = Files.list(folder).use { files -> files.map { it.name }.toList().toSet() }

    private fun textOf(name: String): String = results.resolve(name).readText()

    @Test
    fun reportOnAFolderOfOnesOwn() {
        val folder = System.getenv(FOLDER)
        if (folder.isNullOrBlank()) {
            return
        }

        val files = Files.list(Path.of(folder)).use { all -> all.filter { Files.isRegularFile(it) }.toList() }
        val report = Files.createDirectories(Path.of("build", "reports", "batch"))
        val texts = Files.createTempDirectory(report.toAbsolutePath(), "results-")
        val memory = MemoryWatch()
        runBatch(files, texts, testTime = LONG_RUN) { app ->
            app.prepare(this, "German")
            val start = "Start (${files.size} files)"
            val took =
                measureTime {
                    click(start)
                    waitForText("Finished.", LONG_RUN)
                }
            Files.write(report.resolve("run.md"), reportOf(files, app.calls, took, memory.stop()))
        }
    }

    private fun reportOf(files: List<Path>, calls: List<EngineCall>, took: Duration, memory: String): List<String> {
        val kinds = calls.groupBy { it.kind }.map { (kind, of) -> "| $kind | ${of.size} | ${seconds(of)} |" }
        val single = calls.map { "| ${it.kind} | ${it.name} | ${seconds(listOf(it))} | ${it.memoryAfter} |" }
        return listOf("## ${files.size} files in ${took.toString(DurationUnit.SECONDS)}", "", memory, "") +
            listOf("| Step | Calls | Seconds |", "|---|---|---|") + kinds +
            listOf("", "| Step | File or languages | Seconds | MB after it |", "|---|---|---|---|") + single
    }

    private fun seconds(calls: List<EngineCall>): String =
        calls.fold(Duration.ZERO) { sum, call -> sum + call.took }.toString(DurationUnit.SECONDS, 1).removeSuffix("s")

    private fun runBatch(files: List<Path>, results: Path, testTime: Duration, block: ComposeUiTest.(RealBatchApp) -> Unit) =
        RealBatchApp(models, work, files, results).use { app ->
            runComposeUiTest(testTimeout = testTime) {
                app.show(this)
                block(app)
            }
        }

    private fun modelsAreThere(test: String): Boolean {
        val catalog = FileModelCatalog(ModelManifest.packs + SpeechManifest.packs + TranslationManifest.packs, models)
        val missing = catalog.packs.filter { it.id in NEEDED && it.id !in catalog.installedPackIds.value }
        if (missing.isNotEmpty() && System.getenv(NETWORK).isNullOrBlank()) {
            println("$test skipped: models are not installed (set $NETWORK=1 to download them).")
            return false
        }

        val installer = HttpModelInstaller(catalog)
        missing.forEach { pack -> assertIs<Outcome.Success<*>>(runBlocking { installer.install(pack) {} }, "Installing ${pack.id}") }
        return true
    }

    private companion object {
        const val FOLDER = "GLYPHDRAFT_BATCH_FOLDER"
        const val NETWORK = "GLYPHDRAFT_NETWORK_TESTS"
        val LONG_RUN = 3.hours
        val fixtures: Path = Path.of("..", "engine", "src", "test", "resources", "fixtures")
        val models: Path = System.getenv("GLYPHDRAFT_MODELS_DIR")?.takeIf { it.isNotBlank() }?.let(Path::of) ?: Path.of("..", "engine", "build", "test-models")
        val NEEDED = ModelManifest.packs.map { it.pack.id } + SpeechManifest.BASE + "mt-en-de"
    }
}

/** Looks at the memory of this process twice a second. */
private class MemoryWatch {
    private var most = 0L
    private var mostHeap = 0L

    @Volatile
    private var ended = false
    private val watcher =
        thread(isDaemon = true) {
            while (!ended) {
                most = maxOf(most, processMemory())
                mostHeap = maxOf(mostHeap, Runtime.getRuntime().run { totalMemory() - freeMemory() } / MIB)
                Thread.sleep(500)
            }
        }

    /** What it saw, in a sentence. */
    fun stop(): String {
        ended = true
        watcher.join()
        return "At most $most MB in the process, $mostHeap MB of it used on the Java heap (limit ${Runtime.getRuntime().maxMemory() / MIB} MB)."
    }

    private companion object {
        const val MIB = 1024 * 1024
    }
}
