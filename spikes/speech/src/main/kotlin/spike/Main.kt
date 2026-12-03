package spike

import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.random.Random

private const val NONE = "none"

private class Clip(val set: String, val name: String, val language: String, val recording: String, val file: File) {
    val expected: String get() = File(file.parentFile, "$name.txt").readText(Charsets.UTF_8).trim()
}

private fun clips(folder: File): List<Clip> =
    File(folder, "manifest.tsv").readLines(Charsets.UTF_8).drop(1).filter { it.isNotBlank() }.map { line ->
        val (name, language, source, recording) = line.split('\t')
        Clip(source, name, language, recording, File(folder, "$name.wav"))
    }

/**
 * `<model folder> <result file> <clip folder>...`; THREADS (default 4) sets the ONNX Runtime threads, NUMBERS the table
 * of written numbers, QUICK=1 reads only the full-window timing and the first clip of each language.
 */
fun main(args: Array<String>) {
    val model = File(args[0])
    val result = File(args[1])
    var all = args.drop(2).flatMap { clips(File(it)) }
    if (System.getenv("QUICK") == "1") {
        all = all.distinctBy { it.language }
    }

    val score = Score(File(System.getenv("NUMBERS") ?: "numbers.tsv"))
    val threads = System.getenv("THREADS")?.toInt() ?: 4

    val loading = System.nanoTime()
    Whisper(model, threads).use { whisper ->
        println("model ${model.name}, $threads threads, loaded in ${(System.nanoTime() - loading) / 1_000_000} ms")
        println("peak memory after loading ${peakMegabytes()} MB")
        whisper.read(readFixtureWav(all.first().file), "en")
        println("peak memory after the first clip ${peakMegabytes()} MB")

        fullWindow(whisper, all)
        val rows = all.map { clip -> read(whisper, score, clip) }
        result.writeText(
            "set\tname\tlanguage\trecording\terror\tdetected\tnoSpeech\tlogProbability\ttokens\tseconds\tmelMs\tencodeMs\tdecodeMs\ttext\n" +
                rows.joinToString("") { it.line + "\n" },
            Charsets.UTF_8,
        )
        summary(rows)
        if (System.getenv("QUICK") != "1") {
            nonSpeech(whisper)
        }
    }

    println("peak memory ${peakMegabytes()} MB")
}

private class Row(val set: String, val language: String, val error: Double, val detectedRight: Boolean, val line: String)

private fun read(whisper: Whisper, score: Score, clip: Clip): Row {
    val samples = readFixtureWav(clip.file)
    val forced = clip.language.takeIf { it != NONE }
    val window = whisper.read(samples, forced)
    val error = score.errorRate(clip.language, clip.expected, window.text)
    val line = listOf(
        clip.set, clip.name, clip.language, clip.recording, "%.1f".format(Locale.ROOT, error * 100), window.language,
        "%.3f".format(Locale.ROOT, window.noSpeech), "%.2f".format(Locale.ROOT, window.meanLogProbability), window.tokens,
        "%.1f".format(Locale.ROOT, samples.size.toDouble() / SAMPLE_RATE), window.melMs, window.encodeMs, window.decodeMs,
        window.text.replace('\n', ' ').replace('\t', ' '),
    ).joinToString("\t")

    return Row(clip.set, clip.language, error, window.language == clip.language, line)
}

private fun summary(rows: List<Row>) {
    println("set\tlanguage\tclips\tmean error %\tworst %\tlanguage detected")
    rows.filter { it.language != NONE }.groupBy { it.set to it.language }.toSortedMap(compareBy({ it.first }, { it.second }))
        .forEach { (key, group) ->
            val mean = group.sumOf { it.error } / group.size * 100
            val worst = group.maxOf { it.error } * 100
            val detected = group.count { it.detectedRight }
            println("${key.first}\t${key.second}\t${group.size}\t%.1f\t%.1f\t$detected/${group.size}".format(Locale.ROOT, mean, worst))
        }
}

/** Speed on a full 30 s window of speech: clips of one language, one after another, cut at 30 s. */
private fun fullWindow(whisper: Whisper, all: List<Clip>) {
    val language = if (all.any { it.language == "en" }) "en" else all.first { it.language != NONE }.language
    val parts = all.filter { it.language == language && it.recording != "pause" }.map { readFixtureWav(it.file) }
    val joined = FloatArray(Mel.WINDOW_SAMPLES)
    var length = 0
    while (length < joined.size) {
        for (part in parts) {
            val count = max(0, minOf(part.size, joined.size - length))
            part.copyInto(joined, length, 0, count)
            length += count
        }
    }

    val window = whisper.read(joined, language)
    val total = window.melMs + window.encodeMs + window.decodeMs
    println(
        "full 30 s window ($language): mel ${window.melMs} ms, encoder ${window.encodeMs} ms, detection and decoder " +
            "${window.decodeMs} ms for ${window.tokens} tokens; real-time factor %.3f".format(Locale.ROOT, total / 30_000.0),
    )
}

/** Inputs with no speech at all, besides the fixture: what does the model write? */
private fun nonSpeech(whisper: Whisper) {
    val random = Random(7)
    val inputs = listOf("digital zero" to 0f, "noise -40 dB" to 0.01f, "noise -20 dB" to 0.1f)
    for ((name, level) in inputs) {
        val samples = FloatArray(10 * SAMPLE_RATE) { (random.nextFloat() * 2 - 1) * level * 1.73f }
        for (language in listOf(null, "en", "ru", "he", "ja")) {
            val window = whisper.read(samples, language)
            val figures = "noSpeech %.2f, logProbability %.2f".format(Locale.ROOT, window.noSpeech, window.meanLogProbability)
            println("no speech: $name, ${language ?: "auto (${window.language})"}: $figures, '${window.text.take(80)}'")
        }
    }
}

fun peakMegabytes(): Long {
    val status = File("/proc/self/status")
    if (status.exists()) {
        return status.readLines().first { it.startsWith("VmHWM:") }.filter { it.isDigit() }.toLong() / 1024
    }

    val command = "(Get-Process -Id ${ProcessHandle.current().pid()}).PeakWorkingSet64"
    val process = ProcessBuilder("powershell", "-NoProfile", "-Command", command).redirectErrorStream(true).start()
    return process.inputStream.bufferedReader().readText().trim().toLong() / (1024 * 1024)
}
