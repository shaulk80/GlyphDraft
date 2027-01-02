package com.glyphdraft.ui.state

import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.LanguageDetector
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelInstaller
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineStep
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.Problem
import com.glyphdraft.core.SettingsStore
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.ThemeMode
import com.glyphdraft.core.Translator
import com.glyphdraft.ui.batch.BatchController
import com.glyphdraft.ui.batch.BatchHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds the screen state and runs the user's actions; the work on the text itself is in [WorkFlow]. Not tied to any UI
 * framework or lifecycle library. Call it from one thread (the UI thread); [scope] decides where the work runs, the
 * engines are suspending.
 *
 * [onDevice] reads unless the settings name one of the [online] readers, and [translator] translates unless they name one
 * of the [onlineTranslation] translators. The choice is taken from the state, so that it is what the screen shows even
 * when it could not be saved. With [speech] the app takes audio files too; speech is heard on the device unless the
 * settings name one of its online services. Its text is translated like that of an image. No service gets anything before
 * the user agreed to it, once for every step (decision 0060). The user can also change the text or write one
 * ([edits]); [languageDetector] tells the language of a text that was typed. [layout] is the one of the host's device.
 * [keptWork] is what [AppState.workToKeep] gave before the system closed the app; null on a start by the user. With
 * [batchHost] the app works through many files in one run, too ([batch]), and with [recordingHost] it records ([recording]).
 */
