package com.glyphdraft.engine.online

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.SpeechRecognizer
import com.glyphdraft.engine.speech.AudioDecoder
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.SpeechPiece
import com.glyphdraft.engine.speech.SpeechPieces
import com.glyphdraft.engine.speech.Transcript
import com.glyphdraft.engine.speech.wavOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * A [SpeechRecognizer] that hears with an online [service] (decision 0050). What is sent is the sound the app decodes,
 * not the user's file, so no tags leave the device: pieces of 60 s at most ([SpeechPieces]), levelled, one after another.
 * The first failure ends the work, because a text with a part missing is worse than a message.
 *
 * The language is the hint; without one it is the one the service named for most of the text, or else what [languages]
 * reads in the text. Whether the user agreed to send audio is decided by the caller.
 */
internal class OnlineSpeechRecognizer(
    private val audioDecoder: AudioDecoder,
    private val languages: LanguageDetector,
    private val service: SpeechService,
) : SpeechRecognizer {
    /** [model] is a speech pack of the device, which means nothing to a service. */
    override suspend fun recognize(
        audio: AudioInput,
        languageHint: Language?,
        model: String?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> =
        withContext(Dispatchers.Default) {
            // The key first: nothing is decoded for a call that cannot be made.
            when (val connected = service.connect()) {
                is Outcome.Failure -> connected
                is Outcome.Success ->
                    when (val opened = audioDecoder.open(audio)) {
                        is Outcome.Failure -> opened
                        is Outcome.Success -> opened.value.use { Session(connected.value, languageHint, it, onProgress).run() }
                    }
            }
        }

    /** One recording while it is heard. */
    private inner class Session(
        private val writer: PieceWriter,
        private val hint: Language?,
        private val audio: AudioSamples,
        private val onProgress: (SpeechProgress) -> Unit,
    ) {
        private val pieces = SpeechPieces()
        private val transcript = Transcript()

        /** The characters written in each language that the service named. */
        private val heard = LinkedHashMap<Language, Int>()
        private var done = Duration.ZERO

        suspend fun run(): Outcome<RecognitionResult> {
            onProgress(SpeechProgress(Duration.ZERO, audio.duration))
            while (true) {
                currentCoroutineContext().ensureActive()
                val samples =
                    when (val next = audio.read()) {
                        is Outcome.Failure -> return next
                        is Outcome.Success -> next.value
                    }
                val ready = if (samples.isEmpty()) pieces.finish() else pieces.add(samples)

                for (piece in ready) {
                    val failure = take(piece)
                    if (failure != null) {
                        return failure
                    }
                }

                if (samples.isEmpty()) {
                    return Outcome.Success(result())
                }
            }
        }

        /** Sends one piece; null on success. */
        private suspend fun take(piece: SpeechPiece): Outcome.Failure? {
            currentCoroutineContext().ensureActive()
            if (piece.audible) {
                val answer =
                    when (val outcome = writer.write(wavOf(piece.samples, AudioSamples.SAMPLE_RATE), hint)) {
                        is Outcome.Failure -> return Outcome.Failure(whereItStopped(outcome.message), outcome.cause)
                        is Outcome.Success -> outcome.value
                    }
                add(answer)
            }

            done = durationOf(piece.endSample)
            onProgress(SpeechProgress(done, audio.duration))

            return null
        }

        private fun add(piece: HeardPiece) {
            val text = piece.text.trim()
            transcript.add(text, afterPause = false)
            if (piece.language != null && text.isNotEmpty()) {
                heard[piece.language] = (heard[piece.language] ?: 0) + text.length
            }
        }

        /** A long recording that fails midway has cost something already, so the message says how far it got. */
        private fun whereItStopped(message: String): String {
            if (done == Duration.ZERO) {
                return message
            }

            val minutes = done.inWholeMinutes
            val seconds = done.inWholeSeconds % SECONDS_PER_MINUTE

            return "$message (stopped after $minutes:${seconds.toString().padStart(2, '0')} of the audio)"
        }

        /** The result after the whole audio. Without speech the text is empty (and the language a guess). */
        private suspend fun result(): RecognitionResult {
            val length = durationOf(pieces.position)
            onProgress(SpeechProgress(length, length))
            val text = transcript.text

            return RecognitionResult(text, hint ?: languageOf(text), detected = hint == null)
        }

        private suspend fun languageOf(text: String): Language =
            heard.maxByOrNull { it.value }?.key
                ?: languages.detect(text, Language.Supported.toSet())?.language
                ?: Language.English
    }

    private fun durationOf(samples: Long): Duration = (samples.toDouble() / AudioSamples.SAMPLE_RATE).seconds

    private companion object {
        const val SECONDS_PER_MINUTE = 60
    }
}
