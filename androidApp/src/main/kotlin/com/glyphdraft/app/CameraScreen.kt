package com.glyphdraft.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.Problem
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.camera_allow
import com.glyphdraft.ui.resources.camera_app_settings
import com.glyphdraft.ui.resources.camera_no_access
import com.glyphdraft.ui.resources.camera_turned_off
import com.glyphdraft.ui.resources.camera_why
import org.jetbrains.compose.resources.stringResource

private const val TAG = "GlyphDraft"

/**
 * The camera screen: asks for the camera permission, then shows the live preview with a shutter (`CameraPreview`).
 * A photo goes to [onPhoto] as a JPEG in memory (the UI then asks to use or retake it); a camera that cannot be used
 * goes to [onFailed] (the UI closes the screen and tells the user). Back is handled by the UI, not here.
 *
 * The permission flow: ask once on opening; after a first "no" explain and offer to ask again; after a final "no"
 * (Android shows no dialog any more) send the user to the app settings, and pick the grant up when they return. When it
 * cannot be told which of the two it is (see [accessAfterDenial]), offer both.
 */
@Composable
fun CameraScreen(onPhoto: (ImageInput) -> Unit, onFailed: (Problem) -> Unit) {
    val context = LocalContext.current
    var access by rememberSaveable { mutableStateOf(if (hasCameraPermission(context)) CameraAccess.Granted else CameraAccess.Asking) }
    var explainedBefore by rememberSaveable { mutableStateOf(false) }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            access = if (granted) CameraAccess.Granted else accessAfterDenial(explainedBefore, shouldExplain(context))
        }
    val ask = {
        explainedBefore = shouldExplain(context)
        request.launch(Manifest.permission.CAMERA)
    }

    LaunchedEffect(Unit) {
        if (access == CameraAccess.Asking) {
            ask()
        }
    }

    // The user may have granted the permission in the app settings and come back.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME && access != CameraAccess.Granted && hasCameraPermission(context)) {
                    access = CameraAccess.Granted
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    when (access) {
        CameraAccess.Granted -> CameraPreview(onPhoto, onFailed)
        CameraAccess.Asking -> Unit
        CameraAccess.Rationale ->
            PermissionPrompt(stringResource(Res.string.camera_why)) {
                AllowCameraButton(ask)
            }
        CameraAccess.Blocked ->
            PermissionPrompt(stringResource(Res.string.camera_turned_off)) {
                AppSettingsButton(context)
            }
        CameraAccess.Unclear ->
            PermissionPrompt(stringResource(Res.string.camera_no_access)) {
                AllowCameraButton(ask)
                AppSettingsButton(context)
            }
    }
}

@Composable
private fun PermissionPrompt(text: String, buttons: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        buttons()
    }
}

@Composable
private fun AllowCameraButton(onClick: () -> Unit) {
    Button(onClick = onClick) {
        Text(stringResource(Res.string.camera_allow))
    }
}

@Composable
private fun AppSettingsButton(context: Context) {
    Button(onClick = { openAppSettings(context) }) {
        Text(stringResource(Res.string.camera_app_settings))
    }
}

private fun hasCameraPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private fun shouldExplain(context: Context): Boolean {
    val activity = context.findActivity()
    if (activity == null) {
        return false
    }

    return activity.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    try {
        context.startActivity(intent)
    } catch (e: android.content.ActivityNotFoundException) {
        Log.e(TAG, "No app can open the app settings", e)
    }
}

internal fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) {
            return current
        }

        current = current.baseContext
    }

    return null
}
