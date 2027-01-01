package spike

import com.glyphdraft.core.Language
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.TranslationManifest
import com.glyphdraft.engine.speech.SpeechScore
import com.glyphdraft.engine.translation.OnDeviceTranslator
import com.glyphdraft.engine.translation.OnnxDirectionSource
import java.io.File
import java.lang.management.ManagementFactory
import java.util.Collections
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking

private const val USAGE = """
  vad <files>                                       speech found by the detector, its speed
  file <base|small> <files>                         read as a file, as the product does
  live <base|small> <rule;rule...> <files>          fed at speaking speed, time only counted
  real <base|small> <rule> <file> [<from>-<to>]     fed at speaking speed on the clock, translating beside it when asked
  first <base|small> <seconds,...> <files>          the language told from the first seconds of speech
<files>: audio files or folders of WAV files, separated by |. The language is the start of the name.
"""

private val MODELS = File("engine/build/test-models").toPath()
private val VAD = File("data/spike-models/m14/silero_vad.onnx").toPath()
private val OUT = File("data/spike-readings/m14")
private val score = SpeechScore(File("engine/src/test/resources/fixtures/speech-numbers.tsv"))

fun main(args: Array<String>) {
    OUT.mkdirs()
    when (args.firstOrNull()) {
        "vad" -> vad(filesOf(args[1]))
        "file" -> readFiles(args[1], filesOf(args[2]))
        "live" -> live(args[1], args[2].split(';').map { Rule.parse(it) }, filesOf(args[3]))
        "real" -> real(args[1], Rule.parse(args[2]), File(args[3]), args.getOrNull(4))
        "first" -> first(args[1], args[2].split(',').map { it.toDouble() }, filesOf(args[3]))
        else -> println(USAGE)
    }
}

private fun filesOf(text: String): List<File> =
    text.split('|').map { File(it) }.flatMap { file ->
        if (file.isDirectory) file.listFiles().orEmpty().filter { it.extension == "wav" }.sortedBy { it.name } else listOf(file)
    }

private fun languageOf(file: File): Language? = Language.Supported.firstOrNull { it.code == file.name.substringBefore('-') }

private fun isCjk(language: Language?) = language == Language.Chinese || language == Language.Japanese

private fun errorOf(file: File, text: String): Double? {
    val expected = File(file.parentFile, "${file.nameWithoutExtension}.txt")
    val language = languageOf(file)
    if (!expected.isFile || language == null) {
        return null
    }

    return score.errorRate(language, expected.readText(), text) * 100
}

private fun percent(value: Double?): String = value?.let { "%.1f".format(it) } ?: "-"

private fun List<Double>.at(share: Double): Double = if (isEmpty()) 0.0 else sorted()[((size - 1) * share).toInt()]

private fun keep(name: String, text: String) = File(OUT, "$name.txt").writeText(text)

private fun vad(files: List<File>) {
    println("file\tseconds\tlevel %\tdetector %\tphrases by level\tphrases by detector\tms per s")
    SileroVad(VAD).use { detector ->
        for (file in files) {
            val samples = readAudio(file)
            val byLevel = levelTimeline(levelsOf(samples))
            val clock = System.nanoTime()
            val byDetector = detector.timeline(samples)
            val taken = (System.nanoTime() - clock) / 1e6
            val length = samples.size / 16_000.0
            fun share(timeline: Timeline) = "%.0f".format(100.0 * timeline.sounding.count { it } / timeline.sounding.size)
            println("${file.name}\t${"%.0f".format(length)}\t${share(byLevel)}\t${share(byDetector)}\t${phrases(byLevel)}\t${phrases(byDetector)}\t${"%.1f".format(taken / length)}")
        }
    }
}

private fun phrases(timeline: Timeline): Int {
    var count = 0
    var quiet = 6
    for (sounds in timeline.sounding) {
        if (sounds && quiet >= 6) {
            count++
        }
        quiet = if (sounds) 0 else quiet + 1
    }

    return count
}

