package com.glyphdraft.engine.online

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.language.languageOf
import com.glyphdraft.engine.layout.UnplacedLayout
import com.glyphdraft.engine.ocr.ImageDecoder
import com.glyphdraft.engine.ocr.ImageOps
import com.glyphdraft.engine.ocr.OnDeviceOcrEngine
import com.glyphdraft.engine.ocr.PixelImage
import com.glyphdraft.engine.ocr.decode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * An [OcrEngine] that reads with an online [service] (decision 0024). The image goes as pixels only, upright, at most
 * [LONG_SIDE] pixels on the longer side and without metadata. The answer is the text with its lines but without their
 * places, so [RecognitionResult.runningText] is judged from the characters ([UnplacedLayout]) and the language is told
 * from the text. A picture of nearly one colour is not sent (decision 0053).
 */
internal class OnlineOcrEngine(
    private val decoder: ImageDecoder,
    private val encoder: JpegEncoder,
    private val languageDetector: LanguageDetector,
    private val service: ReadingService,
) : OcrEngine {
    /** With [correct], the one request asks for both texts (decision 0026). */
    override suspend fun recognize(image: ImageInput, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> =
        withContext(Dispatchers.Default) {
            when (val answer = service.ask(ReadingPrompts.prompt(correct)) { prepared(image) }) {
                is Outcome.Failure -> answer
                is Outcome.Success -> read(answer.value, languageHint, correct)
            }
        }

    private fun prepared(image: ImageInput): Outcome<ByteArray> =
        decoder.decode(image).flatMap { page -> encoded(ImageOps.shrink(page, LONG_SIDE)) }

    /** A model may make up a page of text for a picture that holds nothing (decision 0053). */
    private fun encoded(page: PixelImage): Outcome<ByteArray> {
        if (ImageOps.colourSpread(page) <= ONE_COLOUR_SPREAD) {
            return Outcome.Failure(OnDeviceOcrEngine.NO_TEXT)
        }

        return encoder.encode(page)
    }

    /** Only an answer with a text as written is a reading. */
    private suspend fun read(answer: ModelAnswer, languageHint: Language?, correct: Boolean): Outcome<RecognitionResult> {
        val transcript = ReadingPrompts.transcriptOf(answer.text, correct, service.vendor)
        if (transcript.written.isEmpty()) {
            return Outcome.Failure(OnDeviceOcrEngine.NO_TEXT)
        }

        return Outcome.Success(resultOf(transcript, answer.modelName, languageHint))
    }

    private suspend fun resultOf(transcript: PageTranscript, modelName: String, languageHint: Language?): RecognitionResult {
        val written = transcript.written
        val language = languageHint ?: languageDetector.languageOf(written, Language.Supported, otherwise = Language.English)
        val page = UnplacedLayout.compose(written)

        return RecognitionResult(
            page.text,
            language,
            detected = languageHint == null,
            runningText = page.runningText,
            corrected = transcript.corrected?.map(UnplacedLayout::compose),
            onlineModel = modelName,
        )
    }

    companion object {
        /** The size of the handwriting fixtures, which the accuracy figures are about. */
        const val LONG_SIDE = 2048

        /** The largest [ImageOps.colourSpread] of a picture that counts as one colour; the faintest fixture has many times it. */
        const val ONE_COLOUR_SPREAD = 16
    }
}
