package com.glyphdraft.engine.speech

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SpeechProgress
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Writes down a whole audio, window after window, so that its length does not matter: [SpeechSegmenter] cuts it,
 * [SkippedSpeechReader] reads each window with [reader] and [Transcript] joins them. The language is the hint, or else
 * what the first window with speech sounds like; it then stays for the whole audio. Cancellation is honoured between
 * windows and between written ids.
 */
internal class WhisperTranscriber(reader: WindowReader) {
    private val chunkReader = SkippedSpeechReader(reader)

    suspend fun transcribe(
        audio: AudioSamples,
        languageHint: Language?,
        onProgress: (SpeechProgress) -> Unit,
    ): Outcome<RecognitionResult> {
        val session = Session(languageHint, audio.duration, onProgress)
        val segmenter = SpeechSegmenter()
        onProgress(SpeechProgress(Duration.ZERO, audio.duration))

        while (true) {
            currentCoroutineContext().ensureActive()
            val piece =
                when (val next = audio.read()) {
                    is Outcome.Failure -> return next
                    is Outcome.Success -> next.value
                }
            val chunks = if (piece.isEmpty()) segmenter.finish() else segmenter.add(piece)

            for (chunk in chunks) {
                val failure = session.take(chunk)
                if (failure != null) {
                    return failure
                }
            }

            if (piece.isEmpty()) {
                return Outcome.Success(session.result(durationOf(segmenter.position)))
            }
        }
    }

    private fun durationOf(samples: Long): Duration = (samples.toDouble() / AudioSamples.SAMPLE_RATE).seconds

    /** What is known of one audio while it is read. */
    private inner class Session(
        private val hint: Language?,
        private val total: Duration?,
        private val onProgress: (SpeechProgress) -> Unit,
    ) {
        private val transcript = Transcript()
        private var language = hint

        /** Reads one window; null on success. */
        suspend fun take(chunk: SpeechChunk): Outcome.Failure? {
            currentCoroutineContext().ensureActive()
            val read =
                when (val outcome = chunkReader.read(chunk, language)) {
                    is Outcome.Failure -> return outcome
                    is Outcome.Success -> outcome.value
                }

            language = language ?: read.language
            transcript.add(read.text, chunk.afterPause)
            onProgress(SpeechProgress(durationOf(chunk.endSample), total))

            return null
        }

        /** The result after the whole audio of [length]. Without speech the text is empty (and the language a guess). */
        fun result(length: Duration): RecognitionResult {
            onProgress(SpeechProgress(length, length))

            return RecognitionResult(transcript.text, language ?: Language.English, detected = hint == null)
        }
    }
}