private fun readFiles(model: String, files: List<File>) {
    Whisper(MODELS, "speech-$model").use { whisper ->
        println("model\trule\tfile\terror %\tbusy %")
        for (file in files) {
            val samples = readAudio(file)
            val clock = System.nanoTime()
            val text = whisper.readFile(samples, languageOf(file))
            val busy = (System.nanoTime() - clock) / 1e9 / (samples.size / 16_000.0)
            keep("$model-file-${file.nameWithoutExtension}", text)
            println("$model\tfile\t${file.name}\t${percent(errorOf(file, text))}\t${percent(busy * 100)}\t${if (text.length < 100) text else ""}")
        }
    }
}

private class Sound(file: File, detector: SileroVad, range: String? = null) {
    val samples = readAudio(file).let { all -> range?.split('-')?.let { (a, b) -> all.copyOfRange(a.toInt() * 16_000, minOf(all.size, b.toInt() * 16_000)) } ?: all }
    val levels = levelsOf(samples)
    val byLevel = levelTimeline(levels)
    val byDetector = detector.timeline(samples)
    val frames get() = levels.size

    fun reader(rule: Rule, whisper: Whisper, language: Language?, drafts: Whisper = whisper): (Job) -> String =
        { job ->
            when {
                !job.reads -> ""
                rule.gate && byDetector.count(job.from, job.to) < 3 -> ""
                else -> {
                    val window = samples.copyOfRange(job.from * FRAME, job.to * FRAME)
                    val timeline = if (rule.vad) byDetector else byLevel
                    val read = if (job.careful) whisper.readCarefully(window, timeline.sounding.copyOfRange(job.from, job.to), language) else drafts.readOnce(window, language)
                    read.second
                }
            }
        }
}

private const val LIVE_HEADER = "model\trule\tfile\terror %\tdelay median\tdelay 95 %\tdelay max\tbusy %\treadings\treading median\treading max\trewritten %"

private fun lineOf(model: String, rule: Rule, file: File, sound: Sound, screen: Screen): String {
    val words = screen.text.let { text -> if (isCjk(languageOf(file))) text.count { it.isLetterOrDigit() } else text.split(Regex("\\s+")).size }
    fun short(value: Double) = "%.1f".format(value)

    return listOf(
        model, rule.name, file.name, percent(errorOf(file, screen.text)),
        short(screen.delays.at(0.5)), short(screen.delays.at(0.95)), short(screen.delays.at(1.0)),
        short(100 * screen.busy / seconds(sound.frames)),
        screen.readings.size, short(screen.readings.at(0.5)), short(screen.readings.at(1.0)),
        short(100.0 * screen.rewritten / maxOf(1, words)),
    ).joinToString("\t") + if (screen.text.length < 100) "\t${screen.text.replace('\n', '/')}" else ""
}

private fun live(model: String, rules: List<Rule>, files: List<File>) {
    val detector = SileroVad(VAD)
    val base = if (rules.any { it.mixed }) Whisper(MODELS, "speech-base") else null
    base?.readOnce(FloatArray(16_000), Language.English)
    Whisper(MODELS, "speech-$model").use { whisper ->
        whisper.readOnce(FloatArray(16_000), Language.English)
        println(LIVE_HEADER)
        for (file in files) {
            val sound = Sound(file, detector)
            for (rule in rules) {
                val worker = CountingWorker(sound.reader(rule, whisper, languageOf(file), if (rule.mixed) checkNotNull(base) else whisper))
                val screen = Screen(sound.byDetector, isCjk(languageOf(file)))
                val cutter = Cutter(rule, sound.levels, if (rule.vad) sound.byDetector else sound.byLevel, worker)
                for (frame in 0 until sound.frames) {
                    val now = seconds(frame + 1)
                    worker.poll(now).forEach { screen.take(it) }
                    cutter.take(frame, now)
                }
                cutter.finish(seconds(sound.frames))
                worker.drain().forEach { screen.take(it) }
                keep("$model-${rule.name}-${file.nameWithoutExtension}", screen.text)
                keep("log-$model-${rule.name}-${file.nameWithoutExtension}", screen.log.joinToString("\n"))
                println(lineOf(model, rule, file, sound, screen))
            }
        }
    }
    base?.close()
}

