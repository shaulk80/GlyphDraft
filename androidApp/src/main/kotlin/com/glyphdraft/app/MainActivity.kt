package com.glyphdraft.app

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import com.glyphdraft.core.FileProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.ui.App

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    // Must be registered before the activity is started; the results go to the view model bridges.
    // OpenDocument, not GetContent: it opens the system file browser, which keeps the last folder and sort order (like the
    // save dialog); GetContent opens the "Open from" chooser, which always starts at Recent (hand test, finding 1).
    private val openDocument =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? -> viewModel.openBridge.deliver(uri) }
    private val createDocument =
        registerForActivityResult(ActivityResultContracts.CreateDocument(TEXT_MIME_TYPE)) { uri: Uri? -> viewModel.saveBridge.deliver(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Newer versions do this by themselves. On older ones the app would not be told that the keyboard is open.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        viewModel.openBridge.launcher = { mimeType -> launchSafely(FileProblem.NoAppToOpen) { openDocument.launch(arrayOf(mimeType)) } }
        viewModel.saveBridge.launcher = { name -> launchSafely(FileProblem.NoAppToSave) { createDocument.launch(name) } }
        setContent {
            val controller = viewModel.controller
            val state by controller.state.collectAsState()
            // The system Back key cancels a running recognition or goes one screen back; on Home it leaves the app.
            BackHandler(enabled = state.handlesBack, onBack = controller::handleBack)
            App(
                controller,
                BuildConfig.VERSION_NAME,
                onDarkThemeResolved = ::matchStatusBarToTheme,
                camera = viewModel.camera,
                previews = viewModel.previews,
                player = viewModel.player,
            )
        }
    }

    /** Without the app on the screen there is no button to stop the sound. A turn of the phone stops the activity too. */
    override fun onStop() {
        if (!isChangingConfigurations) {
            viewModel.player.pause()
        }
        super.onStop()
    }

    override fun onDestroy() {
        viewModel.openBridge.launcher = null
        viewModel.saveBridge.launcher = null
        super.onDestroy()
    }

    private fun launchSafely(problem: FileProblem, launch: () -> Unit): Outcome<Unit> {
        try {
            launch()
            return Outcome.Success(Unit)
        } catch (e: ActivityNotFoundException) {
            Log.e(TAG, problem.toString(), e)
            return Outcome.Failure(problem, e)
        }
    }

    /** Edge-to-edge draws under the status bar: dark icons on a light theme, light icons on a dark one. */
    private fun matchStatusBarToTheme(dark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !dark
    }

    private companion object {
        const val TAG = "GlyphDraft"
        const val TEXT_MIME_TYPE = "text/plain"
    }
}
