package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Language
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.speech.SkippedSpeechReader
import com.glyphdraft.engine.speech.SpeechChunk
import com.glyphdraft.engine.speech.WindowReader
import com.glyphdraft.engine.speech.WindowText
import kotlin.time.Duration

/** Reads the windows of live speech with one model. */
internal interface LiveReader : AutoCloseable {
    /** What is said in the [chunk]; with [isWholePhrase] it is read again when too little comes of it. */
    suspend fun read(chunk: SpeechChunk, language: Language?, isWholePhrase: Boolean): Outcome<WindowText>
}

/**
 * A model that live speech can be read with: the speech pack [id], the length [finishAfter] from which on a window is
 * finished at a pause, and how it is opened, which blocks.
 */
internal class LiveModel(val id: String, val finishAfter: Duration, val open: () -> Outcome<LiveReader>)

/** [LiveReader] over Whisper, as files are read. [network] closes with it. */
internal class WhisperLiveReader(private val reader: WindowReader, private val network: AutoCloseable) : LiveReader {
    private val careful = SkippedSpeechReader(reader)

    override suspend fun read(chunk: SpeechChunk, language: Language?, isWholePhrase: Boolean): Outcome<WindowText> {
        if (isWholePhrase) {
            return careful.read(chunk, language)
        }

        return reader.read(chunk.samples, language).map { it.first() }
    }

    override fun close() {
        network.close()
    }
}
