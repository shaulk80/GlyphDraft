package com.glyphdraft.app

import android.content.Context
import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.glyphdraft.core.CameraProblem
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.Problem
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.camera_capture
import com.glyphdraft.ui.resources.camera_hint
import com.glyphdraft.ui.resources.camera_light
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutionException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.compose.resources.stringResource

private const val TAG = "GlyphDraft"
private const val PHOTO_NAME = "photo.jpg"
private val SHUTTER_SIZE = 48.dp

/**
 * The live preview, its aids and the shutter: a tap focuses on that spot, a pinch zooms, and a camera with a flash has
 * a light switch for dim rooms (the zoom and the light stay as they are over a retake). The photo is taken with CameraX `ImageCapture` into a memory stream: the JPEG
 * carries its EXIF orientation (`AndroidImageDecoder` applies it) and the app writes no file (CameraX itself goes through
 * a temporary one in the app's cache, decision 0043). The preview is fitted, not cropped, so the user sees all of what
 * the photo will hold.
 */
@Composable
internal fun CameraPreview(onPhoto: (ImageInput) -> Unit, onFailed: (Problem) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView =
        remember {
            PreviewView(context).apply {
                // COMPATIBLE draws on a TextureView, which stacks correctly under the Compose shutter.
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FIT_CENTER
            }
        }
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }
    val preview = remember { Preview.Builder().build() }
    var provider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var light by rememberSaveable { mutableStateOf(false) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }

    LaunchedEffect(lifecycleOwner) {
        when (val outcome = awaitCameraProvider(context)) {
            is Outcome.Failure -> {
                Log.e(TAG, outcome.message, outcome.cause)
                onFailed(outcome.problem)
            }
            is Outcome.Success -> {
                camera = bind(outcome.value, lifecycleOwner, preview, capture, previewView)
                if (camera != null) {
                    provider = outcome.value
                } else {
                    onFailed(CameraProblem.NoCamera)
                }
            }
        }
    }

    LaunchedEffect(camera, light) {
        camera?.takeIf { it.cameraInfo.hasFlashUnit() }?.cameraControl?.enableTorch(light)
    }

    LaunchedEffect(camera, zoom) {
        camera?.cameraControl?.setZoomRatio(zoom)
    }

    DisposableEffect(Unit) {
        onDispose { provider?.unbind(preview, capture) }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        // Covers the preview exactly, so a tap here is the same spot in it.
        Box(
            Modifier.fillMaxSize()
                .pointerInput(camera) {
                    detectTapGestures { spot -> camera?.let { focusOn(it, previewView, spot) } }
                }
                .pointerInput(camera) {
                    detectTransformGestures { _, _, factor, _ -> camera?.let { zoom = zoomedBy(it, zoom, factor) } }
                },
        )
        Column(
            // A solid strip: the fitted preview leaves black bars, on which the theme's text colour cannot be read.
            modifier =
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(Res.string.camera_hint),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (camera?.cameraInfo?.hasFlashUnit() == true) {
                    FilterChip(selected = light, onClick = { light = !light }, label = { Text(stringResource(Res.string.camera_light)) })
                }
                if (capturing) {
                    CircularProgressIndicator(Modifier.size(SHUTTER_SIZE))
                } else {
                    Button(
                        onClick = {
                            capturing = true
                            takePhoto(context, capture, previewView, onPhoto) { problem ->
                                capturing = false
                                onFailed(problem)
                            }
                        },
                        enabled = provider != null,
                    ) {
                        Text(stringResource(Res.string.camera_capture))
                    }
                }
            }
        }
    }
}

/** Focuses and meters on [spot] of the preview; CameraX goes back to its own focusing after a few seconds. */
private fun focusOn(camera: Camera, view: PreviewView, spot: Offset) {
    val point = view.meteringPointFactory.createPoint(spot.x, spot.y)
    camera.cameraControl.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
}

/** [zoom] times [factor], kept inside what the camera can do. */
private fun zoomedBy(camera: Camera, zoom: Float, factor: Float): Float {
    val range = camera.cameraInfo.zoomState.value
    if (range == null) {
        return zoom
    }

    return (zoom * factor).coerceIn(range.minZoomRatio, range.maxZoomRatio)
}

/** Binds the preview and the capture to the back camera, else the front one; null when that is not possible. */
private fun bind(
    provider: ProcessCameraProvider,
    lifecycleOwner: LifecycleOwner,
    preview: Preview,
    capture: ImageCapture,
    view: PreviewView,
): Camera? {
    val selector =
        listOf(CameraSelector.DEFAULT_BACK_CAMERA, CameraSelector.DEFAULT_FRONT_CAMERA).firstOrNull { provider.hasCamera(it) }
    if (selector == null) {
        return null
    }

    preview.surfaceProvider = view.surfaceProvider
    try {
        provider.unbindAll()
        return provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
    } catch (e: IllegalArgumentException) {
        Log.e(TAG, "The camera could not be bound", e)
        return null
    } catch (e: IllegalStateException) {
        Log.e(TAG, "The camera could not be bound", e)
        return null
    }
}

private fun takePhoto(
    context: Context,
    capture: ImageCapture,
    view: PreviewView,
    onPhoto: (ImageInput) -> Unit,
    onError: (Problem) -> Unit,
) {
    val display = view.display
    if (display != null) {
        capture.targetRotation = display.rotation
    }

    val stream = ByteArrayOutputStream()
    capture.takePicture(
        ImageCapture.OutputFileOptions.Builder(stream).build(),
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                onPhoto(ImageInput(PHOTO_NAME, stream.toByteArray()))
            }

            override fun onError(exception: ImageCaptureException) {
                Log.e(TAG, "The photo could not be taken (error ${exception.imageCaptureError})", exception)
                onError(CameraProblem.NoPhoto)
            }
        },
    )
}

private suspend fun awaitCameraProvider(context: Context): Outcome<ProcessCameraProvider> =
    suspendCancellableCoroutine { continuation ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener(
            {
                try {
                    continuation.resume(Outcome.Success(future.get()))
                } catch (e: ExecutionException) {
                    continuation.resume(Outcome.Failure(CameraProblem.NotStarted, e))
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }
