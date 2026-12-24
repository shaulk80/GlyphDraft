package com.glyphdraft.app

import android.content.ContentResolver
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.glyphdraft.core.AudioContent
import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.AudioPicker
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.ResultBridge
import com.glyphdraft.engine.speech.channelAudioContent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Opens the system document picker for audio. The file is not copied: the recognizer opens it through the content
 * resolver and reads it piece by piece, which the picker's permission allows while the app's process lives.
 */
class AndroidAudioPicker(
    private val contentResolver: ContentResolver,
    private val bridge: ResultBridge<String, Uri>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AudioPicker {
    override suspend fun pick(): Outcome<AudioInput?> =
        when (val chosen = bridge.request(AUDIO_MIME_TYPE)) {
            is Outcome.Failure -> chosen
            is Outcome.Success -> inputIfChosen(chosen.value)
        }

    private suspend fun inputIfChosen(uri: Uri?): Outcome<AudioInput?> {
        if (uri == null) {
            return Outcome.Success(null)
        }

        return withContext(dispatcher) { inputOf(uri) }
    }

    private fun inputOf(uri: Uri): Outcome<AudioInput?> =
        try {
            val details = contentResolver.detailsOf(uri, DEFAULT_NAME)
            Outcome.Success(AudioInput(details.name, details.size) { open(uri, details.name) })
        } catch (e: SecurityException) {
            failed(FileProblem.NotAllowed(name = null), e)
        }

    private fun open(uri: Uri, name: String): Outcome<AudioContent> =
        try {
            val descriptor = contentResolver.openFileDescriptor(uri, "r")
            if (descriptor == null) {
                Outcome.Failure(FileProblem.NotOpened(name))
            } else {
                // A provider that hands out a pipe instead of a file cannot be read by position: the first read says so.
                val stream = ParcelFileDescriptor.AutoCloseInputStream(descriptor)
                Outcome.Success(channelAudioContent(name, stream.channel, stream))
            }
        } catch (e: IOException) {
            failed(FileProblem.NotOpened(name), e)
        } catch (e: SecurityException) {
            failed(FileProblem.NotAllowed(name), e)
        }

    private fun failed(problem: FileProblem, cause: Exception): Outcome.Failure {
        Log.e(TAG, problem.toString(), cause)
        return Outcome.Failure(problem, cause)
    }

    private companion object {
        const val TAG = "GlyphDraft"
        const val AUDIO_MIME_TYPE = "audio/*"
        const val DEFAULT_NAME = "audio"
    }
}