/** On the clock. With `-Dto=ru` every finished piece is translated on another thread, with the model kept loaded. */
private fun real(model: String, rule: Rule, file: File, range: String?) {
    val target = System.getProperty("to")?.let { code -> Language.Supported.first { it.code == code } }
    val language = checkNotNull(languageOf(file)) { "the name of the file has no language" }
    val catalog = FileModelCatalog(TranslationManifest.packs, MODELS)
    val translator = OnDeviceTranslator(catalog, OnnxDirectionSource(catalog))
    val translations = Executors.newSingleThreadExecutor()
    val times = Collections.synchronizedList(ArrayList<Double>())
    val process = ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean
    val pid = ProcessHandle.current().pid()

    SileroVad(VAD).use { detector ->
        Whisper(MODELS, "speech-$model").use { whisper ->
            val sound = Sound(file, detector, range)
            whisper.readOnce(FloatArray(16_000), language)
            val start = System.nanoTime()
            val cpu = process.processCpuTime
            val clock = { (System.nanoTime() - start) / 1e9 }
            val worker = ThreadWorker(clock, sound.reader(rule, whisper, language))
            val screen = Screen(sound.byDetector, isCjk(language))
            val cutter = Cutter(rule, sound.levels, if (rule.vad) sound.byDetector else sound.byLevel, worker)
            var translated = 0
            fun translateNew() {
                while (target != null && translated < screen.pieces.size) {
                    val piece = screen.pieces[translated++]
                    translations.submit {
                        val from = System.nanoTime()
                        runBlocking { translator.translate(piece, language, target).orStop() }
                        times.add((System.nanoTime() - from) / 1e9)
                    }
                }
            }
            for (frame in 0 until sound.frames) {
                val wait = seconds(frame + 1) - clock()
                if (wait > 0) {
                    Thread.sleep((wait * 1000).toLong())
                }
                worker.poll(clock()).forEach { screen.take(it) }
                cutter.take(frame, clock())
                translateNew()
                if ((frame + 1) % (5 * 60 * FRAMES_PER_SECOND) == 0) {
                    val recent = screen.delays.takeLast(600)
                    println("minute ${(frame + 1) / 600}: delay median ${"%.1f".format(recent.at(0.5))}, max ${"%.1f".format(recent.at(1.0))}, ${memoryOf(pid)}")
                }
            }
            cutter.finish(clock())
            worker.drain().forEach { screen.take(it) }
            translateNew()
            translations.shutdown()
            translations.awaitTermination(5, TimeUnit.MINUTES)
            worker.close()
            keep("$model-real-${rule.name}-${file.nameWithoutExtension}", screen.text)
            println(LIVE_HEADER)
            println(lineOf(model, rule, file, sound, screen))
            println("processor: ${"%.1f".format((process.processCpuTime - cpu) / 1e9 / clock())} of ${process.availableProcessors} threads on average; ${memoryOf(pid)}")
            if (times.isNotEmpty()) {
                println("translations: ${times.size}, median ${"%.2f".format(times.at(0.5))} s, 95 % ${"%.2f".format(times.at(0.95))} s, max ${"%.2f".format(times.at(1.0))} s")
            }
        }
    }
    translator.close()
}

/** The working set of this process now and at its peak (Windows). */
private fun memoryOf(pid: Long): String {
    val command = "\$p = Get-Process -Id $pid; '{0:N0} MB, peak {1:N0} MB' -f (\$p.WorkingSet64 / 1MB), (\$p.PeakWorkingSet64 / 1MB)"
    val process = ProcessBuilder("powershell.exe", "-NoProfile", "-Command", command).redirectErrorStream(true).start()

    return process.inputStream.bufferedReader().readText().trim()
}

private fun first(model: String, lengths: List<Double>, files: List<File>) {
    val detector = SileroVad(VAD)
    Whisper(MODELS, "speech-$model").use { whisper ->
        println("file\t" + lengths.joinToString("\t") { "$it s" })
        for (file in files) {
            val sound = Sound(file, detector)
            val start = maxOf(0, sound.byDetector.sounding.indexOfFirst { it } - 2)
            val found =
                lengths.map { length ->
                    val to = minOf(sound.frames, start + (length * FRAMES_PER_SECOND).toInt())
                    whisper.readOnce(sound.samples.copyOfRange(start * FRAME, to * FRAME), null).first?.code ?: "none"
                }
            println("${file.name}\t" + found.joinToString("\t"))
        }
    }
}