class AppController(
    private val scope: CoroutineScope,
    onDevice: OcrEngine,
    translator: Translator,
    private val picker: ImagePicker,
    private val saver: TextSaver,
    private val catalog: ModelCatalog,
    private val installer: ModelInstaller,
    private val settingsStore: SettingsStore,
    online: OnlineReading = OnlineReading.None,
    speech: SpeechInput? = null,
    offersCamera: Boolean = false,
    onlineTranslation: OnlineTranslation = OnlineTranslation.None,
    languageDetector: LanguageDetector? = null,
    layout: AppLayout = AppLayout.Phone,
    private val keptWork: Map<String, String>? = null,
    batchHost: BatchHost? = null,
    recordingHost: RecordingHost? = null,
) {
    private val mutableState =
        MutableStateFlow(
            AppState(
                packs = catalog.packs,
                installedPackIds = catalog.installedPackIds.value,
                onlineReaders = online.readers,
                onlineTranslators = onlineTranslation.translators,
                offersAudio = speech != null,
                onlineRecognizers = speech?.online?.recognizers.orEmpty(),
                offersCamera = offersCamera,
                offersRecording = recordingHost != null,
                layout = layout,
            ).withKeptWork(keptWork.orEmpty()),
        )
    private val installFlow = InstallFlow(mutableState, catalog, installer)
    private val keyFlow = ApiKeyFlow(mutableState, online.keys)
    private val speechFlow = speech?.let { SpeechFlow(mutableState, it) }
    private val steps = WorkSteps(onDevice, online, translator, onlineTranslation, speech, catalog)
    private val workFlow =
        WorkFlow(
            mutableState,
            steps,
            speechFlow,
            installFlow,
            keyFlow,
            languageDetector,
        )
    private val preparation = Preparation(mutableState, catalog, keyFlow, HelpForWork())
    private val saveLock = Mutex()
    private var workJob: Job? = null

    /** Ends when every cancelled job has really ended; the next job waits for it before it starts its work. */
    private var stopping: Job? = null

    /** Number of the latest job; a job that was overtaken (cancelled, then replaced) must not reset the activity. */
    private var generation = 0
    private var settingsChanged = false

    val state: StateFlow<AppState> = mutableState.asStateFlow()

    /** What the user does to the text by hand. */
    val edits = TextEdits(mutableState)

    /** Many files in one run; null when the app does not offer that. */
    internal val batch: BatchController? =
        batchHost?.let {
            BatchController(scope, state, catalog, it, steps, BatchStudio(mutableState, preparation))
        }

    /** Recording from the microphone; null when the app does not offer that. */
    internal val recording: RecordingController? =
        recordingHost?.let {
            val questions = RecordingQuestions(mutableState)
            val start = RecordingStart(state, catalog, questions, preparation)
            RecordingController(scope, mutableState, it, start, questions, HelpForRecording(languageDetector))
        }

    init {
        scope.launch { loadSettings() }
    }

    fun pickImage() {
        launchExclusive(Activity.Picking) {
            when (val outcome = picker.pick()) {
                is Outcome.Success -> acceptPickedImage(outcome)
                is Outcome.Failure -> showProblem(outcome.problem)
            }
        }
    }

    /**
     * Opens the camera screen, where the host's camera takes the photo (see [photoTaken]), from Home with an image as the
     * input; only when the app has a camera and nothing runs.
     */
    fun openCamera() {
        mutableState.update { current ->
            if (!current.offersCameraHere || current.busy || current.asking) {
                current
            } else {
                current.copy(backStack = current.backStack + Screen.Camera, notice = null)
            }
        }
    }

    /** The camera took a photo: it is shown on the camera screen until the user uses or retakes it. */
    fun photoTaken(photo: ImageInput) {
        updateOnCameraScreen { it.copy(shot = photo, notice = null) }
    }

    /** The photo on the camera screen becomes the image to read, like a picked one; the app goes to Home and shows it. */
    fun usePhoto() {
        updateOnCameraScreen { current ->
            val photo = current.shot
            if (photo == null) {
                current
            } else {
                current.copy(
                    session = current.session.copy(image = Source.Image(photo, isPhoto = true)),
                    shot = null,
                    backStack = listOf(Screen.Home),
                    tab = WorkTab.Source,
                    notice = null,
                )
            }
        }
    }

    /** Drops the photo on the camera screen; the preview shows again. */
    fun retakePhoto() {
        updateOnCameraScreen { it.copy(shot = null) }
    }

    /** The camera screen could not go on (no camera, the capture failed): it closes and the user is told. */
    fun cameraFailed(problem: Problem) {
        updateOnCameraScreen { it.copy(shot = null, backStack = it.backStack.dropLast(1), notice = Notice(Message.Failed(problem))) }
    }

    /** Applies [change] while the camera screen shows; a late report of a closed camera changes nothing. */
    private fun updateOnCameraScreen(change: (AppState) -> AppState) {
        mutableState.update { current -> if (current.screen == Screen.Camera) change(current) else current }
    }

    /** Takes the next text from an image or from audio. Both chosen files stay, and so does the text. */
    fun chooseInput(kind: InputKind) {
        mutableState.update { current ->
            val refused = current.busy || current.asking || (kind == InputKind.Audio && !current.offersAudio)
            if (refused || current.session.inputKind == kind) {
                current
            } else {
                current.copy(session = current.session.copy(inputKind = kind), notice = null)
            }
        }
    }

    fun pickAudio() {
        val flow = speechFlow ?: return
        launchExclusive(Activity.Picking) {
            if (!preparation.mayLoseRecording()) {
                return@launchExclusive
            }

            val outcome = flow.pick()
            if (outcome is Outcome.Failure) {
                showProblem(outcome.problem)
            }
            preparation.dropReplacedRecording()
        }
    }

    /** The user dropped a file on the window: it is read next, as if it was chosen with its picker. [open] gets it. */
    fun takeFile(open: suspend () -> Outcome<Source>) {
        if (!state.value.canOpenFile) {
            return
        }

        launchExclusive(Activity.Picking) {
            when (val outcome = open()) {
                is Outcome.Success -> takeSource(outcome.value)
                is Outcome.Failure -> showProblem(outcome.problem)
            }
        }
    }

    private suspend fun takeSource(source: Source) {
        if (source is Source.Audio && !preparation.mayLoseRecording()) {
            return
        }

        mutableState.update { it.copy(session = it.session.withSource(source)) }
        preparation.dropReplacedRecording()
    }

    /** Turns the chosen image by 90 degrees clockwise, as it shows and as it is read next. */
    fun turnImage() {
        mutableState.update { if (it.canTurnImage) it.copy(session = it.session.withImageTurned()) else it }
    }

    /** While recording it counts for what is spoken from now on. */
    fun selectLanguage(language: Language?) {
        mutableState.update { it.copy(language = language) }
        language?.let { recording?.speakIn(it) }
    }

    /** The language to translate into; null means "do not translate". A translation into another one stays until [translate]. */
    fun selectTarget(target: Language?) {
        mutableState.update { it.copy(target = target) }
    }

    /**
     * Reads the chosen image, or writes down the chosen audio, and translates nothing. It asks first when that would
     * overwrite the user's own words. On the device it then offers the download of the models for the language when they
     * are not installed; reading or hearing online needs none, but asks for the user's consent before the first upload to
     * a service.
     */
    fun recognize() {
        if (state.value.canRecognize) {
            recognize(thenTranslate = false)
        }
    }

    /** Like [recognize], then translates the text into the chosen target, unless the text looks wrong. */
    fun recognizeAndTranslate() {
        if (state.value.canRecognizeAndTranslate) {
            recognize(thenTranslate = true)
        }
    }

    private fun recognize(thenTranslate: Boolean) {
        mutableState.update { it.copy(translatesAfter = thenTranslate) }
        take(TextTaking.Recognize)
    }

    /** Takes a new text from the chosen file, after the user agreed to lose their own words, if there are any. */
    private fun take(taking: TextTaking) {
        if (state.value.session.hasOwnWords) {
            mutableState.update { it.copy(replacePrompt = taking, notice = null) }
        } else {
            startTaking(taking)
        }
    }

    private fun startTaking(taking: TextTaking) {
        when (taking) {
            TextTaking.Recognize -> startRecognition()
            TextTaking.ReadOnline -> startReadingOnline()
            TextTaking.InstallMissingReaders -> installFlow.offer(state.value.missingReadingPacks, AfterInstall.Recognize)
        }
    }

    /** The user agreed that the text of the file takes the place of their own words. */
    fun confirmReplace() {
        val taking = state.value.replacePrompt ?: return
        mutableState.update { it.copy(replacePrompt = null) }
        startTaking(taking)
    }

    /** The user keeps their own words: nothing is read. */
    fun dismissReplace() {
        mutableState.update { it.copy(replacePrompt = null) }
    }

    private fun startRecognition() {
        val current = state.value
        if (!current.canRecognize) {
            return
        }

        val needed = packsNeeded(current)
        if (needed.isNotEmpty()) {
            installFlow.offer(needed, AfterInstall.Recognize)
            return
        }

        workJob = launchExclusive(Activity.Recognizing) { workFlow.recognize() }
    }

    private fun packsNeeded(current: AppState): List<ModelPack> =
        when {
            current.takesAudio && current.hearsOnline -> emptyList()
            current.takesAudio -> catalog.speechPacksNeededFor(current.language)
            current.readsOnline -> emptyList()
            else -> catalog.packsNeededFor(current.language)
        }

    /**
     * Offers the reading packs that are not installed, from the hint of a doubted auto-detect reading (#51); once they
     * are installed the image is read again. A language that cannot be read cannot be detected, which is why the first
     * reading was wrong.
     */
    fun installMissingReaders() {
        val current = state.value
        if (current.busy || current.asking || !current.canInstallMissingReaders) {
            return
        }

        take(TextTaking.InstallMissingReaders)
    }

    /**
     * Reads the image once more with [AppState.hintReader], from the hint of a doubted reading on the device (decision
     * 0031); the settings stay as they are. Without a stored key it opens Settings, where the key can be entered; without
     * the user's consent the usual question comes first.
     */
    fun readOnline() {
        val current = state.value
        if (current.canReadOnline && !current.busy && !current.asking) {
            take(TextTaking.ReadOnline)
        }
    }

    private fun startReadingOnline() {
        val current = state.value
        // After the consent question it is the reader that was asked about.
        val reader = current.onceReader ?: current.hintReader
        val image = current.session.image
        if (reader == null || image == null || !current.canReadOnline || current.busy || current.asking) {
            return
        }

        workJob = launchExclusive(Activity.Recognizing) { readOnce(reader, image) }
    }

    /** The user agreed that data is sent to the service that was asked about, in every step; the one that waited goes on. */
    fun confirmConsent() {
        val request = state.value.consentPrompt ?: return
        mutableState.update { it.copy(consentPrompt = null) }
        agreeTo(request.service.id)
        when (request.step) {
            OnlineStep.Reading -> if (state.value.onceReader != null) startReadingOnline() else startRecognition()
            OnlineStep.Speech -> startRecognition()
            OnlineStep.Translation -> translate()
        }
    }

    private fun agreeTo(serviceId: String) {
        mutableState.update { it.copy(settings = it.settings.agreeing(serviceId)) }
        persistSettings()
    }

    /** The user did not agree: nothing is sent, a text stays as it is, and the next time the app asks again. */
    fun dismissConsent() {
        val request = state.value.consentPrompt ?: return
        mutableState.update { it.copy(consentPrompt = null, onceReader = null) }
        if (request.step == OnlineStep.Translation) {
            showNotice(Message.NotSent)
        }
    }

    /** Takes back the agreement to send data to the service, in every step; the next time it is needed the app asks again. */
    fun withdrawConsent(serviceId: String) {
        mutableState.update { it.copy(settings = it.settings.withdrawing(serviceId)) }
        persistSettings()
    }

    /**
     * Translates the text, as the user changed or wrote it, into the chosen target, also when there is a translation
     * already; offers the download of the models of the route first, with their total size. An online translator needs no models,
     * but asks for the user's consent before the first text is sent to it. Without a target it says that one is needed.
     */
    fun translate() {
        val text = state.value.session.text
        val target = state.value.target
        if (text == null || !state.value.canTranslate) {
            return
        }

        if (target == null) {
            showNotice(Message.TargetNeeded)
            return
        }

        workJob = launchExclusive(Activity.Translating) { workFlow.translate(text, target) }
    }

    /** Offers the download of [pack] from the settings screen; nothing is recognised afterwards. */
    fun requestInstall(pack: ModelPack) {
        if (state.value.busy || state.value.asking || state.value.isInstalled(pack)) {
            return
        }

        installFlow.offer(listOf(pack), AfterInstall.Nothing)
    }

    /** Chooses the speech model that hears the next audio; null for the most accurate installed one. */
    fun selectSpeechModel(packId: String?) {
        mutableState.update { it.copy(settings = it.settings.copy(speechModel = packId)) }
        persistSettings()
    }

    /** Asks to confirm the removal of the installed speech [pack]; other packs are not removed from the screen yet (issue 100). */
    fun requestRemove(pack: ModelPack) {
        val current = state.value
        if (current.busy || current.asking || !current.isInstalled(pack) || pack.kind != PackKind.Speech) {
            return
        }

        mutableState.update { it.copy(removePrompt = pack) }
    }

    fun dismissRemove() {
        mutableState.update { it.copy(removePrompt = null) }
    }

    /** The user agreed to remove the pack that [requestRemove] named: its files are deleted, a choice of it is forgotten. */
    fun confirmRemove() {
        val pack = state.value.removePrompt ?: return
        mutableState.update { it.copy(removePrompt = null) }
        launchExclusive(Activity.Removing) { removeInstalled(pack) }
    }

    private suspend fun removeInstalled(pack: ModelPack) {
        val outcome = installer.remove(pack)
        mutableState.update { it.copy(installedPackIds = catalog.installedPackIds.value) }
        when (outcome) {
            is Outcome.Failure -> showProblem(outcome.problem)
            is Outcome.Success -> {
                forgetSpeechChoice(pack)
                showNotice(Message.PackRemoved(pack))
            }
        }
    }

    private fun forgetSpeechChoice(pack: ModelPack) {
        if (state.value.settings.speechModel == pack.id) {
            selectSpeechModel(null)
        }
    }

    /** The user agreed to the download of the offered pack (or asked to retry a failed one). */
    fun confirmInstall() {
        val prompt = state.value.installPrompt
        if (prompt == null || prompt.running) {
            return
        }

        workJob =
            launchExclusive(Activity.Installing) {
                if (installFlow.run(prompt)) {
                    continueAfterInstall(prompt.then)
                }
            }
    }

    private suspend fun continueAfterInstall(then: AfterInstall) {
        val text = state.value.session.text
        val target = state.value.target
        if (then == AfterInstall.Recognize && state.value.inputName != null) {
            mutableState.update { it.copy(activity = Activity.Recognizing) }
            workFlow.recognize()
        }

        if (then == AfterInstall.Translate && text != null && target != null) {
            workFlow.translate(text, target)
        }
    }

    /** Closes the download dialog; a running download is cancelled and its partial file removed. */
    fun dismissInstall() {
        if (state.value.activity == Activity.Installing) {
            workJob?.cancel()
        } else {
            installFlow.dismiss()
        }
    }

    /**
     * Cancels a running download, recognition or translation. A recognition or translation is shown as cancelled and the
     * screen is free at once ([Activity.Cancelling]); the engine needs a moment to leave its current native step, and
     * whatever starts next waits for it ([stopping]), so two engine runs never go side by side. A cancelled translation
     * leaves the recognised text on the screen.
     */
    fun cancelRecognition() {
        val activity = state.value.activity
        val engineRuns = activity == Activity.Recognizing || activity == Activity.Translating
        if (engineRuns) {
            stopping = stoppedAfter(stopping, workJob)
            mutableState.update { it.copy(activity = Activity.Cancelling) }
        }

        if (engineRuns || activity == Activity.Installing) {
            workJob?.cancel()
        }
    }

    /**
     * Cancels what runs, here and in the batch, and returns when no engine is at work any more: only then may the models be
     * released. A text that is being saved is saved to its end. A dialog of the system is not waited for. A recording ends
     * and is deleted: [mayClose] has asked about it.
     */
    suspend fun stopWork() {
        cancelRecognition()
        batch?.cancel()
        recording?.breakOff()
        state.first { !it.busy || it.activity == Activity.Picking }
        stopping?.join()
        recording?.close()
    }

    /** Whether the app may be closed now: the user is asked about a recording that would be lost. */
    suspend fun mayClose(): Boolean = recording?.mayClose() ?: true

    /** A job that ends when [earlier] and [cancelled] have both ended. */
    private fun stoppedAfter(earlier: Job?, cancelled: Job?): Job =
        scope.launch {
            earlier?.join()
            cancelled?.join()
        }

    /**
     * Shows the text of the result as written, or the corrected one. A translation made from the other text stays and
     * is outdated. Ignored while busy: a running translation is of the text on the screen.
     */
    fun showAsWritten(asWritten: Boolean) {
        val variant = if (asWritten) TextVariant.AsWritten else TextVariant.Corrected
        mutableState.update { if (it.busy) it else it.copy(session = it.session.showing(variant)) }
    }

    /** Saves the text with the user's changes. */
    fun saveText() {
        val text = state.value.session.text ?: return
        save(suggestedFileName(text.name, language = null), text.working)
    }

    /** Saves the translation, under the name of the text it was made of (`scan.de.txt`). */
    fun saveTranslation() {
        val translated = state.value.session.translated ?: return
        save(suggestedFileName(translated.name, translated.translation.to), translated.translation.text)
    }

    private fun save(name: String, content: String) {
        launchExclusive(Activity.Saving) {
            when (val outcome = saver.save(name, content)) {
                is Outcome.Success -> confirmSaved(outcome.value)
                is Outcome.Failure -> showProblem(outcome.problem)
            }
        }
    }

    fun showCopied() {
        showNotice(Message.Copied)
    }

    /** Also for something that the screen did for the user and that failed. */
    fun showProblem(problem: Problem) {
        showNotice(Message.Failed(problem))
    }

    /** Shows another part of the work on a phone, also while a step runs. */
    fun showTab(tab: WorkTab) {
        mutableState.update { it.copy(tab = tab) }
    }

    /** Unfolds the options under the language line of a phone, or folds them. */
    fun showOptions(open: Boolean) {
        mutableState.update { it.copy(optionsOpen = open) }
    }

    /** Shows the file above the text of a phone, or folds it away. */
    fun showStrip(open: Boolean) {
        mutableState.update { it.copy(stripOpen = open) }
    }

    /** Opens Settings at [page]; null for their start, the first tab or the phone's list of pages. */
    fun openSettings(page: SettingsPage? = null) {
        mutableState.update { it.openingSettings(page) }
        state.value.onlineServices.forEach { lookUpKey(it.id) }
    }

    /** Goes to another page while Settings show. */
    fun showSettingsPage(page: SettingsPage) {
        mutableState.update { it.showingSettingsPage(page) }
    }

    /** Reads images with the online reader [readerId] from now on; null reads them on the device. */
    fun chooseReader(readerId: String?) {
        mutableState.update { it.copy(settings = it.settings.copy(onlineReader = readerId)) }
        persistSettings()
        readerId?.let(::lookUpKey)
    }

    /** Writes down speech with the online service [recognizerId] from now on; null hears it on the device. */
    fun chooseRecognizer(recognizerId: String?) {
        mutableState.update { it.copy(settings = it.settings.copy(onlineRecognizer = recognizerId)) }
        persistSettings()
        recognizerId?.let(::lookUpKey)
    }

    /** Translates text with the online translator [translatorId] from now on; null translates it on the device. */
    fun chooseTranslator(translatorId: String?) {
        mutableState.update { it.copy(settings = it.settings.copy(onlineTranslator = translatorId)) }
        persistSettings()
        translatorId?.let(::lookUpKey)
    }

    /** Reads online with the model [modelId] from now on. */
    fun chooseReadingModel(modelId: String) {
        mutableState.update { it.copy(settings = it.settings.copy(readingModel = modelId)) }
        persistSettings()
    }

    /** Translates online with the model [modelId] from now on. */
    fun chooseTranslationModel(modelId: String) {
        mutableState.update { it.copy(settings = it.settings.copy(translationModel = modelId)) }
        persistSettings()
    }

    /** Stores the API key of [readerId]; [onSaved] runs once it is stored, so that the screen can drop what was typed. */
    fun saveApiKey(readerId: String, key: String, onSaved: () -> Unit) {
        scope.launch {
            when (val outcome = keyFlow.save(readerId, key)) {
                is Outcome.Success -> {
                    onSaved()
                    showNotice(Message.KeySaved)
                }
                is Outcome.Failure -> showProblem(outcome.problem)
            }
        }
    }

    fun removeApiKey(readerId: String) {
        scope.launch {
            when (val outcome = keyFlow.remove(readerId)) {
                is Outcome.Success -> showNotice(Message.KeyRemoved)
                is Outcome.Failure -> showProblem(outcome.problem)
            }
        }
    }

    /**
     * Pops one screen; Home stays, and there Back folds the options, then goes to the first tab. A photo that is being
     * looked at is dropped first, back to the preview, and a page of Settings leads to the one it was opened from. Ignored
     * while busy so a running action never finishes on a screen the user left.
     */
    fun back() {
        mutableState.update { current ->
            if (current.busy) {
                current
            } else if (current.backStack.size < 2) {
                current.goingBackOnHome()
            } else if (current.shot != null) {
                current.copy(shot = null)
            } else if (current.screen == Screen.Settings && current.settingsPages.size > 1) {
                current.copy(settingsPages = current.settingsPages.dropLast(1), notice = null)
            } else {
                current.copy(backStack = current.backStack.dropLast(1), notice = null)
            }
        }
    }

    /**
     * The system Back key: cancels a running download or recognition, closes the download dialog, otherwise goes back
     * one screen (see [AppState.handlesBack]).
     */
    fun handleBack() {
        when {
            state.value.installPrompt != null -> dismissInstall()
            state.value.replacePrompt != null -> dismissReplace()
            state.value.consentPrompt != null -> dismissConsent()
            state.value.activity == Activity.Recognizing || state.value.activity == Activity.Translating -> cancelRecognition()
            else -> back()
        }
    }

    fun dismissNotice() {
        mutableState.update { it.copy(notice = null) }
    }

    /** The language of the app's own texts, by its code. */
    fun setAppLanguage(code: String) {
        mutableState.update { it.copy(settings = it.settings.copy(appLanguage = code)) }
        persistSettings()
    }

    fun setTheme(theme: ThemeMode) {
        mutableState.update { it.copy(settings = it.settings.copy(theme = theme)) }
        persistSettings()
    }

    /** Asks an online reader for a corrected text, too, from the next reading on. */
    fun setCorrection(correct: Boolean) {
        mutableState.update { it.copy(settings = it.settings.copy(correctMistakes = correct)) }
        persistSettings()
    }

    /** Also preselects the language on the Home screen, so the change is visible at once. */
    fun setDefaultLanguage(language: Language?) {
        mutableState.update { it.copy(settings = it.settings.copy(defaultLanguage = language), language = language) }
        persistSettings()
    }

    /** Also preselects the target on the Home screen, so the change is visible at once; null means "do not translate". */
    fun setDefaultTarget(target: Language?) {
        mutableState.update { it.copy(settings = it.settings.copy(defaultTarget = target), target = target) }
        persistSettings()
    }

    /**
     * Applies the stored settings, unless the user has already changed one while they were being read. Kept work has the
     * languages the user chose last, and "auto-detect" is one of these choices.
     */
    private suspend fun loadSettings() {
        val loaded = settingsStore.load()
        mutableState.update { current ->
            if (settingsChanged) {
                current
            } else if (!keptWork.isNullOrEmpty()) {
                current.copy(settings = loaded)
            } else {
                current.copy(
                    settings = loaded,
                    language = current.language ?: loaded.defaultLanguage,
                    target = current.target ?: loaded.defaultTarget,
                )
            }
        }
    }

    /** Saves the current settings after the saves already queued; a failure is shown, the change stays for this run. */
    private fun persistSettings() {
        settingsChanged = true
        scope.launch {
            saveLock.withLock {
                val outcome = settingsStore.save(state.value.settings)
                if (outcome is Outcome.Failure) {
                    showProblem(outcome.problem)
                }
            }
        }
    }

    /** One reading by [reader] though the settings read on the device; the key is looked up first, the image stays if it is missing. */
    private suspend fun readOnce(reader: OnlineReader, image: Source.Image) {
        keyFlow.lookUp(reader.id)
        val key = state.value.keys[reader.id]
        if (key != KeyStatus.Stored) {
            askForKey(reader.name, key, Message.KeyNeeded(reader.name))
            return
        }

        workFlow.readOnce(reader, image)
    }

    /** Opens the page of the keys and shows [needed], or that the stored key cannot be read. */
    private fun askForKey(service: String, key: KeyStatus?, needed: Message) {
        openSettings(SettingsPage.ApiKeys)
        val unreadable = key == KeyStatus.Unreadable
        showNotice(if (unreadable) Message.KeyToEnterAgain(service) else needed)
    }

    private fun lookUpKey(serviceId: String) {
        scope.launch { keyFlow.lookUp(serviceId) }
    }

    private fun acceptPickedImage(outcome: Outcome.Success<ImageInput?>) {
        val image = outcome.value
        if (image == null) {
            return
        }

        mutableState.update { it.copy(session = it.session.copy(image = Source.Image(image))) }
    }

    private fun confirmSaved(saved: Boolean) {
        if (saved) {
            showNotice(Message.Saved)
        }
    }

    private fun showNotice(message: Message) {
        mutableState.showNotice(message)
    }

    /**
     * Starts [block] unless something is already running, after any cancelled job has really ended; returns to Idle when
     * it ends, also on cancellation, unless a newer job has taken over.
     */
    private fun launchExclusive(activity: Activity, block: suspend () -> Unit): Job? {
        val current = state.value
        // Saving needs no engine, so a text can be saved beside the batch.
        if (current.acts || (current.batchRuns && activity != Activity.Saving)) {
            return null
        }

        val waitFor = stopping
        val mine = ++generation
        mutableState.update { it.copy(activity = activity, notice = null) }
        return scope.launch {
            try {
                waitFor?.join()
                block()
            } finally {
                if (generation == mine) {
                    mutableState.update { it.copy(activity = Activity.Idle) }
                }
            }
        }
    }

    private fun suggestedFileName(inputName: String, language: Language?): String {
        val suffix = language?.let { ".${it.code}" }.orEmpty()
        return inputName.substringBeforeLast('.') + suffix + ".txt"
    }

    private inner class HelpForWork : StudioHelp {
        override suspend fun awaitEngine() {
            stopping?.join()
        }

        override fun agreeTo(serviceId: String) = this@AppController.agreeTo(serviceId)

        override fun askForKey(service: OnlineService, needed: Message) = askForKey(service.name, state.value.keys[service.id], needed)

        override fun startDownload(packs: List<ModelPack>) {
            installFlow.offer(packs, AfterInstall.Nothing)
            confirmInstall()
        }

        override suspend fun mayLoseRecording(): Boolean = recording?.mayLoseRecording() ?: true

        override suspend fun dropReplacedRecording() {
            recording?.dropReplaced()
        }
    }

    private inner class HelpForRecording(private val detector: LanguageDetector?) : RecordingHelp {
        override fun run(activity: Activity, work: suspend () -> Unit) {
            launchExclusive(activity, work)?.let { workJob = it }
        }

        override suspend fun recognize() = workFlow.recognize()

        override suspend fun detectLanguage(text: String): Language? = detector?.detect(text, state.value.languages.toSet())?.language
    }
}
