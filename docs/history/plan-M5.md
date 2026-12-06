# M5 - Audio (closed plan, kept for history)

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
3. **Speech spike** (done, `docs/spikes/m5-speech.md`). Gate passed: decision 0032 (Whisper int8 on our ONNX Runtime; base, optional small; formats).
4. **Core types and models** (done, decision 0033). Speech types and a stub in `core`, `PackKind` on `ModelPack`, pinned speech models in the Settings list.
5. **Audio decoding** (done, decision 0034). `AudioDecoder` in `engine`; desktop WAV and MPEG-1 MP3 (lower rates refused), Android through `MediaExtractor`.
6. **Whisper pipeline** (done, decision 0035). `OnDeviceSpeechRecognizer` in `engine`, not wired in yet; `SpeechBaselineTest` reports the error per language.
7. **Wiring and UI** (done, decision 0036). Both apps take audio: "Image" or "Audio" on Home, first-use model download, progress and Cancel, quality notes per language.
8. **Long files and Android** (done, decision 0037). Long and failing files on the desktop and the emulator; limits in the README. #92 (sentences left out): a window with too little text is read again (done, decision 0038).
9. **End to end and docs** (done, decision 0039). `FixtureSpeechTranslationTest`, README, `architecture.md`, `CLAUDE.md`, checklist `docs/manual/m5.md`.
10. **Hand test and v0.4.0.** Owner runs the checklist with recordings not in the fixtures; fixes; `/release 0.4.0`. Run 2026-12-05: a better default speech model was wanted (done, decision 0041); B7 and sections C and H run the same day. Findings 2 and 3 accepted. Released 2026-12-05 (`v0.4.0`); real phone 2026-12-06 (`docs/manual/android-device.md`); speech model choice and removal in Settings (decision 0042).
