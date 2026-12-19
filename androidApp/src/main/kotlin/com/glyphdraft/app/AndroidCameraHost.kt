package com.glyphdraft.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.CameraHost
import com.glyphdraft.ui.PreviewDecoder

/** The camera screen on Android: `CameraScreen` for the preview, and [previews] to show the photo that it took. */
class AndroidCameraHost(private val previews: PreviewDecoder) : CameraHost {
    @Composable
    override fun Preview(onPhoto: (ImageInput) -> Unit, onFailed: (String) -> Unit) {
        CameraScreen(onPhoto, onFailed)
    }

    @Composable
    override fun Photo(photo: ImageInput, modifier: Modifier) {
        val decoded by produceState<Outcome<ImageBitmap>?>(null, photo) { value = previews.decode(photo) }

        Box(modifier, contentAlignment = Alignment.Center) {
            when (val outcome = decoded) {
                null -> CircularProgressIndicator()
                is Outcome.Failure -> Text("The photo cannot be shown: ${outcome.message}")
                is Outcome.Success -> Image(outcome.value, contentDescription = "The photo", contentScale = ContentScale.Fit)
            }
        }
    }
}
