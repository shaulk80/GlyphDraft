package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map

/**
 * [AudioDecoder] for Windows and Linux: WAV through `javax.sound`, MP3 through `javamp3` (decision 0032). The format is
 * told by the first bytes of the file, not by its name.
 */
class JvmAudioDecoder : AudioDecoder {
    override fun open(audio: AudioInput): Outcome<AudioSamples> =
        audio.open().flatMap { content ->
            val source = openSource(audio, content)
            if (source is Outcome.Failure) {
                content.close()
            }

            source.map(::ResampledSamples)
        }

    private fun openSource(audio: AudioInput, content: AudioContent): Outcome<PcmSource> =
        head(content).flatMap { head ->
            when (val kind = AudioFileKind.of(head, audio.name)) {
                AudioFileKind.Wav -> WavPcmSource.open(audio.name, content)
                AudioFileKind.Mp3 -> Mp3PcmSource.open(audio, content)
                else -> refuse(audio.name, kind)
            }
        }

    /** The first bytes of the file, as many as there are up to [HEAD_BYTES]. */
    private fun head(content: AudioContent): Outcome<ByteArray> {
        val head = ByteArray(HEAD_BYTES)
        var filled = 0
        while (filled < HEAD_BYTES) {
            when (val read = content.read(filled.toLong(), head, filled, HEAD_BYTES - filled)) {
                is Outcome.Failure -> return read
                is Outcome.Success -> {
                    if (read.value == AudioContent.END) {
                        break
                    }

                    filled += read.value
                }
            }
        }

        return Outcome.Success(head.copyOf(filled))
    }

    private fun refuse(name: String, kind: AudioFileKind): Outcome.Failure {
        val what =
            if (kind.description == null) {
                "\"$name\" is not an audio file this app can read."
            } else {
                "\"$name\" is ${kind.description}, which this app cannot read on a computer."
            }

        return Outcome.Failure("$what It reads WAV and MP3: convert the file to one of them first.")
    }

    private companion object {
        const val HEAD_BYTES = 12
    }
}
