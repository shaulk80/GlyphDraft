package com.glyphdraft.engine

import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineModel
import com.glyphdraft.core.OnlineProvider
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineRecognition
import com.glyphdraft.core.OnlineRecognitionProvider
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.OnlineTranslationProvider
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.engine.keys.FileApiKeyStore
import com.glyphdraft.engine.keys.KeyProtection
import com.glyphdraft.engine.language.TextLanguageDetector
import com.glyphdraft.engine.log.FileLog
import com.glyphdraft.engine.ocr.ImageDecoder
import com.glyphdraft.engine.online.AnthropicOcrEngine
import com.glyphdraft.engine.online.AnthropicTranslator
import com.glyphdraft.engine.online.JpegEncoder
import com.glyphdraft.engine.online.OnlineReaderList
import com.glyphdraft.engine.online.OnlineRecognizerList
import com.glyphdraft.engine.online.OnlineTranslatorList
import com.glyphdraft.engine.online.geminiSpeechRecognizer
import com.glyphdraft.engine.online.openAiSpeechRecognizer
import com.glyphdraft.engine.speech.AudioDecoder
import java.nio.file.Path

/**
 * The online reading of the apps, put together once so the two composition roots do not repeat the wiring, like
 * [OnDeviceEngine]: an engine for every model of every reader of the provider list and the key store in
 * `<data>/keys.properties`. The platform gives the [decoder], the [encoder] and the [protection] of the keys; [wrap]
 * lets the app put something around each engine (its log). Nothing is read or sent here.
 */
fun onlineReading(
    dataDirectory: Path,
    decoder: ImageDecoder,
    encoder: JpegEncoder,
    protection: KeyProtection,
    log: FileLog,
    wrap: (OnlineReader, OnlineModel, OcrEngine) -> OcrEngine,
): OnlineReading {
    val keys = FileApiKeyStore(dataDirectory.resolve("keys.properties"), protection, log)
    val languageDetector = TextLanguageDetector()
    val reader = OnlineReaderList.Anthropic
    val anthropic =
        OnlineProvider(reader) { model ->
            wrap(reader, model, AnthropicOcrEngine(decoder, encoder, keys, languageDetector, model = model))
        }

    return OnlineReading(listOf(anthropic), keys)
}

/**
 * The online translation of the apps: an engine for every model of every translator of the provider list. It uses the
 * keys of the online reading, so one key serves both. Nothing is sent here; the app sends text only after the user's consent.
 */
fun onlineTranslation(reading: OnlineReading): OnlineTranslation =
    OnlineTranslation(
        listOf(OnlineTranslationProvider(OnlineTranslatorList.Anthropic) { model -> AnthropicTranslator(reading.keys, model = model) }),
    )

/**
 * The online speech recognition of the apps: an engine for every recognizer of the provider list. The keys are those of
 * the online reading; [wrap] lets the app put something around each engine (its log). Nothing is sent here; the app
 * sends audio only after the user's consent.
 */
fun onlineRecognition(
    reading: OnlineReading,
    audioDecoder: AudioDecoder,
    wrap: (OnlineRecognizer, SpeechRecognizer) -> SpeechRecognizer,
): OnlineRecognition {
    val engines =
        listOf(
            OnlineRecognizerList.OpenAi to openAiSpeechRecognizer(reading.keys, audioDecoder),
            OnlineRecognizerList.Gemini to geminiSpeechRecognizer(reading.keys, audioDecoder),
        )

    return OnlineRecognition(engines.map { (recognizer, engine) -> OnlineRecognitionProvider(recognizer, wrap(recognizer, engine)) })
}
