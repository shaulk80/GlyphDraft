package com.glyphdraft.engine.recording

import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Recording
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.RecordingState
import com.glyphdraft.core.RunningRecording
import com.glyphdraft.core.SoundListener
import com.glyphdraft.core.map
import com.glyphdraft.engine.speech.AudioSamples
import com.glyphdraft.engine.speech.fileAudioInput
import com.glyphdraft.engine.speech.pcm16ToFloats
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val BYTES_PER_SECOND = AudioSamples.SAMPLE_RATE * Short.SIZE_BYTES

private fun durationOf(bytes: Int): Duration = (bytes.toDouble() / BYTES_PER_SECOND).seconds

/** One recording: a coroutine carries the sound from the [microphone] to the file until [stop], or until one of them fails. */
internal class MicrophoneRecording(
    private val microphone: OpenMicrophone,
    private val writer: WavFileWriter,
    private val file: RecordingFile,
    private val folder: RecordingFolder,
    private val listener: SoundListener?,
    private val dispatcher: CoroutineDispatcher,
    private val log: (String, Throwable?) -> Unit,
) : RunningRecording {
    private val mutableState = MutableStateFlow(RecordingState(microphone.name))
    private val buffer = ByteArray((BYTES_PER_SECOND * PIECE.inWholeMilliseconds / 1000).toInt())
    private val stopping = Mutex()
    private var result: Outcome<Recording>? = null
    private var heardAt = Duration.ZERO
    private var roomCheckedAt = Duration.ZERO

    override val state: StateFlow<RecordingState> = mutableState.asStateFlow()

    private val work = CoroutineScope(SupervisorJob() + dispatcher).launch { record() }

    override suspend fun stop(): Outcome<Recording> =
        // A recording that is half finished would be lost, so the one who asked cannot break this off.
        withContext(NonCancellable + dispatcher) {
            stopping.withLock { result ?: finish().also { result = it } }
        }

    private suspend fun record() {
        var ticksWithoutSound = 0
        while (state.value.end == null) {
            if (takePiece()) {
                ticksWithoutSound = 0
                continue
            }

            // Ticks, not time: after the computer has slept the microphone gets its seconds to come back.
            ticksWithoutSound += 1
            if (ticksWithoutSound >= LOST_AFTER / TICK) {
                end(RecordingProblem.MicrophoneLost)
            } else {
                delay(TICK)
            }
        }
        microphone.close()
    }

    /** Writes the next piece of sound. False when there is none yet. */
    private fun takePiece(): Boolean {
        val length = microphone.read(buffer)
        if (length == 0) {
            return false
        }

        when (val written = writer.write(buffer, length)) {
            is Outcome.Success -> {
                val samples = pcm16ToFloats(buffer, length)
                show(peakOf(samples))
                listener?.hear(samples)
                checkRoomNowAndThen()
            }
            is Outcome.Failure -> end(problemOf(written), written.cause)
        }

        return true
    }

    private fun show(peak: Float) {
        val duration = durationOf(writer.dataSize)
        if (peak >= LEAST_PEAK) {
            heardAt = duration
        }
        mutableState.update {
            it.copy(duration = duration, loudness = loudnessOf(peak), isSilent = duration - heardAt >= SILENT_AFTER)
        }
    }

    private fun checkRoomNowAndThen() {
        val now = state.value.duration
        if (now - roomCheckedAt < ROOM_CHECK_EVERY) {
            return
        }

        roomCheckedAt = now
        val room = folder.checkRoom()
        if (room is Outcome.Failure) {
            end(problemOf(room), room.cause)
        }
    }

    /** A disk that is full shows as an error without a name of its own, so the room that is left tells. */
    private fun problemOf(failure: Outcome.Failure): RecordingProblem {
        val problem = failure.problem
        val room = folder.checkRoom()
        return when {
            room is Outcome.Failure && room.problem == RecordingProblem.NoRoom -> RecordingProblem.DiskFull
            problem is RecordingProblem -> problem
            else -> RecordingProblem.NotWritten(failure.message)
        }
    }

    private fun end(problem: RecordingProblem, cause: Throwable? = null) {
        log("the recording has stopped: $problem", cause)
        mutableState.update { it.copy(loudness = 0f, isSilent = false, end = problem) }
    }

    private suspend fun finish(): Outcome<Recording> {
        work.cancelAndJoin()
        // What the microphone still holds was said before the user pressed Stop.
        while (state.value.end == null && takePiece()) {
            continue
        }
        microphone.close()

        val finished = writer.finish()
        if (finished is Outcome.Failure) {
            log("cannot finish the recording: ${finished.message}", finished.cause)
        }

        return finished.map { Recording(fileAudioInput(file.path.toFile()), durationOf(writer.dataSize), ::delete) }
    }

    private suspend fun delete(): Outcome<Unit> {
        val deleted = withContext(dispatcher) { file.delete() }
        if (deleted is Outcome.Failure) {
            log("cannot delete the recording: ${deleted.message}", deleted.cause)
        }

        return deleted
    }

    internal companion object {
        /** How much is written at once, and so how often the time and the loudness change. */
        val PIECE = 100.milliseconds
        val TICK = 50.milliseconds
        val LOST_AFTER = 3.seconds
        val SILENT_AFTER = 5.seconds
        val ROOM_CHECK_EVERY = 5.seconds

        /** -60 dB. A muted microphone gives zeros; one that works hears more than this in a quiet room. */
        const val LEAST_PEAK = 0.001f
    }
}
