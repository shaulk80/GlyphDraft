package com.glyphdraft.engine.speech

import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioProblem
import com.glyphdraft.core.Outcome

/** What the first bytes of a file say it is. [format] is what the user is told it is; null when it has no name. */
internal enum class AudioFileKind(val format: String?) {
    Wav("WAV"),
    Mp3("MP3"),
    M4a("M4A/MP4"),
    Aac("AAC"),
    Ogg("Ogg"),
    Flac("FLAC"),
    Unknown(null),
    ;

    companion object {
        private const val HEAD_BYTES = 12

        /** [Wav] or [Mp3], which this app reads on a computer; a failure that names the two for any other file. */
        fun readable(name: String, content: AudioContent): Outcome<AudioFileKind> {
            val head =
                when (val read = headOf(content)) {
                    is Outcome.Failure -> return read
                    is Outcome.Success -> read.value
                }
            val kind = of(head, name)
            return if (kind == Wav || kind == Mp3) Outcome.Success(kind) else refuse(name, kind)
        }

        /** [head] is the start of the file; [name] decides only for an MP3 with something unknown before its sound. */
        fun of(head: ByteArray, name: String): AudioFileKind =
            when {
                has(head, 0, "RIFF") && has(head, 8, "WAVE") -> Wav
                has(head, 0, "ID3") -> Mp3
                has(head, 0, "fLaC") -> Flac
                has(head, 0, "OggS") -> Ogg
                has(head, 4, "ftyp") -> M4a
                isAacFrame(head) -> Aac
                Mp3Header.parse(head, 0) != null -> Mp3
                name.endsWith(".mp3", ignoreCase = true) -> Mp3
                else -> Unknown
            }

        /** The first bytes of the file, as many as there are up to [HEAD_BYTES]. */
        private fun headOf(content: AudioContent): Outcome<ByteArray> {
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
            val readable = listOfNotNull(Wav.format, Mp3.format)
            val format = kind.format

            return Outcome.Failure(
                if (format == null) AudioProblem.UnknownKind(name, readable) else AudioProblem.OtherKind(name, format, readable),
            )
        }

        private fun has(head: ByteArray, at: Int, text: String): Boolean =
            head.size >= at + text.length && text.indices.all { head[at + it] == text[it].code.toByte() }

        /** An AAC stream without a container (ADTS): the sync bits of MPEG audio with the layer bits at zero. */
        private fun isAacFrame(head: ByteArray): Boolean =
            head.size >= 2 && head[0] == 0xFF.toByte() && (head[1].toInt() and 0xF6) == 0xF0
    }
}
