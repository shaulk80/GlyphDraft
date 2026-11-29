package spike

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.ocr.PaddleOcr
import java.io.File
import java.io.IOException
import kotlin.system.exitProcess
import kotlinx.coroutines.runBlocking

private const val USAGE = """Run from the repository root.
  bench <handwriting|printed|folder> <detector@longSide:recognizer[+boxes][+white][+level]>... [--rotate=degrees] [--out=file.tsv] [--pages=name,...]
  overlay <handwriting|printed|folder> <detector@longSide:recognizer> <page> <file.png> [--rotate=degrees]
  choose <handwriting|printed|folder> <detector@longSide:any> <recognizer>...
  auto <handwriting|printed|folder> [--pages=name,...]
  score <readings folder> [--pages=name,...] [--out=folder]"""

private const val MISTAKES = "spikes/handwriting/cloud/mistakes.tsv"

fun main(arguments: Array<String>) {
    val options = arguments.filter { it.startsWith("--") }.associate { it.removePrefix("--").substringBefore('=') to it.substringAfter('=') }
    val words = arguments.filterNot { it.startsWith("--") }
    val outcome =
        when (words.firstOrNull()) {
            "bench" -> bench(words.drop(1), options)
            "overlay" -> overlay(words.drop(1), options)
            "choose" -> choose(words.drop(1))
            "auto" -> auto(words.drop(1), options)
            "score" -> score(words.drop(1), options)
            else -> Outcome.Failure(USAGE)
        }
    if (outcome is Outcome.Failure) {
        System.err.println(outcome.message)
        outcome.cause?.printStackTrace()
        exitProcess(1)
    }
}

private fun bench(words: List<String>, options: Map<String, String>): Outcome<Unit> {
    if (words.size < 2) {
        return Outcome.Failure(USAGE)
    }

    val bench = Bench(pagesOf(words.first(), options), options["rotate"]?.toDouble() ?: 0.0)
    val results = ArrayList<PageResult>()
    for (text in words.drop(1)) {
        when (val run = Config.parse(text).flatMap(bench::run)) {
            is Outcome.Failure -> return run
            is Outcome.Success -> results.addAll(run.value)
        }
        System.err.println("done $text")
    }

    println(Report.summary(results))
    println("Peak working set of this process: ${peakMemory()}")

    return save(options["out"], Report.details(results))
}

/** Scores what `cloud/read.py` saved; with `--out` also writes every page's figures and the corrections. */
private fun score(words: List<String>, options: Map<String, String>): Outcome<Unit> {
    if (words.size != 1) {
        return Outcome.Failure(USAGE)
    }

    return Mistakes.load(File(MISTAKES)).flatMap { mistakes ->
        CloudReadings.load(File(words.first()), pagesOf("handwriting", options)).flatMap { readings ->
            if (readings.isEmpty()) {
                return@flatMap Outcome.Failure("No reading of a fixture page is in ${words.first()}.")
            }

            val report = CloudReport(readings, mistakes)
            println("CER %\n\n${report.errorRates()}\n")
            println("Words of the readings that are not on the page, %\n\n${report.strangeWords()}\n")
            println("${report.cost()}\n")
            println(report.writersMistakes())

            val out = options["out"] ?: return@flatMap Outcome.Success(Unit)
            save("$out/pages.tsv", report.details()).flatMap { save("$out/changes.tsv", report.changes()) }
        }
    }
}

/** The pages of [set], or only those that `--pages` names. */
private fun pagesOf(set: String, options: Map<String, String>): List<Page> {
    val wanted = options["pages"]?.split(',')

    return Pages.load(set).filter { wanted == null || it.name in wanted }
}

private fun auto(words: List<String>, options: Map<String, String>): Outcome<Unit> {
    if (words.size != 1) {
        return Outcome.Failure(USAGE)
    }

    return AppAutoDetect.of(pagesOf(words.first(), options)).flatMap { lines ->
        lines.forEach(::println)
        Outcome.Success(Unit)
    }
}

private fun choose(words: List<String>): Outcome<Unit> {
    if (words.size < 4) {
        return Outcome.Failure(USAGE)
    }

    val pages = Pages.load(words[0])

    return Config.parse(words[1]).flatMap { detector ->
        val candidates = words.drop(2)
        val readable = Models.recognizers.filterKeys { it in candidates }.values.flatMap { it.languages }.toSet()
        Choice(detector, candidates).of(pages.filter { it.language in readable }).flatMap { lines ->
            lines.forEach(::println)
            Outcome.Success(Unit)
        }
    }
}

private fun overlay(words: List<String>, options: Map<String, String>): Outcome<Unit> {
    if (words.size != 4) {
        return Outcome.Failure(USAGE)
    }

    val (set, text, name, target) = words
    val page = Pages.load(set).firstOrNull { it.name == name } ?: return Outcome.Failure("No page '$name' in the $set fixtures.")
    val bench = Bench(listOf(page), options["rotate"]?.toDouble() ?: 0.0)

    return Config.parse(text).flatMap { config ->
        Models.openDetector(config.detector, config.longSide).flatMap { opened ->
            val merge = Models.recognizers[config.recognizer]?.readsLines == true && !config.boxes
            (if (merge) RowMergingDetector(opened) else opened).use { detector ->
                bench.image(page).flatMap { image ->
                    runBlocking { PaddleOcr(detector).detectRows(image) }.flatMap { rows ->
                        Overlay.save(image, rows, File(target))
                        Outcome.Success(Unit)
                    }
                }
            }
        }
    }
}

private fun save(path: String?, text: String): Outcome<Unit> {
    if (path == null) {
        return Outcome.Success(Unit)
    }

    return try {
        val file = File(path).absoluteFile
        file.parentFile.mkdirs()
        file.writeText(text, Charsets.UTF_8)
        Outcome.Success(Unit)
    } catch (e: IOException) {
        Outcome.Failure("$path could not be written: ${e.message}", e)
    }
}

/** The highest physical memory this process used, asked of Windows (the spike's figures come from Windows only). */
private fun peakMemory(): String {
    val command = "(Get-Process -Id ${ProcessHandle.current().pid()}).PeakWorkingSet64"

    return try {
        val process = ProcessBuilder("powershell", "-NoProfile", "-Command", command).redirectErrorStream(true).start()
        val bytes = process.inputStream.bufferedReader().readText().trim().toLongOrNull()
        if (bytes == null) "unknown" else "${bytes / (1024 * 1024)} MB"
    } catch (e: IOException) {
        System.err.println("The memory use could not be read: ${e.message}")
        "unknown"
    }
}
