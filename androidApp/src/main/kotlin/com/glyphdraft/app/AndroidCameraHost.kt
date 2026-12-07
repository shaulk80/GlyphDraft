package com.glyphdraft.app

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.CameraHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "GlyphDraft"

/** The camera screen on Android: `CameraScreen` for the preview, and [decode] to show the photo that it took. */
class AndroidCameraHost(private val decode: (ByteArray) -> Outcome<Bitmap>) : CameraHost {
    @Composable
    override fun Preview(onPhoto: (ImageInput) -> Unit, onFailed: (String) -> Unit) {
        CameraScreen(onPhoto, onFailed)
    }

    @Composable
    override fun Photo(photo: ImageInput, modifier: Modifier) {
        val decoded by produceState<Outcome<Bitmap>?>(null, photo) {
            value = withContext(Dispatchers.Default) { decode(photo.bytes) }
            (value as? Outcome.Failure)?.let { Log.e(TAG, it.message, it.cause) }
        }

        Box(modifier, contentAlignment = Alignment.Center) {
            when (val outcome = decoded) {
                null -> CircularProgressIndicator()
                is Outcome.Failure -> Text("The photo cannot be shown: ${outcome.message}")
                is Outcome.Success ->
                    Image(outcome.value.asImageBitmap(), contentDescription = "The photo", contentScale = ContentScale.Fit)
            }
        }
    }
}
