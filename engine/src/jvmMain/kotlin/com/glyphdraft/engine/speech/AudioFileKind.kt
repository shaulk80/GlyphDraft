package com.glyphdraft.engine.speech

/** What the first bytes of a file say it is. [description] names a format in a message; null when it has no name. */
internal enum class AudioFileKind(val description: String?) {
    Wav("a WAV file"),
    Mp3("an MP3 file"),
    M4a("an M4A or MP4 file"),
    Aac("an AAC file"),
    Ogg("an Ogg file"),
    Flac("a FLAC file"),
    Unknown(null),
    ;

    companion object {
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

        private fun has(head: ByteArray, at: Int, text: String): Boolean =
            head.size >= at + text.length && text.indices.all { head[at + it] == text[it].code.toByte() }

        /** An AAC stream without a container (ADTS): the sync bits of MPEG audio with the layer bits at zero. */
        private fun isAacFrame(head: ByteArray): Boolean =
            head.size >= 2 && head[0] == 0xFF.toByte() && (head[1].toInt() and 0xF6) == 0xF0
    }
}
