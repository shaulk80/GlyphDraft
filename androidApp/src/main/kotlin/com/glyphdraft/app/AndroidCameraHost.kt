package com.glyphdraft.app

import androidx.compose.runtime.Composable
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Problem
import com.glyphdraft.ui.CameraHost

/** The camera of the camera screen on Android: `CameraScreen` for its preview. */
class AndroidCameraHost : CameraHost {
    @Composable
    override fun Preview(onPhoto: (ImageInput) -> Unit, onFailed: (Problem) -> Unit) {
        CameraScreen(onPhoto, onFailed)
    }
}
