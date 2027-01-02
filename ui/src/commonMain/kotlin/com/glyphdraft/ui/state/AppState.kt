package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.InstallProgress
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Problem
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.TranslationRoutes
import com.glyphdraft.core.reading
import com.glyphdraft.core.speech
import com.glyphdraft.core.speechPack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** [Batch] is on a computer only, and only when the app was given what the batch needs. */
enum class Screen { Home, Settings, Camera, Batch }

/**
 * What the app is busy with. Only one thing at a time: a second request while busy is ignored. [Cancelling] is the short
 * time between "Cancel" and the engine returning from the native step it cannot interrupt. The screen is already free
 * then (not [AppState.busy]); the [AppController] makes whatever starts next wait for the engine.
 */
enum class Activity { Idle, Picking, Installing, Removing, Recording, Recognizing, Translating, Cancelling, Saving }

/** What a download continues with once the models are installed. */
enum class AfterInstall { Nothing, Recognize, Translate }

/**
 * The dialog that offers to download [packs] (all of them, one after the other: a translation route can need several),
 * then shows the download. [then] continues with the action that asked for the models; [progress] covers all packs and
 * is null until the first report; a non-null [error] means the download failed and the dialog offers a retry.
 * [replacesModels] means that an earlier version had one of the packs installed, so the dialog says why it asks again.
 */
data class InstallPrompt(
    val packs: List<ModelPack>,
    val then: AfterInstall,
    val progress: InstallProgress? = null,
    val running: Boolean = false,
    val error: Problem? = null,
    val replacesModels: Boolean = false,
) {
    /** Download size of all offered packs. */
    val totalBytes: Long get() = packs.sumOf { it.sizeBytes }
}

/** The ways to take a text from the chosen file; each of them replaces the text of the session. */
enum class TextTaking { Recognize, ReadOnline, InstallMissingReaders }

/** The [message] that shows now. An [undoable] one tells of the last change of the text and offers to undo it. */
data class Notice(val message: Message, val undoable: Boolean = false) {
    /** False for a plain confirmation. */
    val isError: Boolean get() = message is Message.Failed
}

internal fun MutableStateFlow<AppState>.showNotice(message: Message) {
    update { it.copy(notice = Notice(message)) }
}

internal fun MutableStateFlow<AppState>.showProblem(problem: Problem) {
    showNotice(Message.Failed(problem))
}

