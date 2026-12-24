package com.glyphdraft.engine.ocr

import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.detail
import com.glyphdraft.engine.layout.PlacedLine
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.ModelManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bytedeco.tesseract.global.tesseract

/**
 * Reads Hebrew with Tesseract (`heb` from `tessdata_fast`) through the JavaCPP presets, the same code on the desktop and
 * on Android. Tesseract is opened on first use and kept until [close]; it is not thread safe, so calls are one at a time.
 * A tilted page is turned level first ([PageLeveller]), so the places of the lines are those on the level page.
 *
 * On a printed page the words that `heb` cannot be trusted with are read again with `eng`, each stretch on its own, for
 * the Latin letters inside the Hebrew ([LatinWords], decision 0047). Handwriting is left as `heb` reads it.
 *
 * [probe] and [read] both need a full recognition. The engine calls them one after the other with the same image, so the
 * result of the last page is kept and the second call costs nothing.
 *
 * The JavaCPP cache folder has to be set before the first use (`JavaCppNativeLibraries.prepare` on the desktop).
 */
class TesseractHebrewReader(catalog: FileModelCatalog) : HebrewReader {
    private val lock = Any()
    private val hebrew = TesseractModel(catalog, ModelManifest.hebrewData, "heb")
    private val english = TesseractModel(catalog, ModelManifest.englishData, "eng", tesseract.PSM_SINGLE_WORD)
    private var last: PageRead? = null

    override suspend fun probe(image: PixelImage): Outcome<Float> =
        withContext(Dispatchers.Default) {
            when (val page = pageOf(image)) {
                is Outcome.Failure -> page
                is Outcome.Success -> Outcome.Success(page.value.confidence)
            }
        }

    override suspend fun read(image: PixelImage): Outcome<List<PlacedLine>> =
        withContext(Dispatchers.Default) {
            when (val page = pageOf(image)) {
                is Outcome.Failure -> page
                is Outcome.Success -> Outcome.Success(page.value.lines)
            }
        }

    override fun close() {
        synchronized(lock) {
            hebrew.close()
            english.close()
            last = null
        }
    }

    private fun pageOf(image: PixelImage): Outcome<PageRead> =
        synchronized(lock) {
            val cached = last
            if (cached != null && cached.image === image) {
                return@synchronized Outcome.Success(cached)
            }

            val read = recognize(image)
            if (read is Outcome.Success) {
                last = read.value
            }

            read
        }

    private fun recognize(image: PixelImage): Outcome<PageRead> {
        try {
            val level = PageLeveller.level(image)
            val page =
                when (val read = hebrew.read(level)) {
                    is Outcome.Failure -> return read
                    is Outcome.Success -> read.value
                }
            val lines =
                when (val restored = withLatinWords(level, page)) {
                    is Outcome.Failure -> return restored
                    is Outcome.Success -> restored.value
                }

            return Outcome.Success(PageRead(image, lines.mapNotNull(::placed), page.confidence))
        } catch (e: UnsatisfiedLinkError) {
            return Outcome.Failure(ModelProblem.LibraryNotLoaded("Tesseract", e.detail), e)
        } catch (e: NoClassDefFoundError) {
            // JavaCPP reports a failed library load of a class initializer as this on later uses.
            return Outcome.Failure(ModelProblem.LibraryNotLoaded("Tesseract", e.detail), e)
        } catch (e: RuntimeException) {
            return Outcome.Failure(ModelProblem.Failed("Tesseract: ${e.detail}"), e)
        }
    }

    /** The lines of [page], read from [image], with the Latin words of a printed page put back. */
    private fun withLatinWords(image: PixelImage, page: TesseractPage): Outcome<List<ReadLine>> {
        if (page.confidence < MIN_PRINT_CONFIDENCE) {
            return Outcome.Success(page.lines)
        }

        val spots = page.lines.map(LatinWords::spots)
        val areas = spots.flatten().map { it.area }
        if (areas.isEmpty()) {
            return Outcome.Success(page.lines)
        }

        return when (val read = english.readAreas(image, areas)) {
            is Outcome.Failure -> read
            is Outcome.Success -> {
                val texts = read.value.iterator()
                val restored =
                    page.lines.mapIndexed { index, line ->
                        val readings = spots[index].map { it to texts.next() }
                        line.copy(text = LatinWords.restore(line, readings))
                    }
                Outcome.Success(restored)
            }
        }
    }

    private fun placed(line: ReadLine): PlacedLine? = hebrewLine(line.text, line.box.left, line.box.top, line.box.right, line.box.bottom)

    private class PageRead(val image: PixelImage, val lines: List<PlacedLine>, val confidence: Float)

    private companion object {
        /** Mean `heb` confidence from which a page is print: handwriting measured 0.34 to 0.63, mixed print 0.70 and more. */
        const val MIN_PRINT_CONFIDENCE = 0.65f
    }
}

/**
 * The line of [text] in the pixel rectangle given, or null when the text is blank. Hebrew runs to the left, so the line
 * starts at its [right] edge: the edges are mirrored.
 */
internal fun hebrewLine(text: String, left: Int, top: Int, right: Int, bottom: Int): PlacedLine? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) {
        return null
    }

    return PlacedLine(
        text = trimmed,
        start = -right.toDouble(),
        end = -left.toDouble(),
        center = (top + bottom) / 2.0,
        height = (bottom - top).toDouble(),
    )
}
