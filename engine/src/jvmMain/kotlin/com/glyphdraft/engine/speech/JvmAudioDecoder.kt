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
        AudioFileKind.readable(audio.name, content).flatMap { kind ->
            if (kind == AudioFileKind.Mp3) Mp3PcmSource.open(audio, content) else WavPcmSource.open(audio.name, content)
        }
}
