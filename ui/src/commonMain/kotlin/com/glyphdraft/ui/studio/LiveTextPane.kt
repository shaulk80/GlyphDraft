package com.glyphdraft.ui.studio

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeechState
import com.glyphdraft.core.RecordingProblem
import com.glyphdraft.core.speech
import com.glyphdraft.ui.AppIcons
import com.glyphdraft.ui.HintLine
import com.glyphdraft.ui.OptionDropdown
import com.glyphdraft.ui.OutlinedAction
import com.glyphdraft.ui.VerticalScrollIndicator
import com.glyphdraft.ui.asEntry
import com.glyphdraft.ui.nameOf
import com.glyphdraft.ui.resources.Res
import com.glyphdraft.ui.resources.draft
import com.glyphdraft.ui.resources.language_chosen
import com.glyphdraft.ui.resources.language_detected
import com.glyphdraft.ui.resources.live_behind
import com.glyphdraft.ui.resources.live_behind_tip
import com.glyphdraft.ui.resources.live_detecting
import com.glyphdraft.ui.resources.live_failed
import com.glyphdraft.ui.resources.live_newest
import com.glyphdraft.ui.resources.live_note
import com.glyphdraft.ui.resources.live_off
import com.glyphdraft.ui.resources.live_only_recording
import com.glyphdraft.ui.resources.live_smaller_model
import com.glyphdraft.ui.resources.live_waiting
import com.glyphdraft.ui.resources.recorded_here
import com.glyphdraft.ui.resources.spoken_other
import com.glyphdraft.ui.resources.spoken_question
import com.glyphdraft.ui.resources.text_title
import com.glyphdraft.ui.resources.yes
import com.glyphdraft.ui.state.AppController
import com.glyphdraft.ui.state.AppState
import com.glyphdraft.ui.state.StudioRecording
import com.glyphdraft.ui.state.languageToConfirm
import com.glyphdraft.ui.textOf
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Closer to the end than this, the text follows the newest words. */
private val AtEnd = 24.dp
private val LiveTextPadding = 12.dp
private val OtherLanguageWidth = 190.dp

/** The text that is written while the user speaks, to read only. The hints stand above it, for it is moving. */
@Composable
internal fun LiveTextPane(recording: StudioRecording, state: AppState, controller: AppController, modifier: Modifier) {
    val live = recording.live
    Pane(modifier) {
        PaneHead(
            stringResource(Res.string.text_title),
            tags = {
                if (live != null) {
                    Tag(languageTag(live, isChosen = state.language != null))
                    Tag(stringResource(Res.string.draft), TagTone.Good)
                }
            },
        ) { TextActions(state, controller) }
        state.languageToConfirm?.let { LanguageQuestion(it, state, controller) }
        liveHint(recording, state)?.let { HintLine(it) }
        LiveWords(recording, Modifier.weight(1f))
        SmallText(stringResource(if (live == null) Res.string.recorded_here else Res.string.live_note))
    }
}

@Composable
private fun languageTag(live: LiveSpeechState, isChosen: Boolean): String {
    val language = live.language ?: return stringResource(Res.string.live_detecting)
    return stringResource(if (isChosen) Res.string.language_chosen else Res.string.language_detected, nameOf(language))
}

/** A language that was detected from a few words is a guess, so the user is asked until they say which one it is. */
@Composable
private fun LanguageQuestion(detected: Language, state: AppState, controller: AppController) {
    HintLine(stringResource(Res.string.spoken_question, nameOf(detected))) {
        OutlinedAction(stringResource(Res.string.yes), { controller.selectLanguage(detected) })
        OptionDropdown<Language?>(
            selected = null,
            options = state.languages - detected,
            labelOf = { if (it == null) stringResource(Res.string.spoken_other) else nameOf(it).asEntry() },
            enabled = true,
            onSelected = controller::selectLanguage,
            modifier = Modifier.width(OtherLanguageWidth),
        )
    }
}

