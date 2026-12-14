package com.glyphdraft.ui.state

import com.glyphdraft.core.AudioInput
import com.glyphdraft.core.ImageInput
import com.glyphdraft.core.ImagePicker
import com.glyphdraft.core.Language
import com.glyphdraft.core.ModelCatalog
import com.glyphdraft.core.ModelInstaller
import com.glyphdraft.core.ModelPack
import com.glyphdraft.core.OcrEngine
import com.glyphdraft.core.OnlineReader
import com.glyphdraft.core.OnlineReading
import com.glyphdraft.core.OnlineRecognizer
import com.glyphdraft.core.OnlineTranslation
import com.glyphdraft.core.Outcome
import com.glyphdraft.core.PackKind
import com.glyphdraft.core.RecognitionResult
import com.glyphdraft.core.SelectableOcrEngine
import com.glyphdraft.core.SelectableTranslator
import com.glyphdraft.core.SettingsStore
import com.glyphdraft.core.TextSaver
import com.glyphdraft.core.ThemeMode
import com.glyphdraft.core.Translator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds the screen state and runs the user's actions. Not tied to any UI framework or lifecycle library.
 * Call it from one thread (the UI thread); [scope] decides where the work runs, the engines are suspending.
 *
 * [onDevice] reads unless the settings name one of the [online] readers, and [translator] translates unless they name one
 * of the [onlineTranslation] translators. The choice is taken from the state, so that it is what the screen shows even
 * when it could not be saved. With [speech] the app takes audio files too; speech is heard on the device unless the
 * settings name one of its online services, which gets no audio before the user agreed. Its text is translated like that
 * of an image, with a consent of its own before it first goes online.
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
            ),
        )
    private val engine = SelectableOcrEngine(onDevice, online.engines) { mutableState.value.nextReading }
    private val translating = SelectableTranslator(translator, onlineTranslation.engines) { mutableState.value.nextTranslating }
    private val installFlow = InstallFlow(mutableState, catalog, installer)
    private val keyFlow = ApiKeyFlow(mutableState, online.keys)
    private val speechFlow = speech?.let { SpeechFlow(mutableState, it) }
    private val saveLock = Mutex()
    private var workJob: Job? = null

    /** Ends when every cancelled job has really ended; the next job waits for it before it starts its work. */
    private var stopping: Job? = null

    /** Number of the latest job; a job that was overtaken (cancelled, then replaced) must not reset the activity. */
    private var generation = 0
    private var settingsChanged = false

    val state: StateFlow<AppState> = mutableState.asStateFlow()

    init {
        scope.launch { loadSettings() }
    }

    fun pickImage() {
        launchExclusive(Activity.Picking) {
            when (val outcome = picker.pick()) {
                is Outcome.Success -> acceptPickedImage(outcome)
                is Outcome.Failure -> showNotice(outcome.message, isError = true)
            }
        }
    }

    /**
     * Opens the camera screen, where the host's camera takes the photo (see [photoTaken]): from Home with an image as
     * the input, or from a doubted Result of a photo to take it again; only when the app has a camera and nothing runs.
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

    /** The photo on the camera screen becomes the image to read, like a picked one; the app goes to Home. */
    fun usePhoto() {
        updateOnCameraScreen { current ->
            val photo = current.shot
            if (photo == null) {
                current
            } else {
                current.copy(
                    image = photo,
                    imageIsPhoto = true,
                    shot = null,
                    result = null,
                    translation = null,
                    backStack = listOf(Screen.Home),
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
    fun cameraFailed(message: String) {
        updateOnCameraScreen { it.copy(shot = null, backStack = it.backStack.dropLast(1), notice = Notice(message, isError = true)) }
    }

    /** Applies [change] while the camera screen shows; a late report of a closed camera changes nothing. */
    private fun updateOnCameraScreen(change: (AppState) -> AppState) {
        mutableState.update { current -> if (current.screen == Screen.Camera) change(current) else current }
    }

    /** Takes the next text from an image or from audio. The result of the other kind goes, both chosen files stay. */
    fun chooseInput(kind: InputKind) {
        mutableState.update { current ->
            val refused = current.busy || current.asking || (kind == InputKind.Audio && !current.offersAudio)
            if (refused || current.inputKind == kind) {
                current
            } else {
                current.copy(inputKind = kind, result = null, translation = null, notice = null)
            }
        }
    }

    fun pickAudio() {
        val flow = speechFlow ?: return
        launchExclusive(Activity.Picking) {
            val outcome = flow.pick()
            if (outcome is Outcome.Failure) {
                showNotice(outcome.message, isError = true)
            }
        }
    }

    fun selectLanguage(language: Language?) {
        mutableState.update { it.copy(language = language) }
    }

    /** The language to translate the next result into; null means "do not translate". Does not translate by itself, see [translate]. */
    fun selectTarget(target: Language?) {
        mutableState.update { current -> current.copy(target = target, translation = current.translation?.takeIf { it.to == target }) }
    }

    /**
     * Reads the chosen image, or writes down the chosen audio, then translates the text when a target is chosen. On the
     * device it offers the download of the models for the language first when they are not installed; reading or hearing
     * online needs none, but asks for the user's consent before the first upload to a service.
     */
    fun recognize() {
        val current = state.value
        if (!current.canRecognize) {
            return
        }

        val needed = packsNeeded(current)
        if (needed.isNotEmpty()) {
            installFlow.offer(needed, AfterInstall.Recognize)
            return
        }

        workJob = launchExclusive(Activity.Recognizing) { recognizeChosen() }
    }

    private fun packsNeeded(current: AppState): List<ModelPack> =
        when {
            current.takesAudio && current.hearsOnline -> emptyList()
            current.takesAudio -> installFlow.speechPacksNeededFor(current.language)
            current.readsOnline -> emptyList()
            else -> installFlow.packsNeededFor(current.language)
        }

    private suspend fun recognizeChosen() {
        val current = state.value
        if (current.takesAudio) {
            current.audio?.let { listen(it) }
        } else {
            current.image?.let { read(it) }
        }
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

        installFlow.offer(current.missingReadingPacks, AfterInstall.Recognize)
    }

    /**
     * Reads the image once more with [AppState.hintReader], from the hint of a doubted reading on the device (decision
     * 0031); the settings stay as they are. Without a stored key it opens Settings, where the key can be entered; without
     * the user's consent the usual question comes first.
     */
    fun readOnline() {
        val current = state.value
        // After the consent question it is the reader that was asked about.
        val reader = current.onceReader ?: current.hintReader
        val image = current.image
        if (reader == null || image == null || !current.canReadOnline || current.busy || current.asking) {
            return
        }

        workJob = launchExclusive(Activity.Recognizing) { readOnce(reader, image) }
    }

    /** The user agreed that images are sent to the reader that was asked about; the reading goes on. */
    fun confirmConsent() {
        val reader = state.value.consentPrompt
        if (reader == null) {
            return
        }

        mutableState.update {
            it.copy(consentPrompt = null, settings = it.settings.copy(onlineConsents = it.settings.onlineConsents + reader.id))
        }
        persistSettings()
        if (state.value.onceReader != null) {
            readOnline()
        } else {
            recognize()
        }
    }

    /** The user did not agree: nothing is sent, and the next reading asks again. */
    fun dismissConsent() {
        mutableState.update { it.copy(consentPrompt = null, onceReader = null) }
    }

    /** The user agreed that audio is sent to the service that was asked about; the audio is written down. */
    fun confirmRecognitionConsent() {
        val recognizer = state.value.recognitionConsentPrompt
        if (recognizer == null) {
            return
        }

        mutableState.update {
            val agreed = it.settings.recognitionConsents + recognizer.id
            it.copy(recognitionConsentPrompt = null, settings = it.settings.copy(recognitionConsents = agreed))
        }
        persistSettings()
        recognize()
    }

    /** The user did not agree: nothing is sent, and the next recognition asks again. */
    fun dismissRecognitionConsent() {
        mutableState.update { it.copy(recognitionConsentPrompt = null) }
    }

    /** The user agreed that text is sent to the translator that was asked about; the translation goes on. */
    fun confirmTranslationConsent() {
        val translator = state.value.translationConsentPrompt
        if (translator == null) {
            return
        }

        mutableState.update { it.copy(translationConsentPrompt = null, settings = it.agreedToTranslate(translator.id)) }
        persistSettings()
        translate()
    }

    /** The user did not agree: nothing is sent, the text stays as it is, and the next translation asks again. */
    fun dismissTranslationConsent() {
        mutableState.update {
            it.copy(translationConsentPrompt = null, notice = Notice("Nothing was sent, so the text was not translated.", isError = false))
        }
    }

    /**
     * Translates the current result into the chosen target (also after the target was changed on the Result screen);
     * offers the download of the models of the route first, with their total size. An online translator needs no models,
     * but asks for the user's consent before the first text is sent to it.
     */
    fun translate() {
        val result = state.value.result
        val target = state.value.target
        if (result == null || target == null || !state.value.canTranslate) {
            return
        }

        workJob = launchExclusive(Activity.Translating) { translateResult(result, target) }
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
            is Outcome.Failure -> showNotice(outcome.message, isError = true)
            is Outcome.Success -> {
                forgetSpeechChoice(pack)
                showNotice("Removed ${pack.displayName}.", isError = false)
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
        val result = state.value.result
        val target = state.value.target
        if (then == AfterInstall.Recognize && state.value.inputName != null) {
            mutableState.update { it.copy(activity = Activity.Recognizing) }
            recognizeChosen()
        }

        if (then == AfterInstall.Translate && result != null && target != null) {
            runTranslation(result, target)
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

    /** A job that ends when [earlier] and [cancelled] have both ended. */
    private fun stoppedAfter(earlier: Job?, cancelled: Job?): Job =
        scope.launch {
            earlier?.join()
            cancelled?.join()
        }

    /**
     * Shows the text of the result as written, or the corrected one. A translation was made from the other text, so it
     * goes. Ignored while busy: a running translation is of the text on the screen.
     */
    fun showAsWritten(asWritten: Boolean) {
        mutableState.update { current ->
            if (current.busy || current.showsAsWritten == asWritten) {
                current
            } else {
                current.copy(showsAsWritten = asWritten, translation = null)
            }
        }
    }

    /** Saves the shown text, or the translation when [translated] is set and there is one (`scan.de.txt`). */
    fun saveResult(translated: Boolean = false) {
        val shown = state.value.shownText
        val inputName = state.value.inputName
        if (shown == null || inputName == null) {
            return
        }

        val translation = state.value.translation.takeIf { translated }
        val text = translation?.text ?: shown.text
        launchExclusive(Activity.Saving) {
            when (val outcome = saver.save(suggestedFileName(inputName, translation?.to), text)) {
                is Outcome.Success -> confirmSaved(outcome.value)
                is Outcome.Failure -> showNotice(outcome.message, isError = true)
            }
        }
    }

    fun showCopied() {
        showNotice("Copied to the clipboard.", isError = false)
    }

    fun openSettings() {
        navigateTo(Screen.Settings)
        lookUpKeys()
    }

    /** Reads images with the online reader [readerId] from now on; null reads them on the device. */
    fun chooseReader(readerId: String?) {
        mutableState.update { it.copy(settings = it.settings.copy(onlineReader = readerId)) }
        persistSettings()
        lookUpKeys()
    }

    /** Writes down speech with the online service [recognizerId] from now on; null hears it on the device. */
    fun chooseRecognizer(recognizerId: String?) {
        mutableState.update { it.copy(settings = it.settings.copy(onlineRecognizer = recognizerId)) }
        persistSettings()
        lookUpKeys()
    }

    /** Translates text with the online translator [translatorId] from now on; null translates it on the device. */
    fun chooseTranslator(translatorId: String?) {
        mutableState.update { it.copy(settings = it.settings.copy(onlineTranslator = translatorId)) }
        persistSettings()
        lookUpKeys()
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
                    showNotice("API key saved.", isError = false)
                }
                is Outcome.Failure -> showNotice(outcome.message, isError = true)
            }
        }
    }

    fun removeApiKey(readerId: String) {
        scope.launch {
            when (val outcome = keyFlow.remove(readerId)) {
                is Outcome.Success -> showNotice("API key removed.", isError = false)
                is Outcome.Failure -> showNotice(outcome.message, isError = true)
            }
        }
    }

    /**
     * Pops one screen; Home stays. A photo that is being looked at is dropped first, back to the preview. Ignored while
     * busy so a running action never finishes on a screen the user left.
     */
    fun back() {
        mutableState.update { current ->
            if (current.busy || current.backStack.size < 2) {
                current
            } else if (current.shot != null) {
                current.copy(shot = null)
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
            state.value.consentPrompt != null -> dismissConsent()
            state.value.recognitionConsentPrompt != null -> dismissRecognitionConsent()
            state.value.translationConsentPrompt != null -> dismissTranslationConsent()
            state.value.activity == Activity.Recognizing || state.value.activity == Activity.Translating -> cancelRecognition()
            else -> back()
        }
    }

    fun dismissNotice() {
        mutableState.update { it.copy(notice = null) }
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

    /** Applies the stored settings, unless the user has already changed one while they were being read. */
    private suspend fun loadSettings() {
        val loaded = settingsStore.load()
        mutableState.update { current ->
            if (settingsChanged) {
                current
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
                    showNotice(outcome.message, isError = true)
                }
            }
        }
    }

    private suspend fun read(image: ImageInput) {
        // The one gate before an image can leave the device. Nothing suspends between it and the engine's choice of reader.
        val unasked = state.value.readerWithoutConsent
        if (unasked != null) {
            mutableState.update { it.copy(consentPrompt = unasked) }
            return
        }

        val current = state.value
        val reader = current.nextReader
        when (val outcome = engine.recognize(image, current.language, current.settings.correctMistakes)) {
            is Outcome.Success -> readSucceeded(outcome.value, reader)
            is Outcome.Failure -> showNotice(outcome.message, isError = true)
        }
    }

    private suspend fun listen(audio: AudioInput) {
        val flow = speechFlow ?: return
        // The one gate before audio can leave the device. Nothing suspends between it and the choice of the recognizer.
        val unasked = state.value.recognizerWithoutConsent
        if (unasked != null) {
            mutableState.update { it.copy(recognitionConsentPrompt = unasked) }
            return
        }

        val recognizer = state.value.chosenRecognizer
        when (val outcome = flow.recognize(audio)) {
            is Outcome.Success -> heard(outcome.value, audio.name, recognizer)
            is Outcome.Failure -> showNotice(outcome.message, isError = true)
        }
    }

    /** Audio without speech gives no text, and its language is then a guess, so there is no result to show. */
    private suspend fun heard(result: RecognitionResult, name: String, recognizer: OnlineRecognizer?) {
        if (result.text.isBlank()) {
            showNotice("No speech was heard in $name.", isError = false)
            return
        }

        readSucceeded(result, heardBy = recognizer)
    }

    /** One reading by [reader] though the settings read on the device; the key is looked up first, the image stays if it is missing. */
    private suspend fun readOnce(reader: OnlineReader, image: ImageInput) {
        keyFlow.lookUp(reader.id)
        val key = state.value.keys[reader.id]
        if (key != KeyStatus.Stored) {
            askForKey(reader, key)
            return
        }

        mutableState.update { it.copy(onceReader = reader) }
        try {
            read(image)
        } finally {
            // While the consent is asked, confirmConsent still has to know that this was a one-time reading.
            mutableState.update { if (it.consentPrompt == null) it.copy(onceReader = null) else it }
        }
    }

    private fun askForKey(reader: OnlineReader, key: KeyStatus?) {
        navigateTo(Screen.Settings)
        val text =
            if (key == KeyStatus.Unreadable) {
                "The stored key of ${reader.name} cannot be read. Enter it again, then go back and read again."
            } else {
                "Reading online needs your own key for ${reader.name}. Enter it below, then go back and read again."
            }
        showNotice(text, isError = false)
    }

    /**
     * Shows the text, then translates it when a target is chosen and the engine trusts what it read. [readBy] is the
     * online reader of an image and [heardBy] the online service that wrote down audio, if any.
     */
    private suspend fun readSucceeded(result: RecognitionResult, readBy: OnlineReader? = null, heardBy: OnlineRecognizer? = null) {
        // The hint of a doubted reading names a reader that has a key, so the keys are looked up before it shows.
        if (result.lowQuality && !state.value.readsOnline && !state.value.takesAudio) {
            state.value.onlineReaders.forEach { keyFlow.lookUp(it.id) }
        }

        showResult(result, readBy, heardBy)
        val target = state.value.target
        if (target != null && !result.lowQuality) {
            translateResult(result, target)
        }
    }

    /**
     * Translates [result] into [target]: says so when nothing is to do, offers the missing models, else runs the route.
     * An online translator takes every pair and needs no models.
     */
    private suspend fun translateResult(result: RecognitionResult, target: Language) {
        if (result.language == target) {
            showNotice("The text is already in ${target.displayName}.", isError = false)
            return
        }

        if (state.value.translatesOnline) {
            runTranslation(result, target)
            return
        }

        val missing = installFlow.packsNeededForTranslation(result.language, target)
        when {
            missing == null ->
                showNotice("There is no translation from ${result.language.displayName} to ${target.displayName}.", isError = true)

            missing.isNotEmpty() -> installFlow.offer(missing, AfterInstall.Translate)
            else -> runTranslation(result, target)
        }
    }

    private suspend fun runTranslation(result: RecognitionResult, target: Language) {
        // The one gate before text can leave the device. Nothing suspends between it and the engine's choice of translator.
        val unasked = state.value.translatorWithoutConsent
        if (unasked != null) {
            mutableState.update { it.copy(translationConsentPrompt = unasked) }
            return
        }

        mutableState.update { it.copy(activity = Activity.Translating, translation = null) }
        val shown = state.value.shownText ?: result.asWritten
        when (val outcome = translating.translate(shown.runningText, result.language, target)) {
            is Outcome.Success -> mutableState.update { it.copy(translation = outcome.value) }
            is Outcome.Failure -> showNotice(outcome.message, isError = true)
        }
    }

    private fun lookUpKeys() {
        // Reading on the device, the hint offers a reader that has a key (decision 0031), so each of them is looked up.
        val current = state.value
        val readerIds = current.settings.onlineReader?.let(::listOf) ?: current.onlineReaders.map { it.id }
        val ids = readerIds + listOfNotNull(current.settings.onlineTranslator, current.settings.onlineRecognizer)
        for (id in ids.distinct()) {
            scope.launch { keyFlow.lookUp(id) }
        }
    }

    private fun acceptPickedImage(outcome: Outcome.Success<ImageInput?>) {
        val image = outcome.value
        if (image == null) {
            return
        }

        mutableState.update { it.copy(image = image, imageIsPhoto = false, result = null, translation = null) }
    }

    private fun navigateTo(screen: Screen) {
        mutableState.update { current ->
            if (current.screen == screen) {
                current
            } else {
                current.copy(backStack = current.backStack + screen, notice = null)
            }
        }
    }

    private fun showResult(result: RecognitionResult, readBy: OnlineReader?, heardBy: OnlineRecognizer?) {
        // A second reading from the Result screen (the hints) replaces the result there instead of stacking a second screen.
        mutableState.update {
            val stack = if (it.screen == Screen.Result) it.backStack else it.backStack + Screen.Result
            it.copy(result = result, readBy = readBy, heardBy = heardBy, showsAsWritten = false, translation = null, backStack = stack)
        }
    }

    private fun confirmSaved(saved: Boolean) {
        if (saved) {
            showNotice("Saved.", isError = false)
        }
    }

    private fun showNotice(text: String, isError: Boolean) {
        mutableState.update { it.copy(notice = Notice(text, isError)) }
    }

    /**
     * Starts [block] unless something is already running, after any cancelled job has really ended; returns to Idle when
     * it ends, also on cancellation, unless a newer job has taken over.
     */
    private fun launchExclusive(activity: Activity, block: suspend () -> Unit): Job? {
        if (state.value.busy) {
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
}
