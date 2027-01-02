package com.glyphdraft.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.glyphdraft.core.AudioPlayer
import com.glyphdraft.ui.phone.PhoneWorkspace
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.back_arrow
import com.glyphdraft.ui.resources.take_photo
import com.glyphdraft.ui.state.Activity
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppLayout
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.Screen
import com.glyphdraft.ui.state.Source
import com.glyphdraft.ui.studio.StudioView
import com.glyphdraft.ui.studio.StudioWindow
import kotlinx.coroutines.Dispatchers
import org.jetbrains.compose.resources.stringResource

/**
 * The whole UI, shared by the desktop and Android apps.
 * [onDarkThemeResolved] lets the platform match its system bars to the theme actually shown.
 * [camera] is the camera screen of a host that has a camera (pair it with `offersCamera` of the controller). [onExit]
 * closes the app from the menu of a computer, and [fileDrop] lets files be dropped on its window. [previews] decodes the
 * chosen image to show it and [player] plays the chosen audio; without them only the name of the file shows.
 */
@Composable
fun App(
    controller: AppController,
    version: String,
    onDarkThemeResolved: (Boolean) -> Unit = {},
    camera: CameraHost? = null,
    fileDrop: FileDropHost? = null,
    previews: PreviewDecoder? = null,
    player: AudioPlayer? = null,
    onExit: () -> Unit = {},
) {
    // Unconfined: a typed letter is in the state before the text field is drawn again. Delivered later, as by default, an
    // older text could overwrite letters that were typed in between.
    val state by controller.state.collectAsState(Dispatchers.Unconfined)
    val dark = isDarkTheme(state.settings.theme)
    SideEffect { onDarkThemeResolved(dark) }

    val preview = remember(previews) { PreviewState(previews) }
    val sound = remember(player) { SoundState(player) }
    // The microphone would hear what is played.
    val audible = state.session.source.takeIf { state.screen == Screen.Home && state.activity != Activity.Recording } as? Source.Audio
    LaunchedEffect(sound) { sound.follow() }
    LaunchedEffect(sound, audible?.input) { sound.show(audible?.input) }
    GlyphDraftTheme(dark) {
        AppLocale(state.settings.appLanguage) {
            Surface(modifier = Modifier.fillMaxSize()) {
                if (state.layout == AppLayout.Pc) {
                    StudioWindow(state, controller, version, remember(preview, sound) { StudioView(preview, sound) }, fileDrop, onExit)
                } else if (state.screen == Screen.Home) {
                    PhoneWorkspace(state, controller, preview, sound)
                } else {
                    PhonePage(state, controller, version, camera, previews)
                }
                InstallDialog(state, controller)
                RemoveDialog(state, controller)
                ReplaceDialog(state, controller)
                ConsentDialog(state, controller)
            }
        }
    }
}

/** What a phone opens over Home, with the way back to it: Settings and the camera. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhonePage(
    state: AppState,
    controller: AppController,
    version: String,
    camera: CameraHost?,
    previews: PreviewDecoder?,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.screen == Screen.Camera) Res.string.take_photo else titleOf(state.settingsPage))) },
                navigationIcon = {
                    TextButton(onClick = controller::back, enabled = !state.busy) { Text(stringResource(Res.string.back_arrow)) }
                },
            )
        },
    ) { padding ->
        if (state.screen == Screen.Camera) {
            // The preview fills the screen and does not scroll.
            Box(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
                if (camera != null) {
                    CameraStep(state, controller, camera, previews)
                }
            }
            return@Scaffold
        }

        // The on-screen keyboard shrinks the content, so a text field stays reachable above it.
        Box(Modifier.padding(padding).consumeWindowInsets(padding).imePadding()) {
            SettingsScreen(state, controller, version)
        }
    }
}
