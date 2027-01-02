package com.glyphdraft.engine.recording

import com.glyphdraft.core.AudioRecorder
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.RunningRecording
import com.glyphdraft.core.SoundListener
import com.glyphdraft.core.flatMap
import com.glyphdraft.core.map
import com.glyphdraft.engine.speech.AudioSamples
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Records from a [SoundInput] into the [folder] of temporary recordings, at the rate the speech models take. */
class MicrophoneRecorder(
    private val input: SoundInput,
    private val folder: RecordingFolder,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val log: (String, Throwable?) -> Unit,
) : AudioRecorder {
    override suspend fun check(): Outcome<Unit> =
        withContext(dispatcher) {
            logged(ready())
        }

    override suspend fun start(name: String, listener: SoundListener?): Outcome<RunningRecording> =
        withContext(dispatcher) {
            logged(ready().flatMap { folder.create(name) }.flatMap { startIn(it, listener) })
        }

    private fun ready(): Outcome<Unit> = input.check().flatMap { folder.checkRoom() }

    private fun startIn(file: RecordingFile, listener: SoundListener?): Outcome<RunningRecording> {
        // The microphone comes last: from then on the user may speak.
        val started =
            WavFileWriter.open(file.path, AudioSamples.SAMPLE_RATE).flatMap { writer ->
                val microphone = input.open(AudioSamples.SAMPLE_RATE)
                if (microphone is Outcome.Failure) {
                    writer.close()
                }

                microphone.map { MicrophoneRecording(it, writer, file, folder, listener, dispatcher, log) }
            }
        if (started is Outcome.Failure) {
            logged(file.delete())
        }

        return started
    }

    private fun <T> logged(outcome: Outcome<T>): Outcome<T> {
        if (outcome is Outcome.Failure) {
            log("recording: ${outcome.message}", outcome.cause)
        }

        return outcome
    }
}
