package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.InstallProgress
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OnlineChoice
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineTranslator
import com.glyphdraft.core.Settings
import com.glyphdraft.core.SpeechProgress
import com.glyphdraft.core.TranslationRoutes
import com.glyphdraft.core.reading
import com.glyphdraft.core.speech
import com.glyphdraft.core.speechPack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

enum class Screen { Home, Result, Settings, Camera }

/**
 * What the app is busy with. Only one thing at a time: a second request while busy is ignored. [Cancelling] is the short
 * time between "Cancel" and the engine returning from the native step it cannot interrupt. The screen is already free
 * then (not [AppState.busy]); the [AppController] makes whatever starts next wait for the engine.
 */
enum class Activity { Idle, Picking, Installing, Removing, Recognizing, Translating, Cancelling, Saving }

/** The steps that can go to an online service, in the order their settings show. */
enum class OnlineStep { Reading, Speech, Translation }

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
    val error: String? = null,
    val replacesModels: Boolean = false,
) {
    /** Download size of all offered packs. */
    val totalBytes: Long get() = packs.sumOf { it.sizeBytes }
}

/** The ways to take a text from the chosen file; each of them replaces the text of the session. */
enum class TextTaking { Recognize, ReadOnline, InstallMissingReaders }

/** A message for the user: an error or a plain confirmation. An [undoable] one tells of the last change of the text and offers to undo it. */
data class Notice(val text: String, val isError: Boolean, val undoable: Boolean = false)

internal fun MutableStateFlow<AppState>.showNotice(text: String, isError: Boolean) {
    update { it.copy(notice = Notice(text, isError)) }
}

