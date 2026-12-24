package com.glyphdraft.app

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.ResultBridge
import com.glyphdraft.core.detail
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Opens the system document picker for images and reads the chosen one into memory (off the main thread). */
class AndroidImagePicker(
    private val contentResolver: ContentResolver,
    private val bridge: ResultBridge<String, Uri>,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ImagePicker {
    override suspend fun pick(): Outcome<ImageInput?> =
        when (val chosen = bridge.request(IMAGE_MIME_TYPE)) {
            is Outcome.Failure -> chosen
            is Outcome.Success -> readIfChosen(chosen.value)
        }

    private suspend fun readIfChosen(uri: Uri?): Outcome<ImageInput?> {
        if (uri == null) {
            return Outcome.Success(null)
        }

        return withContext(dispatcher) { read(uri) }
    }

    private fun read(uri: Uri): Outcome<ImageInput?> {
        try {
            val details = contentResolver.detailsOf(uri, DEFAULT_NAME)
            val name = details.name
            val size = details.size
            if (size != null && size > ImageInput.MAX_BYTES) {
                return Outcome.Failure(FileProblem.TooLarge(name, size))
            }

            val stream = contentResolver.openInputStream(uri)
            if (stream == null) {
                return Outcome.Failure(FileProblem.NotOpened(name))
            }

            val bytes = stream.use { readLimited(it) }
            if (bytes == null) {
                return Outcome.Failure(FileProblem.TooLarge(name, ImageInput.MAX_BYTES + 1))
            }

            return Outcome.Success(ImageInput(name, bytes))
        } catch (e: IOException) {
            return failed(uri, e)
        } catch (e: SecurityException) {
            return failed(uri, e)
        }
    }

    private fun failed(uri: Uri, cause: Exception): Outcome.Failure {
        Log.e(TAG, "Cannot read image $uri", cause)
        return Outcome.Failure(FileProblem.Unreadable(name = null, cause.detail), cause)
    }

    /** Reads the whole stream, or returns null as soon as it is larger than the limit (the size may be unknown up front). */
    private fun readLimited(stream: InputStream): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) {
                return output.toByteArray()
            }

            output.write(buffer, 0, count)
            if (output.size() > ImageInput.MAX_BYTES) {
                return null
            }
        }
    }

    private companion object {
        const val TAG = "GlyphDraft"
        const val IMAGE_MIME_TYPE = "image/*"
        const val DEFAULT_NAME = "image"
        const val BUFFER_BYTES = 64 * 1024
    }
}
