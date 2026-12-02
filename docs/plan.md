# GlyphDraft: plan

Milestones with a goal and a Definition of Done (DoD). The current and next milestone are in detail; closed ones are one line each, and their full text (task lists, DoD) is in `docs/history/` (`plan-M0-M1.md`, `plan-M2.md`, `plan-M3.md`, `plan-M4.md`), which is not read at session start. Task-level detail is written when a milestone starts, not before; each task is one pull request. Order follows the brief (docs/brief.md). Keep this file under 8 KB.

## Closed milestones

- **M0 - Walking skeleton.** CI builds, tests, packages and smoke-tests on Windows, Linux and Android; release path proven (`v0.0.1`); Android signing (decisions/0002). Done 2026-11-13 (PR #1).
- **M1 - Clickable skeleton.** Pick image, language, result, copy/save, settings on both platforms with a stub engine (docs/manual/m1.md). Done 2026-11-14 (PR #4).
- **M2 - OCR with language detection.** PP-OCR on ONNX Runtime, Hebrew through Tesseract, language detection, model download on first use, icons, signed APK (docs/manual/m2.md). `v0.1.0` 2026-11-22.
- **M3 - Translation.** On-device OPUS-MT on ONNX Runtime, own tokenizer, routes through English and Russian, translation UI (decisions 0012 to 0021; docs/manual/m3.md). `v0.2.0` 2026-11-26.
- **M4 - Handwriting.** PP-OCRv6 on the device (English good, Russian experimental, Hebrew poor), handwriting fixtures, the online reader (Claude Opus 5.5, opt-in, own key) with optional correction (decisions 0022 to 0030; docs/manual/m4.md). `v0.3.0` 2026-12-02.
All pre-releases.
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M5 - Audio

Goal: audio file in, text (optionally translated) out.

DoD: `SpeechRecognizer` interface and on-device implementation (Whisper family; size and speed trade-off recorded); supported audio formats listed; long files processed without freezing the UI, cancellable; speech fixtures with an accuracy figure per language (warning, not gate); owner hand test on desktop and the emulator; released as `v0.4.0` (pre-release).

Planned 2026-12-02; one pull request per task, `docs/status.md` updated in each. Defaults until the owner says otherwise: audio files only (no microphone); text only (no timestamps); on-device only (no online speech); the M4 quality bar as mean WER (CER for zh, ja): up to 10 % good, up to 25 % experimental, above poor; a pack stays near the 150 MB ceiling of decision 0012, a larger model for one language would be an optional marked download like `he-en`; Whisper's own translate task is not used, the OPUS-MT routes translate.

Design notes from the code (2026-12-02):
- `RecognitionResult` fits speech: Result screen, translation, copy and save stay as they are. `AudioInput` cannot be bytes like `ImageInput` (50 MB limit; an hour of WAV is 600 MB): name, size and a way to open a stream.
- A speech pack would count in `usableLanguages()` and `missingReadingPacks` as a reader of images; `ModelPack` needs a kind first (task 4). `AppState.image` and `canRecognize` assume an image; task 7 widens them to "the input".
- Reused: ONNX Runtime, the cache decoders of M3, manifest and installer. New: mel spectrogram, byte-level BPE (M3's tokenizer is Unigram), audio decoding.
- The license allow-list is Apache 2.0 and MIT, which rules out the usual LGPL Java MP3 and FLAC decoders and JavaCPP's FFmpeg. Whisper is MIT.

Tasks:
1. **Online reader hint** (agreed 2026-12-02; done, decision 0031). When the on-device reading of an image looks poor (`lowQuality`), the card offers "Read with the online reader" (idea of #51; online scored 0 to 3 % CER where the device is poor). One-time read with the first reader of the list, the setting stays; no key: opens Settings; no consent: the usual question. First measure which handwriting fixtures `ReadQuality` flags (Hebrew yes; Russian cursive probably not) and record in a decision what the hint covers.
2. **Speech fixtures.** At least 4 clips per language, 10 to 60 s, plain and noisy, one with silence; expected text as spoken, small files. Own voice for en, he, ru, kept out of the repository by the owner's choice (private folder, `GLYPHDRAFT_PRIVATE_SPEECH_DIR`, so CI does not see them); synthetic voices for de, fr, es, zh, ja (Qwen3-TTS) and, as CI copies of the private texts, for en (Qwen3-TTS), ru and he (Gemini speech API), marked synthetic as in M4. One long file (10 min or more) for task 8, out of git if over 1 MB. Opt-in test reports the figure per language, never fails on accuracy; CI shows the table.
3. **Speech spike** (`docs/spikes/m5-speech.md`). Candidates: Whisper tiny, base, small (int8 ONNX, MIT) run by our own code on the ONNX Runtime we ship; sherpa-onnx (Apache 2.0; it brings its own `onnxruntime` library, which may clash with Microsoft's); whisper.cpp (three native builds in CI). Measure per language: WER or CER, invented text on silence, size, real-time factor on the desktop and the emulator, memory. Decoding: javax.sound reads WAV only; list permissively licensed pure-Java decoders for MP3, M4A, Ogg and FLAC; Android has `MediaExtractor`. Gate: decision 0032 records engine, model per language, formats and download sizes; the owner decides.
4. **Core types and models.** `AudioInput`, `AudioPicker` (an `ImagePicker` twin), `SpeechRecognizer` (suspending, `Outcome`, progress callback, cancellable) in `core` with a stub; a kind on `ModelPack` that keeps speech packs out of the readers of images; pinned manifest entries (URL, SHA-256, size) and the model list in Settings.
5. **Audio decoding** (`engine`). One `AudioDecoder` seam: a supported file to 16 kHz mono samples, streamed in pieces (never the whole file in memory); desktop and Android implementations by task 3's list, shared resampling; tests with small generated files of each format.
6. **Whisper pipeline** (`engine`, one or two pull requests). Log-mel spectrogram (own FFT), 30-second windows cut at pauses, byte-level BPE, encoder and cache decoder on ONNX Runtime, language detection step, guards against repetition and invented text on silence, windows joined into the running text (paragraph break at a long pause). Progress and cancellation per window.
7. **Wiring and UI.** Both apps: audio picker, engine in the composition root, first-use model download; Home chooses "Image" or "Audio"; progress (seconds done of total) and Cancel; the Result screen as for an image (no preview; the save name comes from the audio name). `ClickThroughTest` and `AppController` tests for the audio path.
8. **Long files and Android.** The long fixture on the desktop and the emulator: time, memory, cancel in the middle; a file that is not audio, an empty, a silent and a corrupt file. Limits go into the README.
9. **End to end and docs.** `FixtureSpeechTranslationTest` (audio to translation, real models), README (formats, quality per language, audio never leaves the device), `architecture.md`, `CLAUDE.md`, checklist `docs/manual/m5.md`.
10. **Hand test and v0.4.0.** Owner runs the checklist with recordings not in the fixtures; fixes; `/release 0.4.0`.

## M6 - Android camera

Goal: point the camera at text, get the text.

DoD: CameraX preview with permission flow; capture-and-recognise first, live recognition if performance allows; runs on a real device; the owner has tried it.

## Later (unscheduled, only if wanted)

- Engine settings screen and further cloud engines (M4 brings the first, for reading, and the provider list; `gemini-3.5-flash-lite` was the other candidate).
- Online translation (idea 2026-11-23, not decided): an optional `Translator` calling a cloud service with the user's own key, off by default. Gains: no gaps (en to ja, en to he), better quality, no downloads. Costs: text leaves the device (opt-in, README), key storage, provider terms. The 2026-11-27 yes to an online path covers reading only.
- Microphone recording and live transcription (after M5), timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
