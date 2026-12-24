package com.glyphdraft.engine.ocr

import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.ModelFile
import org.bytedeco.javacpp.BytePointer
import org.bytedeco.tesseract.ResultIterator
import org.bytedeco.tesseract.TessBaseAPI
import org.bytedeco.tesseract.global.tesseract

/** The pixel rectangle of a word, a line or an area to read. */
internal data class WordBox(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * A word as Tesseract read it, with its [confidence] from 0 to 100. [hyphenLeft] is the left edge of the first hyphen in
 * it, or null when it has none.
 */
internal data class ReadWord(val text: String, val confidence: Float, val box: WordBox, val hyphenLeft: Int? = null)

/** What Tesseract read in one area of a page, with its mean [confidence] from 0 to 100. */
internal data class AreaText(val text: String, val confidence: Float)

/** A text line as Tesseract read it: the whole [text] and its [words], both in reading order. */
internal data class ReadLine(val text: String, val box: WordBox, val words: List<ReadWord>)

/** One page as Tesseract read it; [confidence] is the mean word confidence, 0 to 1. */
internal class TesseractPage(val lines: List<ReadLine>, val confidence: Float)

/**
 * Tesseract with the [data] file of one [language], which takes what it is given as [pageSegMode] says (a narrow area
 * of [readAreas] is taken as one character). It is opened on first use and kept until [close]; it is not thread safe, so
 * the caller reads one page at a time.
 */
internal class TesseractModel(
    private val catalog: FileModelCatalog,
    private val data: ModelFile,
    private val language: String,
    private val pageSegMode: Int = tesseract.PSM_AUTO,
) : AutoCloseable {
    private var api: TessBaseAPI? = null

    fun read(page: PixelImage): Outcome<TesseractPage> {
        val tesseractApi =
            when (val opened = apiWith(page)) {
                is Outcome.Failure -> return opened
                is Outcome.Success -> opened.value
            }

        if (tesseractApi.Recognize(null) != 0) {
            return Outcome.Failure(ModelProblem.Failed("Tesseract gave no result"))
        }

        val lines = readLines(tesseractApi)
        val confidence = tesseractApi.MeanTextConf() / PERCENT
        tesseractApi.Clear()
        return Outcome.Success(TesseractPage(lines, confidence))
    }

    /** What is written in each of [areas] of [page], in their order. */
    fun readAreas(page: PixelImage, areas: List<WordBox>): Outcome<List<AreaText>> {
        val tesseractApi =
            when (val opened = apiWith(page)) {
                is Outcome.Failure -> return opened
                is Outcome.Success -> opened.value
            }

        val texts = areas.map { readArea(tesseractApi, page, it) }
        tesseractApi.Clear()
        return Outcome.Success(texts)
    }

    override fun close() {
        api?.End()
        api?.close()
        api = null
    }

    private fun apiWith(page: PixelImage): Outcome<TessBaseAPI> {
        val opened = openApi()
        if (opened is Outcome.Success) {
            val width = page.width * RGB_BYTES_PER_PIXEL
            opened.value.SetImage(page.toRgbBytes(), page.width, page.height, RGB_BYTES_PER_PIXEL, width)
            // The decoded image has no resolution; without this Tesseract guesses one and logs it for every page.
            opened.value.SetSourceResolution(SOURCE_DPI)
        }

        return opened
    }

    /** The text of [area], cut to the page; empty when nothing of it is on the page or it cannot be read. */
    private fun readArea(tesseractApi: TessBaseAPI, page: PixelImage, area: WordBox): AreaText {
        val left = area.left.coerceAtLeast(0)
        val top = area.top.coerceAtLeast(0)
        val width = area.right.coerceAtMost(page.width) - left
        val height = area.bottom.coerceAtMost(page.height) - top
        if (width <= 0 || height <= 0) {
            return AreaText("", 0f)
        }

        // What is no wider than high is one character, which read as a word is often doubted or doubled.
        tesseractApi.SetPageSegMode(if (width <= height) tesseract.PSM_SINGLE_CHAR else pageSegMode)
        tesseractApi.SetRectangle(left, top, width, height)
        if (tesseractApi.Recognize(null) != 0) {
            return AreaText("", 0f)
        }

        val text = textOf(tesseractApi.GetUTF8Text()).orEmpty().replace('\n', ' ')
        return AreaText(text, tesseractApi.MeanTextConf().toFloat())
    }

    private fun openApi(): Outcome<TessBaseAPI> {
        val open = api
        if (open != null) {
            return Outcome.Success(open)
        }

        if (!catalog.hasFile(data)) {
            return Outcome.Failure(ModelProblem.Unusable("${data.path} is missing"))
        }

        val dataFolder = catalog.pathOf(data).parent.toAbsolutePath().toString()
        val created = TessBaseAPI()
        if (created.Init(dataFolder, language) != 0) {
            created.close()
            return Outcome.Failure(ModelProblem.Unusable("Tesseract did not load ${data.path} from $dataFolder"))
        }

        created.SetPageSegMode(pageSegMode)
        api = created
        return Outcome.Success(created)
    }

    /**
     * The text lines of the recognized page with their words. Tesseract also groups lines into paragraphs, but splits a
     * page where the image has no gap (the Hebrew fixture), so only the places of the lines are used.
     */
    private fun readLines(tesseractApi: TessBaseAPI): List<ReadLine> {
        val iterator = tesseract.TessBaseAPIGetIterator(tesseractApi)
        if (iterator == null || iterator.isNull) {
            return emptyList()
        }

        try {
            val lines = ArrayList<ReadLine>()
            var words = ArrayList<ReadWord>()
            val place = tesseract.TessResultIteratorGetPageIterator(iterator)
            do {
                if (tesseract.TessPageIteratorIsAtBeginningOf(place, tesseract.RIL_TEXTLINE)) {
                    words = ArrayList()
                    val text = textAt(iterator, tesseract.RIL_TEXTLINE)
                    val box = boxAt(iterator, tesseract.RIL_TEXTLINE)
                    if (text != null && box != null) {
                        lines.add(ReadLine(text, box, words))
                    }
                }

                if (tesseract.TessPageIteratorIsAtBeginningOf(place, tesseract.RIL_WORD)) {
                    readWord(iterator)?.let(words::add)
                }

                noteHyphen(iterator, words)
            } while (tesseract.TessResultIteratorNext(iterator, tesseract.RIL_SYMBOL))

            return lines
        } finally {
            tesseract.TessResultIteratorDelete(iterator)
        }
    }

    /** The word [iterator] stands on, or null when it has no text. */
    private fun readWord(iterator: ResultIterator): ReadWord? {
        val text = textAt(iterator, tesseract.RIL_WORD) ?: return null
        val box = boxAt(iterator, tesseract.RIL_WORD) ?: return null
        return ReadWord(text, tesseract.TessResultIteratorConfidence(iterator, tesseract.RIL_WORD), box)
    }

    /** Gives the last of [words] the place of the hyphen [iterator] stands on, if it is its first one. */
    private fun noteHyphen(iterator: ResultIterator, words: MutableList<ReadWord>) {
        val word = words.lastOrNull()
        if (word == null || word.hyphenLeft != null) {
            return
        }

        val symbol = textAt(iterator, tesseract.RIL_SYMBOL)
        if (symbol != "-" && symbol != MAQAF) {
            return
        }

        val box = boxAt(iterator, tesseract.RIL_SYMBOL) ?: return
        words[words.lastIndex] = word.copy(hyphenLeft = box.left)
    }

    /** The trimmed text at [level] where [iterator] stands, or null when there is none. */
    private fun textAt(iterator: ResultIterator, level: Int): String? = textOf(tesseract.TessResultIteratorGetUTF8Text(iterator, level))

    /** The trimmed text Tesseract returned, which is freed here, or null when there is none. */
    private fun textOf(pointer: BytePointer?): String? {
        if (pointer == null || pointer.isNull) {
            return null
        }

        val text =
            try {
                pointer.string
            } finally {
                tesseract.TessDeleteText(pointer)
            }

        return text.trim().takeIf { it.isNotEmpty() }
    }

    private fun boxAt(iterator: ResultIterator, level: Int): WordBox? {
        val left = IntArray(1)
        val top = IntArray(1)
        val right = IntArray(1)
        val bottom = IntArray(1)
        val place = tesseract.TessResultIteratorGetPageIterator(iterator)
        if (!tesseract.TessPageIteratorBoundingBox(place, level, left, top, right, bottom)) {
            return null
        }

        return WordBox(left[0], top[0], right[0], bottom[0])
    }

    private companion object {
        const val RGB_BYTES_PER_PIXEL = 3
        const val PERCENT = 100f
        const val SOURCE_DPI = 300
        const val MAQAF = "\u05BE"
    }
}

/** The pixels as bytes R, G, B per pixel, row by row: the layout `TessBaseAPI.SetImage` takes with 3 bytes per pixel. */
internal fun PixelImage.toRgbBytes(): ByteArray {
    val bytes = ByteArray(pixels.size * 3)
    for (index in pixels.indices) {
        bytes[index * 3] = red(index).toByte()
        bytes[index * 3 + 1] = green(index).toByte()
        bytes[index * 3 + 2] = blue(index).toByte()
    }

    return bytes
}
