# GlyphDraft

AI-powered media translator: image of print or handwriting or an audio file (on Android also a camera photo) in, text out, optionally translated. Kotlin Multiplatform app for Windows, Linux and Android. Name cleared 2026-11-13 (docs/decisions/0001-scope-and-name.md).

Your global rules in `~/.claude` (language, code quality, tests, commits, reviews) apply. This file only adds what is specific to this repository.

## Layout

```
core/        KMP library (jvm + android): Outcome result wrapper; later the engine interfaces (OcrEngine, LanguageDetector, ...). No UI, no platform code.
ui/          KMP library (jvm + android): Compose Multiplatform screens (App.kt).
desktopApp/  JVM application (Windows, Linux): main, data folder, file log, jpackage app image, icons (`icons/`).
androidApp/  Android application: MainActivity, camera screen (CameraX), manifest, icon resources, signing.
engine/      KMP library (jvm + android): implementations of the interfaces: reading, speech recognition (`speech/`) and translation on the device (ONNX Runtime, Tesseract), the online reader (`online/`), API keys, settings, models.
config/      allowed-licenses.json (license allow-list for `checkLicense`)
scripts/     build.ps1 (the one build script for CI and local) + Common/Checksums/Package/Smoke.ps1, smoke-android.sh, icons/GenerateIcons.java, fixtures/PrepareHandwriting.java (the only way a photo enters the handwriting and photo fixtures), fixtures/AddGlare.java (the synthetic glare photos), fixtures/PrepareSpeech.java (the only way a clip enters the speech fixtures)
docs/        status.md, plan.md, brief.md, decisions/
```

## Commands

```
.\gradlew jvmTest :desktopApp:test       # desktop-side tests (core, ui, desktopApp)
.\gradlew testAndroidHostTest            # the same shared code tested as Android host tests
.\gradlew :core:jvmTest --tests "*OutcomeTest*"   # one test class
.\gradlew :desktopApp:run                # run the desktop app
.\gradlew checkLicense                   # dependency license check (all modules)
.\scripts\build.ps1                      # CI-equivalent: licenses, build, test, package, checksums, smoke (host OS)
.\scripts\build.ps1 -Target android      # APK; then bash scripts/smoke-android.sh with an emulator running
```

Version lives only in `gradle.properties` (`appVersion`). Packages land in `dist/`.

## Rules

- Language: Kotlin (K2), Gradle Kotlin DSL, version catalog in `gradle/libs.versions.toml`. Dependencies direction: `ui`, `engine` -> `core`; apps -> all. `core` never references a UI or platform API.
- Engines sit behind interfaces in `core`; the app picks an engine in the composition root from settings. Never call an engine class from the UI directly.
- Errors are `Result` values (`core`), not exceptions; a failure that the user can see is a `Problem` with its text in `MessageTexts.kt` or `EngineProblemTexts.kt` (decision 0065). The names of languages and model packs and what is said about an online service are facts too (`PackName`, `ServiceFact`), worded by `Names.kt` and `ServiceTexts.kt` (decision 0066); `Language.displayName` is English, for prompts and logs only. Coroutines for all I/O; no blocking calls on the main thread.
- Commit messages and PR descriptions: no `Co-Authored-By` and no "Generated with Claude Code" line (owner rule; overrides defaults). `.claude/settings.json` sets `attribution` to empty so Claude Code does not add them.
- Commits: Conventional Commits, `type(scope): summary`, one logical change per commit. Commit per task, not per milestone.
- Tests run on every target OS in CI. Coverage is a warning, never a gate. A flaky check gets one retry in its script (logged) and an issue; fix it before the next milestone.
- One task per pull request, about 800 changed lines or fewer (tests and generated files not counted).
- A problem that passes about 60 tool calls with no result: stop, write what was learned to `docs/spikes/<name>.md`, and recommend that the user start a fresh session.
- Do not write files outside the data folder. Its location: `GLYPHDRAFT_DATA_DIR` if set (smoke tests use this), else the per-OS app data folder. Logs go to `<data>/logs/`, ONNX Runtime natives to `<data>/native/`. Known exceptions: ONNX Runtime makes an empty `onnxruntime-java*` folder in the system temp folder (it removes it on normal exit; a forced kill leaves it); on Windows Skiko unpacks into `~/.skiko` (see Gotchas); on Android CameraX passes each photo through a temporary file in the app's cache and deletes it (decision 0043).

