# GlyphDraft: architecture

Short on purpose. It says what is decided and what is already in code (up to M5 task 9), and lists what is open. Update it in the same pull request as any change to modules, boundaries or data locations. Reasons behind the choices are in `docs/decisions/`.

## Modules

```mermaid
graph TD
  desktopApp --> ui
  androidApp --> ui
  ui --> core
  engine --> core
  desktopApp -.-> engine
  androidApp -.-> engine
```

| Module | Targets | Holds | State |
|---|---|---|---|
| `core` | jvm, android | `Outcome` result type; `OcrEngine`, `LanguageDetector`, `Translator`, `ModelCatalog`, `ModelInstaller` and domain types (`Language`, `ImageInput`, `RecognitionResult`, `PageText`, `Translation`, `ModelPack`; a translation model is a pack with a `TranslationDirection`, decision 0013; `TranslationRoutes` plans the chain of models for a pair, decision 0014), for speech `SpeechRecognizer`, `AudioInput` (a file to open and read by position, not bytes), `SpeechProgress` and a `PackKind` on `ModelPack` that keeps speech packs out of the readers of images (decision 0033), the `ImagePicker`, `AudioPicker` and `TextSaver` seams, `ResultBridge`, `LoggingSpeechRecognizer`, stubs; for online reading `OnlineReader` (one entry of the provider list), `ApiKeyStore`, `OnlineReading` (the readers with their engines and the key store) and `SelectableOcrEngine` (on-device or the chosen online reader, no fallback; decision 0024) | in code (decision 0006); real implementations come in `engine` |
| `ui` | jvm, android | Compose Multiplatform screens (Home, Result, Settings), the first-use download dialog and the model list, and `AppController` (state holder, navigation, actions; takes the engines, `ModelCatalog` and `ModelInstaller`, offers the download of the missing packs of a read or of a translation route, and runs the translation flow, decisions 0018 and 0019; the reading mode, the consent question and the API key settings, decision 0025; audio files through `SpeechInput`, an `AudioPicker` and a `SpeechRecognizer`, decision 0036), shared by both apps | in code |
| `desktopApp` | jvm | entry point, data folder, file log, FileKit file dialogs, window icon, jpackage app image for Windows and Linux; installer metadata (name, description, icons) in `build.gradle.kts` and `icons/` | in code |
| `androidApp` | android | `MainActivity`, `MainViewModel` (composition root), system pickers, manifest, launcher icon (adaptive vector), release signing from environment variables | in code |
| `engine` | jvm, android | implementations of the engine interfaces, on the device (ONNX Runtime; Tesseract and Leptonica through JavaCPP) and online (`online/`, below): `OnnxSelfTest` (tiny model) and `TesseractSelfTest` (library load), both run at app start and logged; `OnnxNativeLibraries` and `JavaCppNativeLibraries` (desktop: native libraries into `<data>/native`); `models/`: `ModelManifest` (pinned URL, SHA-256, size per file; the paths that earlier versions used), `FileModelCatalog` (installed and outdated packs), `HttpModelInstaller` (decision 0007), `RetiredModelFiles` (removes replaced models, decision 0023), `TranslationManifest` (the 13 translation directions as packs, decision 0014), `SpeechManifest` (Whisper base and small as packs, decisions 0032 and 0033; each app says which of them is offered first, `ModelPack.preferred`: small on a computer, base on Android, decision 0041); `ocr/`: PP-OCR pipeline over `PixelImage` (`ImageDecoder`, `TextDetector`, `TextRecognizer`, `PaddleOcr`, `PaddleModels`; decisions 0008 and 0023), `PaddleReader` (keeps the sessions, picks the recognizer), `TesseractHebrewReader` (Hebrew and the Hebrew probe over JavaCPP Tesseract; decision 0010; `PageLeveller` turns a tilted page level first, decision 0044) and `OnDeviceOcrEngine`, the `OcrEngine` that routes between packs and Hebrew (decision 0009), with `ReadQuality` (the `RecognitionResult.lowQuality` verdict, decision 0011); `language/`: `TextLanguageDetector` (script, then Latin word markers; shared code, no model); `layout/` (shared code, decision 0021): `PageLayout` decides from the places of the lines which breaks only wrap a paragraph (`LineJoiner` joins those) and where the gaps between blocks are, from the lines either reader gives (`PageTilt` levels the PP-OCR boxes, for the rows of `ReadingOrder` and for the layout); `translation/` (shared code, decision 0012): `TextSegmenter` cuts a text into paragraphs, lines and sentences and `SegmentedText.join` rebuilds the layout from the translated sentences, `UnigramTokenizer` (behind `SubwordTokenizer`) with `MarianVocabularyReader` reads the OPUS-MT `vocab.json` and `tokenizer.json` through a small `JsonReader`; `OnDeviceTranslator` is the `Translator` (segments, runs the route one direction at a time, closes the previous model before opening the next; decision 0015) over `DirectionTranslator`, `MarianConfigReader` and a `DirectionSource`; `OnnxDirectionSource`, `OnnxSentenceModel` and the two greedy decoders (with and without key/value cache) are the ONNX Runtime part (jvm and android); `OnDeviceEngine` (the wiring of all of the above: one catalog of the reading packs, the two speech packs and the 13 translation packs, installer, `OcrEngine`, `SpeechRecognizer`, `Translator`; both apps build it with the platform's image and audio decoders and pass these to `AppController`; decisions 0017 and 0036), `AndroidImageDecoder` (BitmapFactory) and `log/FileLog`; `online/` (decision 0024): `OnlineReaderList`, `AnthropicOcrEngine` (plain HTTP to the Claude API through `HttpPoster`, `ClaudeMessages`; `JpegEncoder` per platform; running text by `layout/UnplacedLayout`); `keys/`: `FileApiKeyStore` with `OwnerOnlyKeyProtection` (desktop) and `KeystoreKeyProtection` (Android); `onlineReading` (the wiring of the online engines and the key store; both apps call it); `speech/` (decisions 0034 and 0035): `AudioDecoder` opens an `AudioInput` as `AudioSamples` (16 kHz mono in pieces); `JvmAudioDecoder` (WAV through `javax.sound`, MPEG-1 MP3 through `javamp3` fed whole frames by `Mp3FrameStream`) and `AndroidAudioDecoder` (`MediaExtractor`, `MediaCodec`) give a `PcmSource`, `ResampledSamples` and `Resampler` (shared) do the rest; `fileAudioInput`. Recognition: `OnDeviceSpeechRecognizer` (picks the installed model, loads it for one file) over shared code, `WhisperTranscriber` (`SpeechSegmenter` cuts the audio into windows, `SkippedSpeechReader` reads again a window that gave too little text (decision 0038), `WindowReader` reads one with `MelSpectrogram`, `WhisperVocabulary`, `TimestampRules` and `RepetitionGuard`, after the sentence of `LanguagePrompts` that asks for simplified characters and punctuation (decision 0040), `Transcript` joins them) and the `WhisperNetwork` seam, which `OnnxWhisperNetwork` implements; `onnx/MergedDecoderRun` (the key/value cache of a merged decoder) is used by it and by the translation decoder | in code (M2, M3, M4; M5 audio and speech recognition) |

Rules: `core` has no UI or platform API. `ui` and `engine` depend only on `core`, never on each other. The two app modules are the composition roots: they create the engines and pass them to the UI (dotted arrows). Nothing else constructs an engine, with one exception: `AppController` wraps the on-device engine and the online ones in `SelectableOcrEngine` (`core`), because it holds the setting that chooses between them (decision 0025).

## Engine boundary (the part that must stay swappable)

The engine interfaces live in `core`, one per capability: text from an image (`OcrEngine`), language detection (`LanguageDetector`), translation (`Translator`), speech to text (`SpeechRecognizer`: `OnDeviceSpeechRecognizer` in `engine`). The first three are fixed (decisions 0006 and 0013), the fourth is decision 0033. Beside them sit `ModelCatalog` (which model packs exist, which are installed, so which languages work offline) and `ModelInstaller` (download a pack with progress, cancellable). Rules for all of them:

- Calls are suspending and return `Outcome<T>`: failure is a value with a message, not an exception. Long work is cancellable.
- Inputs are plain data (encoded image bytes or an audio file to open, an optional language hint), never a platform class; the engine decodes the input itself.
- On-device is the default (decision 0001). An online reader is a second implementation of `OcrEngine`, chosen in the settings through `SelectableOcrEngine` (decisions 0024 and 0025).

## Data flow (M2 read, M3 translation, M4 handwriting and online reading)

```
UI: pick image (+ optional language)
  -> view model
  -> OcrEngine.recognize(image, languageHint?)   -> text (the lines of the page) and runningText (wrapped lines joined)
  -> LanguageDetector.detect(text)                 (only when no hint was given)
  -> UI: show text and detected language, copy / save
```
With an online reader chosen (decisions 0024 and 0025), no reading model is offered; before the first image goes to a reader the user is asked, and `recognize` goes to its engine instead: the image is shrunk and sent as a JPEG without metadata, and the answer is the text, from which the running text and the language are judged. With correction on (decision 0026) the same request asks for a corrected text too (`RecognitionResult.corrected`); the screen switches between the two, and translation, copy and save use the one shown (`AppState.shownText`).

Translation (M3, in code) comes after this chain, when a target language is chosen (before the read, or later from the Result screen):

```
UI: target language
  -> catalog.packsForRoute(from, to)               (models of the route; missing ones are offered with the total size)
  -> Translator.translate(runningText, from, to)    -> Translation(text, from, to, route)
       OnDeviceTranslator: segment into paragraphs, lines and sentences -> per step of the route (en and ru are hubs):
       open the model of one direction, translate every sentence, close it -> rejoin the layout
       (e-mail addresses and web links never reach a model: AddressShield, decision 0020;
        a sentence in capitals reaches it in normal letter case: Capitals, decision 0028)
  -> UI: switch Translation / Original, copy / save of what is shown
```
The language that goes in as `from` is the one the read found (or the one the user chose); a target equal to it is not translated, and a text that looks wrong is translated only when the user asks. `FixtureImageTranslationTest` (printed fixtures) and `HandwritingTranslationTest` (handwriting fixtures, decision 0027) run this chain from image to translation with the real models. Handwriting has no path of its own: the same PP-OCR and Tesseract readers take it (decisions 0022 and 0023). Audio is the second input (M5, decision 0036): the user picks a file, `SpeechRecognizer.recognize` takes the place of the reader (its audio comes from `AudioDecoder` in pieces and is read in windows of 30 s at most, so a long file is never in memory) and reports its progress; the text then goes the same way, translation included (`FixtureSpeechTranslationTest` runs the speech fixtures from audio to translation with the real models, decision 0039). Speech is recognized on the device only: no audio leaves it, and no copy of it is written. M6 adds a camera as a third source of images: `ui` has the seam (`Screen.Camera`, `AppController.openCamera`, `photoTaken`, `cameraFailed`, the `CameraSlot` that `App` draws on that screen, `offersCamera` as a constructor flag), and a host that has a camera supplies the slot; the photo is an `ImageInput` and goes the image way (decision 0043). On Android the slot is `CameraScreen` in `androidApp` (CameraX: permission flow in `CameraAccess`, preview and shutter in `CameraPreview`); the photo is a JPEG with EXIF taken into a memory stream, never written to a file, and `MainViewModel` sets `offersCamera` from `FEATURE_CAMERA_ANY`.

## Platform-specific code

Shared by default. Platform code is limited to what the OS dictates: picking a file or image, camera and permissions (M6), the data folder and log file, and packaging. It sits in the app modules behind small interfaces in `core` (`ImagePicker`, `AudioPicker`, `TextSaver`); decided in M1: interfaces, not `expect`/`actual`, for anything the apps own. `expect`/`actual` is used only for small UI-internal details in `ui` (clipboard entry, desktop scrollbar).

On Android the system pickers answer through callbacks of the activity, which is destroyed on rotation. `ResultBridge` (in `core`) turns such a callback into a suspending call that outlives the activity; `MainViewModel` owns the bridges and the `AppController`, so state and a pending picker survive rotation. Desktop dialogs are suspending (FileKit) and need no bridge.

## Data, logs and models

- **Desktop (in code):** data folder is `GLYPHDRAFT_DATA_DIR` if set (tests and smoke tests use it), else `%APPDATA%\GlyphDraft` on Windows, `$XDG_DATA_HOME/glyphdraft` or `~/.local/share/glyphdraft` on Linux. Log: `<data>/logs/glyphdraft.log`.
- **Last folder (desktop file dialogs):** `<data>/last-folder.txt` holds one line, the folder of the last chosen file; the dialogs start there. Not read when the folder no longer exists.
- **Settings (in code):** `<data>/settings.properties` (both apps): `theme` (System, Light, Dark) `defaultLanguage` (ISO code, absent = auto-detect) and `defaultTarget` (ISO code, absent = no translation), `onlineReader` (id from the provider list, absent = read on the device), `onlineConsents` (ids of the readers the user agreed to send images to, comma-separated), `correctMistakes` (`true`, absent = no corrected text). `SettingsStore` is in `core`, `FileSettingsStore` in `engine`; `AppController` loads at start and saves after each change, unknown keys and values are ignored, a failed save is shown as a notice. Written through a `.tmp` file and a move.
- **API keys (in code, M4 tasks 8 and 9; set in Settings):** `<data>/keys.properties`, one line per online reader. Desktop: not encrypted, readable by its owner only. Android: encrypted with a secret of the Android Keystore. Never logged (decision 0024).
- **Android (in code):** data folder is the app-private `filesDir`; log `logs/glyphdraft.log` (and logcat), models in `models/`. Images, audio and saved text go through the system pickers (no storage permission); the app keeps no copy.
- **ONNX Runtime natives (desktop, in code):** `<data>/native/` holds `onnxruntime.dll` or `libonnxruntime.so` and the JNI library, copied from the jar on first start (see `CLAUDE.md` for why not the temp folder). On Android the AAR's libraries are loaded from the APK (`arm64-v8a`, `x86_64`).
- **Models (in code, M2 tasks 4 and 8b):** `<data>/models/<pack folders>` (`ppocrv6/...` and `ppocrv5/eslav`, `tessdata/...`, and `mt/<from>-<to>/` for each translation direction, 113 to 149 MB, `he-en` 370 MB; `speech/base` and `speech/small`, 78 and 250 MB), downloaded on first use with progress and a SHA-256 check, a file renamed into place only after the check; never committed or bundled. Offline after the first download. At start both apps delete the model files that this version replaced; those that tell that a pack needs its new download stay until it is installed (decision 0023). Android has the `INTERNET` permission for this and for the online reader, and `CAMERA` (asked when the camera screen opens; the camera is not a required feature), nothing else; its data folder is `filesDir`.
- **Outside the data folder (desktop, known):** on Windows Skiko unpacks about 24 MB into `~/.skiko` (the Linux package did not create it in a WSL check, 2026-11-22); ONNX Runtime makes an empty `onnxruntime-java*` folder in the system temp folder and removes it on a normal exit. The README privacy section lists both.

## Build and release (summary)

One script, `scripts/build.ps1`, is run by CI and locally: license check, build with warnings as errors, tests, package, checksums, smoke test. Windows zip and Linux tar.gz come from the jpackage app image (built on their own OS); the Android APK from `assembleRelease`, signed with the release key on `v*` tags and manual runs (`docs/release-signing.md`), with the debug key otherwise. The icons are drawn by `scripts/icons/GenerateIcons.java` (desktop PNG and ICO) and by hand in `androidApp/src/main/res` (same geometry). Details: `CLAUDE.md`, `.github/workflows/`.

## Open, to be decided

- Moving Skiko's unpacked library into the data folder (not done; see Data section).
