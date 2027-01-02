package com.glyphdraft.engine.speech.live

import com.glyphdraft.core.Language
import com.glyphdraft.core.LiveSpeech
import com.glyphdraft.core.LiveSpeechRecognizer
import com.glyphdraft.core.ModelProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.map
import com.glyphdraft.engine.models.FileModelCatalog
import com.glyphdraft.engine.models.SpeechManifest
import com.glyphdraft.engine.speech.SpeechModels
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers

/**
 * The [LiveSpeechRecognizer] over the installed speech models: the one that files are read with, and the smaller one,
 * where it is installed, when that is too slow. Needs the voice detector of [SpeechManifest.voiceDetector] too.
 */
class OnDeviceLiveRecognizer(
    private val catalog: FileModelCatalog,
    private val log: (String, Throwable?) -> Unit,
) : LiveSpeechRecognizer {
    private val speechModels = SpeechModels(catalog)

    override fun start(language: Language?, model: String?): LiveSpeech =
        LiveSession(
            chosen = language,
            models = modelsFor(model),
            openVoice = ::openVoice,
            dispatchers = LiveDispatchers(own = Dispatchers.Default.limitedParallelism(1), models = Dispatchers.Default),
            clock = TimeSource.Monotonic,
            log = log,
        )

    /** The one to begin with, then the one for a device that is too slow for it, when it is installed. */
    internal fun modelsFor(chosen: String?): List<LiveModel> {
        val active = speechModels.active(chosen)?.id ?: return emptyList()

        return listOf(active, SpeechManifest.BASE).distinct().filter { it in catalog.installedPackIds.value }.map(::liveModel)
    }

    /** Base is more exact with longer windows; small would take too long for each of them (docs/spikes/m14-live-text.md). */
    private fun liveModel(packId: String): LiveModel =
        LiveModel(packId, finishAfter = if (packId == SpeechManifest.BASE) 15.seconds else 10.seconds) {
            speechModels.open(packId).map { WhisperLiveReader(it.reader, it.network) }
        }

    internal fun openVoice(): Outcome<VoiceNetwork> {
        if (SpeechManifest.VOICE_DETECTOR !in catalog.installedPackIds.value) {
            return Outcome.Failure(ModelProblem.SpeechNotInstalled)
        }

        return OnnxVoiceNetwork.open(catalog.pathOf(SpeechManifest.voiceDetectorFile))
    }
}