data class AppState(
    /** Last entry is the visible screen; Home is always at the bottom. */
    val backStack: List<Screen> = listOf(Screen.Home),
    val layout: AppLayout = AppLayout.Phone,
    /** The part of Home that a phone shows. */
    val tab: WorkTab = WorkTab.Source,
    /** True while the options are unfolded under the language line of a phone. */
    val optionsOpen: Boolean = false,
    /** False while the file above the text of a phone is folded away. */
    val stripOpen: Boolean = true,
    /** Last entry is the visible page of Settings; Back goes to the one before it, and from the first leaves Settings. */
    val settingsPages: List<SettingsPage> = listOf(SettingsPage.Overview),
    /** False when the app was given nothing to take audio with: Home then asks for images only. */
    val offersAudio: Boolean = false,
    /** False when the app has no camera to offer (a desktop, a phone without one): Home then has no "Take photo". */
    val offersCamera: Boolean = false,
    /** False when the app was given nothing to record with. */
    val offersRecording: Boolean = false,
    /** The chosen files, the text taken from one of them and its translation. */
    val session: WorkSession = WorkSession(),
    /** The photo on the camera screen that is neither used nor retaken yet; null while the preview shows. */
    val shot: ImageInput? = null,
    /** How far the running recognition of speech is; null before its first report and when none runs. */
    val speechProgress: SpeechProgress? = null,
    /** Language chosen for the next recognition; null means "auto-detect". */
    val language: Language? = null,
    /** Language to translate into; null means "do not translate". */
    val target: Language? = null,
    /**
     * True when the recognition asked for last goes on with the translation. It holds through the questions on the way
     * (download, consent) and when a doubted reading is repeated from its hint.
     */
    val translatesAfter: Boolean = false,
    /** Set while the user is asked whether the text of the chosen file may take the place of their own words. */
    val replacePrompt: TextTaking? = null,
    val activity: Activity = Activity.Idle,
    /** The recording that runs now. Null also in the moments in which [Activity.Recording] begins and ends. */
    val recording: StudioRecording? = null,
    /** The last recording, as long as no other audio file has taken its place. */
    val keptRecording: KeptRecording? = null,
    /** True while it is settled what a recording needs; nothing else starts then. */
    val preparesRecording: Boolean = false,
    val recordingQuestion: RecordingQuestion? = null,
    /** True while the batch works through its files: the studio then only shows, and starts no step. */
    val batchRuns: Boolean = false,
    val notice: Notice? = null,
    val settings: Settings = Settings(),
    /** Every model pack the app knows, installed or not, in the order the UI shows them. */
    val packs: List<ModelPack> = emptyList(),
    val installedPackIds: Set<String> = emptySet(),
    val installPrompt: InstallPrompt? = null,
    /** The speech pack the user is asked to confirm the removal of. */
    val removePrompt: ModelPack? = null,
    /** The online readers the user can choose, in the order the UI shows them. */
    val onlineReaders: List<OnlineReader> = emptyList(),
    /** The stored API key of each reader, by id; no entry until it was looked up. */
    val keys: Map<String, KeyStatus> = emptyMap(),
    /** Set while the user is asked whether data may be sent to a service. */
    val consentPrompt: ConsentRequest? = null,
    /**
     * The online reader that reads the next image once, though the settings read on the device (the hint of a doubted
     * reading, decision 0031). Set only while that reading runs or waits for the consent; the settings do not change.
     */
    val onceReader: OnlineReader? = null,
    /** The online translators the user can choose, in the order the UI shows them. */
    val onlineTranslators: List<OnlineTranslator> = emptyList(),
    /** The online services that write down speech, in the order the UI shows them. */
    val onlineRecognizers: List<OnlineRecognizer> = emptyList(),
) {
    val screen: Screen get() = backStack.last()

    val showsBatch: Boolean get() = screen == Screen.Batch

    val settingsPage: SettingsPage get() = settingsPages.last()

    /** The same with [screen] on top; a screen that shows already is not stacked a second time. */
    fun opening(screen: Screen): AppState = if (this.screen == screen) this else copy(backStack = backStack + screen)

    val takesAudio: Boolean get() = session.inputKind == InputKind.Audio

    /** The file name of the input that is read next; null while none of the chosen kind was picked. */
    val inputName: String? get() = session.source?.name

    /**
     * Languages the text can be translated into: the ones the models can reach, installed or not, or every language the
     * app knows while the next translation goes online (a service is not bound to the directions of the models).
     */
    val targets: List<Language> get() = if (translatesOnline) languages else translationRoutes.targets.toList()

    /** Routes over every translation model the app knows, installed or not. */
    val translationRoutes: TranslationRoutes
        get() = TranslationRoutes(packs.mapNotNull { it.direction })

    /** Languages the pickers offer: everything a pack can read, installed or not. */
    val languages: List<Language> get() = packs.reading().flatMap { it.languages }.distinct()

    fun isInstalled(pack: ModelPack): Boolean = pack.id in installedPackIds

    /** The packs that read text (not translate) and are not installed; what a doubted auto-detect reading may have lacked. */
    val missingReadingPacks: List<ModelPack> get() = packs.reading().filterNot { isInstalled(it) }

    /**
     * True when the doubted reading can be repeated with more models: the language was found by auto-detect (a
     * language that was chosen needs no guess), the reading is on the device and some reading pack is missing.
     */
    val canInstallMissingReaders: Boolean
        get() =
            session.doubtedReading?.detected == true && language == null && !readsOnline && missingReadingPacks.isNotEmpty()

    /** True when the doubted text was read from a photo of the camera, which can be taken again. */
    val canRetake: Boolean get() = session.doubtedReading != null && session.image?.isPhoto == true

    /** True when the screen shown is one that the camera can be opened from. */
    val offersCameraHere: Boolean get() = offersCamera && screen == Screen.Home && !takesAudio

    /** True when images are read by an online service, so they leave the device. */
    val readsOnline: Boolean get() = settings.onlineReader != null

    /** The online reader that reads the images; null when they are read on the device. */
    val chosenReader: OnlineReader? get() = onlineReaders.firstOrNull { it.id == settings.onlineReader }

    /** The online reader that reads the next image: the one of a one-time reading, else the chosen one; null on the device. */
    val nextReader: OnlineReader? get() = onceReader ?: chosenReader

    /** The online service that the user chose to write down speech; null when it is heard on the device. */
    val chosenRecognizer: OnlineRecognizer? get() = onlineRecognizers.firstOrNull { it.id == settings.onlineRecognizer }

    /** True when speech is written down by an online service, so the audio leaves the device. */
    val hearsOnline: Boolean get() = chosenRecognizer != null

    /** The online translator that the user chose; null when the text is translated on the device. */
    val chosenTranslator: OnlineTranslator? get() = onlineTranslators.firstOrNull { it.id == settings.onlineTranslator }

    /** True when the next translation sends the text to an online service. */
    val translatesOnline: Boolean get() = chosenTranslator != null

    /** The language of the text as far as it is known; a text of the user's own is in the [language] chosen, if any. */
    val textLanguage: Language?
        get() =
            when (val text = session.text) {
                is ReadText -> text.result.language
                is TypedText -> language ?: text.detected
                null -> language
            }

    /** The online translator that made the translation; null when it was made on the device. */
    val translatedBy: OnlineTranslator? get() = session.translation?.onlineService?.let { id -> onlineTranslators.firstOrNull { it.id == id } }

    /** The reader that the hint of a doubted reading offers: the first with a stored key, else the first of the list. */
    val hintReader: OnlineReader?
        get() = onlineReaders.firstOrNull { keys[it.id] == KeyStatus.Stored } ?: onlineReaders.firstOrNull()

    /** Every online service of the app, once each: one key serves all steps of a service. */
    val onlineServices: List<OnlineService>
        get() =
            listOf(
                onlineReaders.map { OnlineService(it.id, it.name) },
                onlineRecognizers.map { OnlineService(it.id, it.name) },
                onlineTranslators.map { OnlineService(it.id, it.name) },
            ).flatten().distinctBy { it.id }

    /** The service that works in [step] now; null when the step is done on the device. */
    fun chosenServiceId(step: OnlineStep): String? =
        when (step) {
            OnlineStep.Reading -> chosenReader?.id
            OnlineStep.Speech -> chosenRecognizer?.id
            OnlineStep.Translation -> chosenTranslator?.id
        }

    /** The steps that go to the service [serviceId] now, so that use its key. */
    fun stepsOf(serviceId: String): List<OnlineStep> = OnlineStep.entries.filter { chosenServiceId(it) == serviceId }

    /** True when the doubted reading of the device can be repeated by the [hintReader]. */
    val canReadOnline: Boolean get() = session.doubtedReading != null && !readsOnline && hintReader != null

    /**
     * The speech pack that would hear the next audio, or that would be offered for it; its accuracy is what Home warns
     * about. Null when the app has no speech pack for the chosen language.
     */
    val speechPackForLanguage: ModelPack? get() = packs.speechPack(installedPackIds, language, settings.speechModel)

    /** The installed speech pack that hears the audio now (the chosen one, else the most accurate); null when none is installed. */
    val activeSpeechPack: ModelPack? get() = packs.speechPack(installedPackIds, null, settings.speechModel)?.takeIf { isInstalled(it) }

    /** True when two or more speech packs are installed, so that the user has something to choose between. */
    val choosesSpeechModel: Boolean get() = packs.speech().count { isInstalled(it) } > 1

    /** True when another speech pack than [pack] is installed, so that audio can be heard on this device also without it. */
    fun hearsWithout(pack: ModelPack): Boolean = packs.speech().any { it != pack && isInstalled(it) }

    /** True when [language] needs a download before it can be read, or heard when [input] is audio. */
    fun needsDownload(language: Language, input: InputKind = InputKind.Image): Boolean =
        when (input) {
            InputKind.Image -> !readsOnline && packs.reading().none { isInstalled(it) && language in it.languages }
            InputKind.Audio -> !hearsOnline && packs.speech().none { isInstalled(it) && language in it.languages }
        }

    val busy: Boolean get() = acts || batchRuns

    /** True while something runs that the user started outside the batch. */
    internal val acts: Boolean get() = activity != Activity.Idle && activity != Activity.Cancelling

    /** True while a dialog waits for the user's answer; nothing else starts then. */
    val asking: Boolean
        get() =
            listOf(installPrompt, consentPrompt, removePrompt, replacePrompt, recordingQuestion).any { it != null } || preparesRecording

    /** True when a file can be opened on the screen of a computer. */
    val canOpenFile: Boolean get() = screen == Screen.Home && !busy && !asking

    /** True when the chosen image can be turned: it is the input, and nothing reads it. */
    val canTurnImage: Boolean get() = session.source is Source.Image && !busy && !asking

    val canRecognize: Boolean get() = inputName != null && !busy && !asking

    val canRecognizeAndTranslate: Boolean get() = canRecognize && target != null && target != language

    /** Also true without a [target]: "Translate" then says that one has to be chosen. No file is needed. */
    val canTranslate: Boolean get() = session.working.isNotBlank() && targets.isNotEmpty() && !busy && !asking

    /** True when the user may change the text: nothing works on it. */
    val canEdit: Boolean get() = !busy && !asking

    /** True while a step runs that "Cancel" stops; a download has its own "Cancel" in its dialog. */
    val canCancel: Boolean get() = activity == Activity.Recognizing || activity == Activity.Translating

    /** A result of the batch can be saved also while the batch runs. */
    val canSaveText: Boolean get() = session.working.isNotEmpty() && !acts

    val canSaveTranslation: Boolean get() = session.translated != null && !acts

    val canClear: Boolean get() = (session.text != null || session.translated != null) && canEdit

    val canUndoAll: Boolean get() = session.read?.isEdited == true && canEdit

    val canUndo: Boolean get() = canEdit && session.history.past.isNotEmpty()

    val canRedo: Boolean get() = canEdit && session.history.future.isNotEmpty()

    /**
     * True when the system Back key has something to do: cancel a running download or recognition, close a dialog, go back a
     * screen, or on Home fold the options or go to the first tab.
     */
    val handlesBack: Boolean
        get() =
            activity == Activity.Recognizing ||
                activity == Activity.Translating ||
                activity == Activity.Installing ||
                asking ||
                backStack.size > 1 ||
                canGoBackOnHome
}
