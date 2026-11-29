package spike

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.engine.layout.PageLayout
import com.glyphdraft.engine.ocr.AwtImageDecoder
import com.glyphdraft.engine.ocr.BoxDetector
import com.glyphdraft.engine.ocr.LineRecognizer
import com.glyphdraft.engine.ocr.PaddleOcr
import com.glyphdraft.engine.ocr.PixelImage
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking

/**
 * One way to read a page, written `detector@longSide:recognizer`, followed by any of: `+boxes` to give a line reader
 * the detector's boxes as they are instead of one box per row; `+white` to whiten the paper of every line first
 * (`+white75` names the share of a line, in percent, that is taken to be darker than paper); `+level` to put the lines
 * in reading order after taking the tilt of the page out.
 */
data class Config(val name: String, val detector: String, val longSide: Int, val recognizer: String, val flags: List<String>) {
    val boxes: Boolean get() = "boxes" in flags

    val level: Boolean get() = "level" in flags

    /** The paper share of the whitening, or null without `+white`. */
    val paperShare: Double?
        get() {
            val flag = flags.firstOrNull { it.startsWith("white") } ?: return null
            val percent = flag.removePrefix("white").toIntOrNull() ?: DEFAULT_PAPER_PERCENT

            return percent / 100.0
        }

    companion object {
        private const val DEFAULT_PAPER_PERCENT = 60
        private val pattern = Regex("([a-z0-9-]+)@(\\d+):([a-z0-9-]+)((?:\\+(?:boxes|level|white\\d{0,2}))*)")

        fun parse(text: String): Outcome<Config> {
            val match = pattern.matchEntire(text)
                ?: return Outcome.Failure("'$text' is not a configuration; write it as detector@longSide:recognizer.")
            val (detector, longSide, recognizer, flags) = match.destructured

            return Outcome.Success(Config(text, detector, longSide.toInt(), recognizer, flags.split('+').filter { it.isNotEmpty() }))
        }
    }
}

/** What one configuration made of one page. */
data class PageResult(
    val config: Config,
    val page: Page,
    val errorRate: Double,
    val boxes: Int,
    val detectMillis: Long,
    val readMillis: Long,
    val text: String,
)

/** Reads pages with one configuration at a time; [rotation] (degrees, clockwise) slants every page first. */
class Bench(private val pages: List<Page>, private val rotation: Double) {
    private val decoder = AwtImageDecoder()

    fun run(config: Config): Outcome<List<PageResult>> {
        val spec = Models.recognizers[config.recognizer]
            ?: return Outcome.Failure("Unknown recognizer '${config.recognizer}'. Known: ${Models.recognizers.keys}")
        val wanted = pages.filter { it.language in spec.languages }
        val recognizers = HashMap<File, LineRecognizer>()

        return Models.openDetector(config.detector, config.longSide).flatMap { opened ->
            val detector = if (spec.readsLines && !config.boxes) RowMergingDetector(opened) else opened
            try {
                readAll(config, wanted, detector) { page ->
                    val folder = spec.folder(page.language)
                    val known = recognizers[folder]
                    if (known != null) {
                        Outcome.Success(known)
                    } else {
                        spec.open(folder).flatMap {
                            val share = config.paperShare
                            val recognizer = if (share == null) it else Whitening(it, share)
                            recognizers[folder] = recognizer
                            Outcome.Success(recognizer)
                        }
                    }
                }
            } finally {
                recognizers.values.forEach { it.close() }
                detector.close()
            }
        }
    }

    private fun readAll(
        config: Config,
        wanted: List<Page>,
        detector: BoxDetector,
        recognizerFor: (Page) -> Outcome<LineRecognizer>,
    ): Outcome<List<PageResult>> {
        val results = ArrayList<PageResult>()
        val ocr = PaddleOcr(detector)
        val warmed = HashSet<File?>()
        for (page in wanted) {
            val outcome =
                image(page).flatMap { image ->
                    recognizerFor(page).flatMap { recognizer ->
                        // The first run of a model is slower than the rest, so each recognizer gets one that is not timed.
                        if (warmed.add(Models.recognizers.getValue(config.recognizer).folder(page.language))) {
                            read(config, page, image, ocr, recognizer)
                        }
                        read(config, page, image, ocr, recognizer)
                    }
                }
            when (outcome) {
                is Outcome.Failure -> return outcome
                is Outcome.Success -> results.add(outcome.value)
            }
        }

        return Outcome.Success(results)
    }

    private fun read(config: Config, page: Page, image: PixelImage, ocr: PaddleOcr, recognizer: LineRecognizer): Outcome<PageResult> =
        runBlocking {
            val start = System.nanoTime()
            ocr.detectRows(image).flatMap { rows ->
                val detected = System.nanoTime()
                runBlocking { ocr.read(image, rows, recognizer) }.flatMap { read ->
                    val done = System.nanoTime()
                    val ordered = if (config.level) LevelOrder.of(read) else read
                    val text = PageLayout.compose(ordered.placedLines()).text
                    val millis = 1_000_000
                    Outcome.Success(
                        PageResult(config, page, page.errorRate(text), rows.sumOf { it.size }, (detected - start) / millis, (done - detected) / millis, text),
                    )
                }
            }
        }

    fun image(page: Page): Outcome<PixelImage> =
        try {
            decoder.decode(page.image.readBytes()).flatMap { Outcome.Success(if (rotation == 0.0) it else Rotation.of(it, rotation)) }
        } catch (e: IOException) {
            Outcome.Failure("${page.image.path} could not be read: ${e.message}", e)
        }
}
