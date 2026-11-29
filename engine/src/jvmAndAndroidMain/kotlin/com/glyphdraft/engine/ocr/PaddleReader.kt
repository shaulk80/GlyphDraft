package com.glyphdraft.engine.ocr

import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Script
import com.glyphdraft.engine.language.TextScripts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The PP-OCR side of the engine: opens the detector and the recognizers of [source] when they are first needed and
 * keeps them (an ONNX session takes a few hundred milliseconds to load), and reads a page with the recognizer of a pack.
 * [close] releases the sessions.
 */
class PaddleReader(private val source: PaddleModelSource) : AutoCloseable {
    private val lock = Mutex()
    private var detector: BoxDetector? = null
    private var ocr: PaddleOcr? = null
    private val recognizers = HashMap<String, LineRecognizer>()

    /** Finds the text of [image] once, in reading order; the rows can then be read with any pack ([read], [chooseBest]). */
    suspend fun detectRows(image: PixelImage): Outcome<List<List<TextBox>>> =
        when (val pipeline = pipeline()) {
            is Outcome.Failure -> pipeline
            is Outcome.Success -> pipeline.value.detectRows(image)
        }

    /** Reads [rows] with the recognizer of the pack [packId]. */
    suspend fun read(image: PixelImage, rows: List<List<TextBox>>, packId: String): Outcome<OcrPage> {
        val pipeline =
            when (val opened = pipeline()) {
                is Outcome.Failure -> return opened
                is Outcome.Success -> opened.value
            }

        return when (val recognizer = recognizer(packId)) {
            is Outcome.Failure -> recognizer
            is Outcome.Success -> pipeline.read(image, rows, recognizer.value)
        }
    }

    /**
     * The pack of [packs] whose recognizer reads the page best, judged on its [PROBE_LINES] longest lines (spike
     * strategy C: the same choice as reading every line with every recognizer, with the detection shared). A tie goes
     * to the first pack. [packs] must not be empty.
     *
     * First a pack that writes the lines in a script that only it serves among [packs] wins ([ownScriptRead]): every
     * recognizer knows Latin letters and writes them for text it cannot read, so only another script is evidence.
     * Otherwise, and between two such packs, the mean confidence of the lines decides. It only ranks these recognizers
     * against each other: a recognizer is also sure of itself on text it cannot read (the PP-OCRv5 Latin one read
     * Hebrew with 0.84, and a Russian one is less sure of handwritten Russian than the Latin one), so it is no proof
     * that the winner is right.
     */
    suspend fun chooseBest(image: PixelImage, rows: List<List<TextBox>>, packs: List<ModelPack>): Outcome<ModelPack> {
        if (packs.size == 1) {
            return Outcome.Success(packs.first())
        }

        val probe = longestLines(rows)
        val probed = ArrayList<Probed>()
        for (pack in packs) {
            when (val page = read(image, probe, pack.id)) {
                is Outcome.Failure -> return page
                is Outcome.Success -> probed.add(Probed(pack, ownScriptRead(page.value.text, pack, packs), page.value.confidence))
            }
        }

        val best = probed.maxWith(compareBy<Probed> { it.ownScript }.thenBy { it.confidence })

        return Outcome.Success(best.pack)
    }

    /**
     * Whether [text], as [pack] read it, is mostly in a script that no other pack of [packs] serves and that is not
     * Latin, with at least [MIN_OWN_SCRIPT_LETTERS] letters of it.
     */
    private fun ownScriptRead(text: String, pack: ModelPack, packs: List<ModelPack>): Boolean {
        val profile = TextScripts.profile(text)
        val script = profile.dominant
        if (script == null || script == Script.LATIN) {
            return false
        }

        val serving = packs.filter { candidate -> candidate.languages.any { it.script == script } }

        return serving == listOf(pack) && profile.count(script) >= MIN_OWN_SCRIPT_LETTERS
    }

    override fun close() {
        recognizers.values.forEach { it.close() }
        recognizers.clear()
        detector?.close()
        detector = null
        ocr = null
    }

    private suspend fun pipeline(): Outcome<PaddleOcr> =
        lock.withLock {
            val existing = ocr
            if (existing != null) {
                return@withLock Outcome.Success(existing)
            }

            when (val opened = withContext(Dispatchers.Default) { source.openDetector() }) {
                is Outcome.Failure -> opened
                is Outcome.Success -> {
                    detector = opened.value
                    val created = PaddleOcr(opened.value)
                    ocr = created
                    Outcome.Success(created)
                }
            }
        }

    private suspend fun recognizer(packId: String): Outcome<LineRecognizer> =
        lock.withLock {
            val existing = recognizers[packId]
            if (existing != null) {
                return@withLock Outcome.Success(existing)
            }

            when (val opened = withContext(Dispatchers.Default) { source.openRecognizer(packId) }) {
                is Outcome.Failure -> opened
                is Outcome.Success -> {
                    recognizers[packId] = opened.value
                    opened
                }
            }
        }

    /** The [PROBE_LINES] longest boxes of the page, each in a row of its own, in reading order. */
    private fun longestLines(rows: List<List<TextBox>>): List<List<TextBox>> {
        val longest = rows.flatten().sortedByDescending { it.length }.take(PROBE_LINES)
        return rows.flatten().filter { box -> longest.any { it === box } }.map { listOf(it) }
    }

    /** What a pack made of the probe lines. */
    private class Probed(val pack: ModelPack, val ownScript: Boolean, val confidence: Float)

    companion object {
        const val PROBE_LINES = 2

        /** Fewer letters are too easily a misreading to say which script a page is in. */
        const val MIN_OWN_SCRIPT_LETTERS = 4
    }
}