data class AppState(
    /** Last entry is the visible screen; Home is always at the bottom. */
    val backStack: List<Screen> = listOf(Screen.Home),
    val layout: AppLayout = AppLayout.Phone,
    /** Last entry is the visible page of Settings; Back goes to the one before it, and from the first leaves Settings. */
    val settingsPages: List<SettingsPage> = listOf(SettingsPage.Overview),
    /** False when the app was given nothing to take audio with: Home then asks for images only. */
    val offersAudio: Boolean = false,
    /** False when the app has no camera to offer (a desktop, a phone without one): Home then has no "Take photo". */
    val offersCamera: Boolean = false,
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
    /** Set while the user is asked whether images may be sent to this reader. */
    val consentPrompt: OnlineReader? = null,
    /**
     * The online reader that reads the next image once, though the settings read on the device (the hint of a doubted
     * reading, decision 0031). Set only while that reading runs or waits for the consent; the settings do not change.
     */
    val onceReader: OnlineReader? = null,
    /** The online translators the user can choose, in the order the UI shows them. */
    val onlineTranslators: List<OnlineTranslator> = emptyList(),
    /** Set while the user is asked whether text may be sent to this translator. */
    val translationConsentPrompt: OnlineTranslator? = null,
    /** The online services that write down speech, in the order the UI shows them. */
    val onlineRecognizers: List<OnlineRecognizer> = emptyList(),
    /** Set while the user is asked whether audio may be sent to this service. */
    val recognitionConsentPrompt: OnlineRecognizer? = null,
) {
    val screen: Screen get() = backStack.last()

    val settingsPage: SettingsPage get() = settingsPages.last()

    /**
     * The same with [screen] on top; a screen that shows already is not stacked a second time. On a computer Home shows the
     * text and its translation too, so there is no Result to open.
     */
    fun opening(screen: Screen): AppState {
        val shows = this.screen == screen || (screen == Screen.Result && layout == AppLayout.Pc)
        return if (shows) this else copy(backStack = backStack + screen)
    }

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
    val offersCameraHere: Boolean get() = offersCamera && (screen == Screen.Home && !takesAudio || screen == Screen.Result && canRetake)

    /** True when images are read by an online service, so they leave the device. */
    val readsOnline: Boolean get() = settings.onlineReader != null

    /** The online reader that reads the images; null when they are read on the device. */
    val chosenReader: OnlineReader? get() = onlineReaders.firstOrNull { it.id == settings.onlineReader }

    /** The online reader that reads the next image: the one of a one-time reading, else the chosen one; null on the device. */
    val nextReader: OnlineReader? get() = onceReader ?: chosenReader

    /** What the next image goes online with; null when it is read on the device. */
    val nextReading: OnlineChoice? get() = nextReader?.let { OnlineChoice(it.id, settings.readingModel) }

    /** The reader of the next image as long as the user has not agreed to send images to it. */
    val readerWithoutConsent: OnlineReader? get() = nextReader?.takeIf { it.id !in settings.agreedTo(SentKind.Images) }

    /** The online service that the user chose to write down speech; null when it is heard on the device. */
    val chosenRecognizer: OnlineRecognizer? get() = onlineRecognizers.firstOrNull { it.id == settings.onlineRecognizer }

    /** True when speech is written down by an online service, so the audio leaves the device. */
    val hearsOnline: Boolean get() = chosenRecognizer != null

    /** The service that hears the next audio as long as the user has not agreed to send audio to it. */
    val recognizerWithoutConsent: OnlineRecognizer? get() = chosenRecognizer?.takeIf { it.id !in settings.agreedTo(SentKind.Audio) }

    /** The online translator that the user chose; null when the text is translated on the device. */
    val chosenTranslator: OnlineTranslator? get() = onlineTranslators.firstOrNull { it.id == settings.onlineTranslator }

    /** What the next text goes online with to be translated; null when it is translated on the device. */
    val nextTranslating: OnlineChoice? get() = chosenTranslator?.let { OnlineChoice(it.id, settings.translationModel) }

    /** True when the next translation sends the text to an online service. */
    val translatesOnline: Boolean get() = chosenTranslator != null

    /** The translator of the text as long as the user has not agreed to send text of its kind to it. */
    val translatorWithoutConsent: OnlineTranslator? get() = chosenTranslator?.takeIf { it.id !in settings.agreedTo(sentText) }

    /**
     * What a translation of the text sends. The text of images, the text of audio and the user's own are agreed to apart
     * (decisions 0051, 0054), so an answer counts for the kind of the text only.
     */
    val sentText: SentKind
        get() =
            when (textOrigin) {
                TextOrigin.Image -> SentKind.ImageText
                TextOrigin.Audio -> SentKind.AudioText
                TextOrigin.Typed -> SentKind.TypedText
            }

    /** Where the text came from, whatever the next text is taken from; what is written while there is none is typed. */
    val textOrigin: TextOrigin get() = session.text?.origin ?: TextOrigin.Typed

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

    /**
     * The name in the pickers; a language that needs a download before it can be read, or heard when [input] is audio,
     * says so.
     */
    fun labelOf(language: Language, input: InputKind = InputKind.Image): String {
        val usable =
            when (input) {
                InputKind.Image -> readsOnline || packs.reading().any { isInstalled(it) && language in it.languages }
                InputKind.Audio -> hearsOnline || packs.speech().any { isInstalled(it) && language in it.languages }
            }
        if (usable) {
            return language.displayName
        }

        return "${language.displayName} (download needed)"
    }

    val busy: Boolean get() = activity != Activity.Idle && activity != Activity.Cancelling

    /** True while a dialog waits for the user's answer; nothing else starts then. */
    val asking: Boolean
        get() = installPrompt != null || consentAsked || removePrompt != null || replacePrompt != null

    private val consentAsked: Boolean
        get() = consentPrompt != null || translationConsentPrompt != null || recognitionConsentPrompt != null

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

    val canSaveText: Boolean get() = session.working.isNotEmpty() && !busy

    val canSaveTranslation: Boolean get() = session.translated != null && !busy

    val canClear: Boolean get() = (session.text != null || session.translated != null) && canEdit

    val canUndoAll: Boolean get() = session.read?.isEdited == true && canEdit

    val canUndo: Boolean get() = canEdit && session.history.past.isNotEmpty()

    val canRedo: Boolean get() = canEdit && session.history.future.isNotEmpty()

    /** True when the Result screen can open, to go back to the text or to write one. */
    val canOpenResult: Boolean get() = !busy && !asking

    /** True when the system Back key has something to do: cancel a running download or recognition, close a dialog, or go back a screen. */
    val handlesBack: Boolean
        get() =
            activity == Activity.Recognizing ||
                activity == Activity.Translating ||
                activity == Activity.Installing ||
                asking ||
                backStack.size > 1
}