## Git and CI

- `main` is protected: work on a branch, open a pull request, merge when all checks are green. Claude commits, pushes and opens the PR when told; the owner says when to merge.
- CI (`.github/workflows/ci.yml`): jobs `build-windows` (windows-2022), `build-linux` (ubuntu-24.04, Xvfb smoke test), `build-android` (ubuntu-24.04, emulator smoke test). Each runs `scripts/build.ps1`. Packages are uploaded from `main` and from `v*` tags.
- Release: `/release <version>`. The owner pushes the `v*` tag and publishes the draft; Claude never does. Windows and Linux packages are unsigned (decision 0001). The Android APK of a `v*` tag or a manual run is signed with the release key from the `ANDROID_*` secrets and the run fails without it (`docs/release-signing.md`, decision 0002); other runs use the debug key. Claude never handles the key.

## Environment

- Windows 10 Pro. Default shell PowerShell 5.1; Git Bash available. `pwsh` (7) is NOT installed locally but is on CI runners: keep scripts compatible with both.
- Installed: git 2.33, gh 2.103, node 26, python 3.12, JDK 21 (Temurin, `JAVA_HOME` set), Android Studio Rabbit 2 with SDK platform 37 / build-tools 36 at `C:\Users\Admin\AppData\Local\Android\Sdk`, AVD `Medium_Phone_API_37.0`. No system-wide Gradle (use `gradlew`). `local.properties` (git-ignored) holds `sdk.dir` with forward slashes. Linux builds are verified by CI only. WSL not checked.
- Start the emulator headless: `emulator -avd Medium_Phone_API_37.0 -no-window -no-audio -no-snapshot` (a start from the quickboot snapshot once froze); `adb` is in `platform-tools` (not on PATH), put a `timeout` on every `adb` call, and run `adb shell sync` before `adb emu kill`.
- After an install, refresh PATH in the session with `. .\scripts\env.ps1`.
- Do not install software; give the user the install steps.

## Gotchas

