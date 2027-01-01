package com.glyphdraft.core

/** A picture could not be read, or there is nothing in it to read. A detail is what the system said, null when nothing. */
sealed interface ImageProblem : Problem {
    /** Not a kind of picture that the app reads on this device: [formats] are the ones that it does. */
    data class UnknownKind(val formats: List<String>) : ImageProblem

    /** The picture has more than [limit] megapixels. */
    data class TooManyPixels(val limit: Long) : ImageProblem

    data object TooLargeForMemory : ImageProblem

    data class Unreadable(val detail: String?) : ImageProblem

    /** The picture could not be made into what an online service is sent. */
    data class NotPrepared(val detail: String?) : ImageProblem

    data object NoText : ImageProblem
}

/** The sound of an audio file could not be read, or there is no speech in it. */
sealed interface AudioProblem : Problem {
    /** No audio file, or none that the app reads on this device: [formats] are the ones that it does. */
    data class UnknownKind(val name: String, val formats: List<String>) : AudioProblem

    /** An audio file of a [kind] that the app does not read on this device. */
    data class OtherKind(val name: String, val kind: String, val formats: List<String>) : AudioProblem

    data class Damaged(val name: String) : AudioProblem

    data class WavUnreadable(val name: String) : AudioProblem

    /** The sound in the WAV file is encoded in a way that cannot be converted. */
    data class WavEncoding(val name: String) : AudioProblem

    /** An MP3 file at [sampleRate] Hz, which is below [lowest], the least that is read on a computer. */
    data class Mp3RateTooLow(val name: String, val sampleRate: Int, val lowest: Int) : AudioProblem

    data class DecoderStopped(val name: String) : AudioProblem

    /** The decoder of the device gives samples of an [encoding] (its own number) that the app does not know. */
    data class SampleEncoding(val name: String, val encoding: Int) : AudioProblem

    /** The file says of its sound what cannot be true. */
    data class StrangeSound(val channels: Int, val sampleRate: Int) : AudioProblem

    /** Nobody speaks in the file. */
    data class NoSpeech(val name: String) : AudioProblem
}

/** An audio file could not be played. */
sealed interface PlaybackProblem : Problem {
    /** The system gives the sound to another app at this moment. */
    data object SoundTaken : PlaybackProblem

    /** Another app keeps the sound output of the computer. */
    data object OutputTaken : PlaybackProblem

    data object NoOutput : PlaybackProblem

    data class NotPlayable(val name: String) : PlaybackProblem
}

/** Nothing can be recorded, or a recording has stopped by itself. What was recorded before it stopped is kept. */
sealed interface RecordingProblem : Problem {
    data object NoMicrophone : RecordingProblem

    /** The privacy settings of Windows keep the microphone from apps. */
    data object MicrophoneBlocked : RecordingProblem

    data object MicrophoneTaken : RecordingProblem

    /** The disk has too little room to start a recording. */
    data object NoRoom : RecordingProblem

    /** No sound comes from the microphone. The recording goes on. */
    data object NoSound : RecordingProblem

    /** The microphone stopped answering while it recorded, for example because it was unplugged. */
    data object MicrophoneLost : RecordingProblem

    /** The disk became full while recording. */
    data object DiskFull : RecordingProblem

    /** The file of the recording could not be written any further. */
    data class NotWritten(val detail: String) : RecordingProblem
}