/** What is wrong with the sound or with the live text; null when all goes well. The recording goes on in any case. */
@Composable
private fun liveHint(recording: StudioRecording, state: AppState): String? {
    val sound = recording.sound
    val isSilent by remember(sound) { sound.map { it.isSilent }.distinctUntilChanged() }.collectAsState(sound.value.isSilent)
    val live = recording.live
    return when {
        isSilent -> textOf(RecordingProblem.NoSound)
        live == null -> null
        live.problem != null -> stringResource(Res.string.live_failed)
        live.isFarBehind -> behindHint(live, state)
        live.tookSmallerModel -> stringResource(Res.string.live_smaller_model)
        else -> null
    }
}

@Composable
private fun behindHint(live: LiveSpeechState, state: AppState): String {
    val behind = stringResource(Res.string.live_behind, live.delay.inWholeSeconds.toInt())
    val isSmallest = state.packs.speech().firstOrNull()?.id == live.model
    return if (isSmallest) behind else "$behind ${stringResource(Res.string.live_behind_tip)}"
}

@Composable
private fun LiveWords(recording: StudioRecording, modifier: Modifier) {
    val scroll = rememberScrollState()
    val follower = rememberFollower(scroll)
    val colors = MaterialTheme.colorScheme
    Surface(shape = AreaShape, color = colors.surfaceVariant, contentColor = colors.onSurface, modifier = modifier.fillMaxWidth()) {
        Box {
            Text(
                wordsOf(recording, soft = colors.onSurfaceVariant),
                // The first strong letter gives the direction, as in the text that is edited later.
                style = MaterialTheme.typography.bodyLarge.copy(textAlign = TextAlign.Start, textDirection = TextDirection.Content),
                modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(LiveTextPadding),
            )
            if (scroll.canScrollForward || scroll.canScrollBackward) {
                VerticalScrollIndicator(scroll, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
            }
            if (!follower.follows) {
                Surface(shape = AreaShape, color = colors.surface, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 6.dp)) {
                    OutlinedAction(stringResource(Res.string.live_newest), follower::goToEnd, icon = AppIcons.Down)
                }
            }
        }
    }
}

/** What may still change is in the [soft] colour; so is what stands here before the first word. */
@Composable
private fun wordsOf(recording: StudioRecording, soft: Color): AnnotatedString {
    val live = recording.live
    if (live == null || live.text.isEmpty()) {
        val waiting =
            when {
                live != null && live.problem == null -> Res.string.live_waiting
                recording.plan.write -> Res.string.live_off
                else -> Res.string.live_only_recording
            }
        val words = stringResource(waiting)
        return buildAnnotatedString { withStyle(SpanStyle(soft)) { append(words) } }
    }

    val settled = live.settledLength.coerceIn(0, live.text.length)
    return buildAnnotatedString {
        append(live.text.take(settled))
        withStyle(SpanStyle(soft)) { append(live.text.drop(settled)) }
    }
}

/** Keeps the end of a growing text in view, unless the user has scrolled away from it. */
private class Follower(private val onGoToEnd: () -> Unit) {
    var follows by mutableStateOf(true)

    fun goToEnd() {
        follows = true
        onGoToEnd()
    }
}

@Composable
private fun rememberFollower(scroll: ScrollState): Follower {
    val scope = rememberCoroutineScope()
    val follower = remember(scroll) { Follower { scope.launch { scroll.scrollTo(scroll.maxValue) } } }
    val atEnd = with(LocalDensity.current) { AtEnd.roundToPx() }
    // Only the place tells what the user wants: new words move the end, and not the place.
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.value }.collect {
            // Before the text is laid out its end is not known.
            val end = scroll.maxValue
            follower.follows = end == Int.MAX_VALUE || end - it <= atEnd
        }
    }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.maxValue }.collect { end ->
            if (follower.follows && end != Int.MAX_VALUE) {
                scroll.scrollTo(end)
            }
        }
    }
    return follower
}
