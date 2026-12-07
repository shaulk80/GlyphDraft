package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ImageInput
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState

/**
 * What a host with a camera draws. The shared UI owns the camera screen (what happens to a photo, and Back); the host
 * draws what needs the camera or the platform's image decoding.
 */
interface CameraHost {
    /**
     * The live preview with its shutter. It reports a photo through [onPhoto] and a camera that cannot be used through
     * [onFailed]. What it keeps with `rememberSaveable` is still there when the preview comes back after a retake.
     */
    @Composable
    fun Preview(onPhoto: (ImageInput) -> Unit, onFailed: (String) -> Unit)

    /** [photo], upright and uncropped, as large as [modifier] allows. */
    @Composable
    fun Photo(photo: ImageInput, modifier: Modifier)
}

internal const val REVIEW_QUESTION = "Is all the text there and sharp?"

private const val PREVIEW_KEY = "preview"

/** The camera screen: the preview of the host, then the photo it took with the choice to use or retake it. */
@Composable
internal fun CameraStep(state: AppState, controller: AppController, camera: CameraHost) {
    val savedPreview = rememberSaveableStateHolder()
    val shot = state.shot
    if (shot == null) {
        savedPreview.SaveableStateProvider(PREVIEW_KEY) {
            camera.Preview(controller::photoTaken, controller::cameraFailed)
        }
    } else {
        PhotoReview(shot, controller, camera)
    }
}

@Composable
private fun PhotoReview(photo: ImageInput, controller: AppController, camera: CameraHost) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        camera.Photo(photo, Modifier.weight(1f).fillMaxWidth())
        Text(REVIEW_QUESTION, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = controller::retakePhoto) { Text("Retake") }
            Button(onClick = controller::usePhoto) { Text("Use photo") }
        }
    }
}
