package com.glyphdraft.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Problem
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.camera_retake
import com.glyphdraft.ui.resources.camera_review_question
import com.glyphdraft.ui.resources.camera_use_photo
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import org.jetbrains.compose.resources.stringResource

/**
 * What a host with a camera draws. The shared UI owns the camera screen (the photo that was taken, what happens to it, and
 * Back); the host draws what needs the camera.
 */
interface CameraHost {
    /**
     * The live preview with its shutter. It reports a photo through [onPhoto] and a camera that cannot be used through
     * [onFailed]. What it keeps with `rememberSaveable` is still there when the preview comes back after a retake.
     */
    @Composable
    fun Preview(onPhoto: (ImageInput) -> Unit, onFailed: (Problem) -> Unit)
}

private const val PREVIEW_KEY = "preview"

/** The camera screen: the preview of the host, then the photo it took with the choice to use or retake it. */
@Composable
internal fun CameraStep(state: AppState, controller: AppController, camera: CameraHost, previews: PreviewDecoder?) {
    val savedPreview = rememberSaveableStateHolder()
    val shot = state.shot
    if (shot == null) {
        savedPreview.SaveableStateProvider(PREVIEW_KEY) {
            camera.Preview(controller::photoTaken, controller::cameraFailed)
        }
    } else {
        PhotoReview(shot, controller, previews)
    }
}

@Composable
private fun PhotoReview(photo: ImageInput, controller: AppController, previews: PreviewDecoder?) {
    // A look of its own: the picture of the source stays as the user left it when the photo is not used.
    val preview = remember(previews, photo) { PreviewState(previews) }
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val whole = Modifier.weight(1f).fillMaxWidth()
        if (preview.canShow) {
            ImagePane(photo, preview, whole)
        } else {
            Text(photo.name, whole)
        }
        Text(stringResource(Res.string.camera_review_question), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedAction(stringResource(Res.string.camera_retake), controller::retakePhoto)
            MainButton(stringResource(Res.string.camera_use_photo), controller::usePhoto)
        }
    }
}
