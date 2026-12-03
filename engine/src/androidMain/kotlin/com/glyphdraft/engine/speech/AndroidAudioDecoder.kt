package com.glyphdraft.engine.speech

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaDataSource
import android.media.MediaExtractor
import android.media.MediaFormat
import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import java.io.IOException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.microseconds

/**
 * [AudioDecoder] for Android: the platform's `MediaExtractor` and `MediaCodec`, which read WAV, MP3, M4A, Ogg and FLAC
 * without a library (decision 0032). What the device reads beyond those is not refused; the sound track of a video file
 * is read as well.
 */
class AndroidAudioDecoder : AudioDecoder {
    override fun open(audio: AudioInput): Outcome<AudioSamples> =
        audio.open().flatMap { content ->
            val data = ContentDataSource(content, audio.sizeBytes)
            val source = MediaPcmSource.open(audio.name, data)
            if (source is Outcome.Failure) {
                content.close()
            }

            source.map(::ResampledSamples)
        }
}

/** An [AudioContent] as `MediaExtractor` reads it. A failed read ends the data and is kept in [failure]. */
internal class ContentDataSource(private val content: AudioContent, private val sizeBytes: Long?) : MediaDataSource() {
    // Written by the thread the extractor reads on, read by the thread that decodes.
    @Volatile
    var failure: Outcome.Failure? = null
        private set

    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (size == 0) {
            return 0
        }

        return when (val read = content.read(position, buffer, offset, size)) {
            // AudioContent.END is the -1 that the extractor takes for the end.
            is Outcome.Success -> read.value
            is Outcome.Failure -> {
                failure = read
                AudioContent.END
            }
        }
    }

    override fun getSize(): Long = sizeBytes ?: -1L

    override fun close() {
        content.close()
    }
}

/** The first sound track of a file, decoded by `MediaCodec` one output buffer per [read]. */
internal class MediaPcmSource private constructor(
    private val name: String,
    private val data: ContentDataSource,
    private val extractor: MediaExtractor,
    private val codec: MediaCodec,
    inputFormat: MediaFormat,
) : PcmSource {
    private val info = MediaCodec.BufferInfo()
    private var outputFormat = inputFormat
    private var inputDone = false
    private var outputDone = false

    override val duration: Duration? =
        if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
            inputFormat.getLong(MediaFormat.KEY_DURATION).microseconds
        } else {
            null
        }

    override fun read(): Outcome<PcmBlock?> =
        try {
            val next = decodeBlock()
            // The extractor takes a read that failed for the end of the file: that must not pass as the end of the audio.
            data.failure ?: next
        } catch (e: IllegalStateException) {
            // MediaCodec.CodecException is one of these.
            damaged(name, e)
        } catch (e: IllegalArgumentException) {
            damaged(name, e)
        }

    override fun close() {
        codec.release()
        extractor.release()
        data.close()
    }

    private fun decodeBlock(): Outcome<PcmBlock?> {
        var idle = 0
        while (!outputDone && idle < IDLE_LIMIT) {
            feed()
            val index = codec.dequeueOutputBuffer(info, TIMEOUT_MICROSECONDS)
            if (index >= 0) {
                val block = take(index)
                if (block is Outcome.Failure || (block as Outcome.Success).value != null) {
                    return block
                }

                idle = 0
            } else if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                outputFormat = codec.outputFormat
            } else if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
                idle++
            }
        }

        if (!outputDone) {
            return Outcome.Failure("\"$name\" could not be decoded: the decoder of the device stopped answering.")
        }

        return Outcome.Success(null)
    }

    /** Hands the codec the next piece of the file, when it has room for one. */
    private fun feed() {
        if (inputDone) {
            return
        }

        val index = codec.dequeueInputBuffer(0)
        if (index < 0) {
            return
        }

        val buffer = codec.getInputBuffer(index) ?: return
        val size = extractor.readSampleData(buffer, 0)
        if (size < 0) {
            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            inputDone = true
            return
        }

        codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
        extractor.advance()
    }

    /** The sound in output buffer [index]; null when it holds none. */
    private fun take(index: Int): Outcome<PcmBlock?> {
        val bytes = ByteArray(info.size)
        val buffer = codec.getOutputBuffer(index)
        if (buffer != null && info.size > 0) {
            buffer.position(info.offset)
            buffer.get(bytes)
        }

        codec.releaseOutputBuffer(index, false)
        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
            outputDone = true
        }

        if (bytes.isEmpty()) {
            return Outcome.Success(null)
        }

        return convert(bytes)
    }

    private fun convert(bytes: ByteArray): Outcome<PcmBlock?> {
        val samples =
            when (val encoding = pcmEncoding()) {
                AudioFormat.ENCODING_PCM_16BIT -> pcm16ToFloats(bytes)
                AudioFormat.ENCODING_PCM_FLOAT -> pcmFloatToFloats(bytes)
                else -> return Outcome.Failure("\"$name\" decodes to a kind of sound this app cannot read ($encoding).")
            }

        return Outcome.Success(
            PcmBlock(
                samples,
                outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE),
                outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT),
            ),
        )
    }

    private fun pcmEncoding(): Int =
        if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            AudioFormat.ENCODING_PCM_16BIT
        }

    companion object {
        private const val TIMEOUT_MICROSECONDS = 10_000L

        /** Waits of [TIMEOUT_MICROSECONDS] without output before giving up: about ten seconds. */
        private const val IDLE_LIMIT = 1_000

        /** On failure the extractor and the codec are released; the caller closes [data]. */
        fun open(name: String, data: ContentDataSource): Outcome<PcmSource> {
            val extractor = MediaExtractor()
            val opened =
                try {
                    extractor.setDataSource(data)
                    openTrack(name, data, extractor)
                } catch (e: IOException) {
                    data.failure ?: unknownFormat(name, e)
                } catch (e: IllegalStateException) {
                    damaged(name, e)
                } catch (e: IllegalArgumentException) {
                    unknownFormat(name, e)
                }

            if (opened is Outcome.Failure) {
                extractor.release()
            }

            return opened
        }

        private fun openTrack(name: String, data: ContentDataSource, extractor: MediaExtractor): Outcome<PcmSource> {
            for (track in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(track)
                val type = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (!type.startsWith("audio/")) {
                    continue
                }

                extractor.selectTrack(track)
                val codec = MediaCodec.createDecoderByType(type)
                try {
                    codec.configure(format, null, null, 0)
                    codec.start()
                } catch (e: RuntimeException) {
                    codec.release()
                    return damaged(name, e)
                }

                return Outcome.Success(MediaPcmSource(name, data, extractor, codec, format))
            }

            return data.failure ?: unknownFormat(name, null)
        }

        private fun unknownFormat(name: String, cause: Throwable?): Outcome.Failure =
            Outcome.Failure(
                "\"$name\" is damaged or is not an audio file this device can read. " +
                    "This app reads WAV, MP3, M4A, Ogg and FLAC.",
                cause,
            )

        private fun damaged(name: String, cause: Throwable): Outcome.Failure =
            Outcome.Failure("\"$name\" could not be decoded; the file may be damaged.", cause)
    }
}