- Edit files with the Edit and Write tools, never with shell heredocs (quoting breaks on Windows). Run Gradle and PowerShell scripts in PowerShell, not Git Bash.
- Never delete with a glob after `cd` (the safety check blocks it); name a new empty folder instead.
- Paths: do not hardcode `\` or `/`; directory enumeration order is not guaranteed; file names are case-sensitive on Linux; a zip made on Windows loses the executable bit (Linux packages are tar.gz built on Linux).
- Pin runner images (`ubuntu-24.04`, `windows-2022`), not `-latest`.
- The Linux job installs: `xvfb libgl1 libx11-6 libxext6 libxrender1 libxtst6 libxi6 libfontconfig1 fonts-dejavu-core libfreetype6 binutils` (jpackage needs `objcopy` from binutils). Verified by a green run on 2026-11-13 (PR #1); add a library here when a new one is needed.
- `java.io.tmpdir` cannot be changed from `main` (JDK 17+ reads it once at startup); only a `-D` JVM option works, and a packaged app does not know its data folder. So ONNX Runtime is pointed at `<data>/native/` with `onnxruntime.native.path` (`OnnxNativeLibraries.prepare`, called before first use). The packaged JVM runs with `-XX:-UsePerfData` so that no `hsperfdata` file is written to the temp folder.
- `desktopApp` swaps the ONNX Runtime jar for a copy trimmed to the build host's OS (`trimOnnxruntime`; 55 MB to 7 MB); the Android APK is limited to `arm64-v8a` and `x86_64`. An engine library that is added later must be checked for both.
- Maven Central answers `429 Too Many Requests` to CI runners now and then (seen twice on `build-android` on 2026-11-20), so Google's mirror of it is asked first (`settings.gradle.kts`, decision 0048). A repository that answers with an error ends the resolution; Gradle moves on only on "not found". Gradle itself asks a failing repository six times (`gradle.properties`, an internal Gradle property). On top of that `Invoke-Gradle` repeats a run once, with a `RETRY:` line in the log, when its output shows a refused or timed-out download or an unresolved plugin (pattern in `scripts/Common.ps1`; for a plugin download Gradle prints only `could not resolve plugin artifact`, the server's answer only with `--info`, which the repeated run therefore has); any other failure is final at once. A `RETRY:` line in a green run means the check is still flaky.
- The packaged Windows launcher runs the app in a child process of the same name. Whatever stops the app and then deletes its files must wait for both (`Stop-ProcessAndWait` in `scripts/Smoke.ps1`).
- In PowerShell functions, native program output becomes part of the return value; pipe it to `Out-Host` (see `Invoke-Gradle`), otherwise `-not (f)` is never true and a failed Gradle run goes unnoticed.
- Skiko (Compose's renderer) unpacks about 24 MB into `~/.skiko` on Windows (checked 2026-11-21, task 9); the README says so. The Linux package, run in WSL on 2026-11-22, did not create `~/.skiko` (where Skiko keeps its library there is not looked into). Moving it into the data folder is not done. The packaged app writes no `hsperfdata`; the empty `onnxruntime-java*` temp folder is the other known exception.
- The license plugin is applied per module: applied once at the root it fails with "resolution ... without an exclusive lock" under Gradle 9. New licenses go into `config/allowed-licenses.json` only after review.
- `local.properties` needs forward slashes in `sdk.dir`; backslashes are read as escapes and Gradle fails with "filename ... syntax is incorrect".
- `gradlew` made on Windows has no executable bit in git; run `git update-index --chmod=+x gradlew` when adding it (the build script also calls it through `sh`).
- The app's own texts are in three files, `ui/src/commonMain/composeResources/values*/strings.xml` (English, Russian, Hebrew): a new or changed text is changed in all of them. `StringFilesTest` finds a missing text, value, number or plural form, not a sentence whose meaning is out of date (decision 0067).
- Handwriting fixtures (`engine/src/test/resources/fixtures/handwriting`, rules in its README) are reported, never judged: `HandwritingBaselineTest` (CER) and `HandwritingTranslationTest` (chrF against the translation of the exact lines, decision 0027) fail only when a step breaks and write tables to `engine/build/reports/handwriting/`, which `scripts/build.ps1` prints. Both need the real models; CI translates the English and German pages only. After a change to reading, layout or translation, compare the tables with those of `main`.
- Photo fixtures (`engine/.../fixtures/photos`, README there) are reported the same way: `PhotoBaselineTest` writes `engine/build/reports/photos/baseline.md`, which `scripts/build.ps1` prints; compare it with `main` after a change to reading. The camera screen itself is only checked by `scripts/smoke-android.sh` (every answer to the camera question; a photo is taken, used, zoomed and turned) and by hand (`docs/manual/m6.md`). The same script types a text, has the system close the app and expects the text back (decision 0061), and checks the online settings without a key: online translation says where the text goes, a chosen model is kept, and each speech service is chosen, says where the audio goes (Settings and Home) and is put back.
- The online readers and translators (Claude, OpenAI, Gemini) speak plain HTTP to each API through `KeyedClient` and `HttpPoster`; no SDK, by the owner's choice (decision 0024). What differs per vendor is a `ReadingService` or `TranslatingService`; prompts, line markers and image preparation are shared (decision 0052). A picture of nearly one colour is sent to no reader (decision 0053). Audio goes only to the chosen speech service (decision 0050); the readers and translators get none. The user agrees once for each service, for everything it may get (decision 0060); a service that gets a new kind of data (a new step) has to be asked for again. `RealAnthropicReadTest` and `RealAnthropicTranslateTest` call the real API, which costs money: they run only with `GLYPHDRAFT_ONLINE_TESTS=1` and the key in `CLAUDE_API_KEY` (a Windows user variable; never print it, never set it on CI), and only when the owner asks. With `GLYPHDRAFT_ONLINE_CORRECT=1` as well, the reading test checks the correcting prompt instead of the plain one. After changing a prompt, the model or the image preparation, tell the owner they should run. `GLYPHDRAFT_ONLINE_MODEL` names another model than the default, by its id. `GLYPHDRAFT_ONLINE_SET` (a folder) also translates the reference set and one long text into it (`RealAnthropicTranslateSetTest`); `GLYPHDRAFT_ONLINE_RECORDER_PORT` sends the calls through `spikes/model-choice/record.py`, which logs cost and stops at a limit (use it for any larger paid run). The models offered, their effort and their fallback are in `ClaudeModels`; the notes under them (`ServiceFact`, their texts in every `strings.xml`) quote measurements (decision 0049), and the README repeats the figures, so change them together. A change to a request is checked once per model.
- OpenAI and Gemini have the same real tests for reading and translating (`RealOpenAiReadTest`, `RealOpenAiTranslateTest`, `RealGeminiReadTest`, `RealGeminiTranslateTest`, over `RealReadRun` and `RealTranslateRun`): `GLYPHDRAFT_ONLINE_TESTS=1` and the key in `OPENAI_API_KEY` or `GEMINI_API_KEY`, only when the owner asks; `GLYPHDRAFT_ONLINE_PAGES`, `_CORRECT`, `_SET` and `_PAIRS` work, `_MODEL` and `_RECORDER_PORT` do not (one model each, no recorder). Their models, notes and conditions (`OnlineReaderList`, `OnlineTranslatorList`, `GeminiTerms`; the texts of the `ServiceFact`s in every `strings.xml`) quote decision 0052 and `docs/spikes/m10-online-services.md`, and the README repeats them: change them together. The smoke script checks their Settings texts without a key.
- The online speech recognizers share `OnlineSpeechRecognizer` (pieces, levelling, progress) and differ in their `SpeechService`. The notes and conditions under them (`OnlineRecognizerList`; the texts of the `ServiceFact`s in every `strings.xml`) quote prices, limits and terms (decision 0050) and the README repeats them, with measured figures from `docs/spikes/m9-online-speech.md`: change them together. `RealOpenAiSpeechTest` and `RealGeminiSpeechTest` (both `RealSpeechRun`) call the real APIs, which costs money (an unpaid Gemini key costs none, but Google may train on what is sent, and it takes 300 requests a day): they run only with `GLYPHDRAFT_ONLINE_TESTS=1` and the key in `OPENAI_API_KEY` or `GEMINI_API_KEY` (never print them, never set them on CI), and only when the owner asks; `GLYPHDRAFT_ONLINE_SPEECH` names long files instead of the fixture clips. After a change to the request, the pieces or the levelling, tell the owner they should run it on a long file with quiet and loud speech.
- JavaCPP (Tesseract, Leptonica) unpacks about 20 MB of natives on the desktop; `JavaCppNativeLibraries.prepare` sets `org.bytedeco.javacpp.cachedir` to `<data>/native/javacpp` before first use. The native jars are classifier jars chosen by the app (`desktopApp`: the build host's platform from `javacppHostPlatform` in the root build file; `androidApp`: `android-arm64` and `android-x86_64`). On Android the same jars also carry C headers, CMake files and a `tesseract` executable under `lib/<abi>/`, and the installer then fails with "Failed to extract native libraries"; `androidApp` excludes them in `packaging.resources` (also the duplicate `META-INF/native-image`). The two JavaCPP libraries add about 34 MB to the APK.
- Speech fixtures (`engine/.../fixtures/speech`, README there): clips of the owner's own voice are never committed; they live in a private folder named by `GLYPHDRAFT_PRIVATE_SPEECH_DIR` (without it the tests use the synthetic clips only), and `SpeechFixturesTest` fails if a `real` clip enters the repository. `SpeechBaselineTest` is reported, never judged: base on CI (downloaded as the other models), small where it is already in the models folder; `scripts/build.ps1` prints `engine/build/reports/speech/baseline.md`, and `clips.md` beside it holds what was read. After a change to the speech pipeline, compare with decision 0035, and run `LongSpeechTest` on joined long files (`GLYPHDRAFT_LONG_SPEECH`, how in the fixtures README) with both models (`GLYPHDRAFT_LONG_SPEECH_MODEL`; a computer offers small, decision 0041) and compare with decision 0041: the clips do not show text that is lost between windows. `FixtureSpeechTranslationTest` takes the same clips on to a translation (reported, never judged; fails only when a step breaks; CI has base and the English and German clips): its table `engine/build/reports/speech/translation.md` is printed too, compare it with decisions 0039 and 0040. After a change to `LanguagePrompts`, also check that long Japanese and Chinese files keep their sentence marks (decision 0040).
- Model files are large: never commit them; they download on first use into `<data>/models` (`engine/.../models`, decision 0007). `ModelManifest` pins each file by commit-pinned URL, SHA-256 and size; to change a model, change all three together; a changed detector also needs its values in `DetectionPostProcessor`, and a replaced file goes into `retiredPaths`, with an `earlierPaths` entry on the pack that has to ask for it again (decision 0023). `RealDownloadTest` hits the real servers and runs only with `GLYPHDRAFT_NETWORK_TESTS=1`; run it after touching the manifest. `FixtureOcrTest`, `FixtureEngineTest`, `FixtureHebrewTest` (Tesseract), `FixtureTranslationTest` (chrF per direction) and `FixtureImageTranslationTest` (image to translation through `OnDeviceEngine`; a case runs only when every model of its route is in the models folder, CI has en-de, de-en and en-fr, so the other 11 cases are checked locally with all models there; the figure is the chrF against the translation of the exact fixture text, so it only shows what a reading mistake costs, and it is 100 when the read is exact) read the fixtures with the real models from `GLYPHDRAFT_MODELS_DIR` (default `engine/build/test-models`, filled when `GLYPHDRAFT_NETWORK_TESTS=1`) and do nothing without them; run them after touching the OCR pipeline or the language detection. `scripts/build.ps1` sets `GLYPHDRAFT_NETWORK_TESTS=1` for the desktop targets, so CI runs them (models cached in `engine/build/test-models`).

## Definition of done

- Build has no warnings; tests pass on every CI OS.
- The changed feature was run (the app, or a UI/integration test), and the summary lists what was exercised.
- PR description: what, why, test plan. `docs/status.md` updated in 2 to 5 lines, in the same pull request (no record-only pull requests; keep it under 3 KB); `docs/architecture.md` too if modules, boundaries or data locations changed.
- Hand-test results the owner reports are written into `docs/manual/<milestone>.md` in the same session.
- No TODO without an issue.

## Where to look

- `docs/status.md` - current state and next step. Start here.
- `docs/plan.md` - the current and next milestone in detail, closed ones in one line each (under 8 KB). Full old plans: `docs/history/`.
- `docs/manual-testing.md` - how to run the hand tests and what to click; `docs/manual/` - results and checklists per milestone (step, expected, result, date).
- `docs/architecture.md` - modules, engine boundary, data flow; update it when those change.
- `docs/decisions/` - one short file per decision. GitHub Issues - bugs and backlog.
