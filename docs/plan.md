# GlyphDraft: plan

Milestones with a goal and a Definition of Done (DoD). The current and next milestone are in detail; closed ones are one line each, and their full text (task lists, DoD) is in `docs/history/` (`plan-M0-M1.md`, `plan-M2.md`, `plan-M3.md`, `plan-M4.md`, `plan-M5.md`, `plan-M6.md`, `plan-M7.md`), which is not read at session start. Task-level detail is written when a milestone starts, not before; each task is one pull request. Order follows the brief (docs/brief.md). Keep this file under 8 KB.

## Closed milestones

- **M0 - Walking skeleton.** CI builds, tests, packages and smoke-tests on Windows, Linux and Android; release path proven (`v0.0.1`); Android signing (decisions/0002). Done 2026-11-13 (PR #1).
- **M1 - Clickable skeleton.** Pick image, language, result, copy/save, settings on both platforms with a stub engine (docs/manual/m1.md). Done 2026-11-14 (PR #4).
- **M2 - OCR with language detection.** PP-OCR on ONNX Runtime, Hebrew through Tesseract, language detection, model download on first use, icons, signed APK (docs/manual/m2.md). `v0.1.0` 2026-11-22.
- **M3 - Translation.** On-device OPUS-MT on ONNX Runtime, own tokenizer, routes through English and Russian, translation UI (decisions 0012 to 0021; docs/manual/m3.md). `v0.2.0` 2026-11-26.
- **M4 - Handwriting.** PP-OCRv6 on the device (English good, Russian experimental, Hebrew poor), handwriting fixtures, the online reader (Claude Opus 5.5, opt-in, own key) with optional correction (decisions 0022 to 0030; docs/manual/m4.md). `v0.3.0` 2026-12-02.
- **M5 - Audio.** Whisper (base, small) on ONNX Runtime, audio decoding, long files, speech model choice and removal in Settings (decisions 0031 to 0042; docs/manual/m5.md, android-device.md). `v0.4.0` 2026-12-05. Full plan: `docs/history/plan-M5.md`.
- **M6 - Android camera.** CameraX capture with permission flow, tap to focus, zoom, light, review; photo fixtures; no live reading (decisions 0043, 0044; docs/manual/m6.md). `v0.5.0` 2026-12-08. Full plan: `docs/history/plan-M6.md`.
- **M7 - Online translation.** Claude Haiku 5.5 with the user's own key, off by default, text from audio never sent (decisions 0045 to 0047; docs/manual/m7.md). `v0.6.0` 2026-12-10. Full plan: `docs/history/plan-M7.md`.
- **M8 - Claude model choice.** Haiku, Sonnet or Opus 5.5 for online reading and, apart from it, for online translation; the Result screen names the model that answered (decision 0049; docs/manual/m8.md, docs/spikes/m8-model-choice.md). `v0.7.0`. Full plan: `docs/history/plan-M8.md`.

All pre-releases.
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M9 - Online speech recognition

Goal: write down speech with a cloud service and the user's own key, as an option next to Whisper on the device; let the text of speech be translated online too.

DoD: off by default; audio is sent only after a consent for that service; text from audio goes to an online translator only after its own consent; the app says in text which step went where; the on-device path is unchanged and works offline; a long file (1 hour) works, with progress and cancel; runs on a real device; the owner has tried it (`docs/manual/m9.md`). No release of its own: `v0.8.0` follows M10.

Decided by the owner 2026-12-12:
- **The spike measures OpenAI and Google Gemini** (Claude takes no audio, checked 2026-12-10), **under 2 US dollars** in total.
- **The spike sends synthetic clips and public real speech, never the owner's voice.** Real speech: about 20 clips each of Hebrew and Russian from the `dev` split of Google's FLEURS (CC BY 4.0, no account needed, checked 2026-12-12), kept outside the repository.
- **Any speech text may be translated online**, also text heard on the device, with one consent per translator for text from audio, apart from the one for text from images. Replaces "audio text is never sent" (M7).
- **Both services are offered** (the gate, decision 0050): `gpt-transcribe` and `gemini-transcribe-1`, the app stating Gemini's conditions and limits where it is chosen.

Design notes from the code (2026-12-12):
- `SpeechRecognizer` already fits (hint, progress, cancel); its `model` is a speech pack id, so the online choice comes from the screen state through a `SelectableSpeechRecognizer`, no fallback, as for reading.
- Send the audio the app decodes (16 kHz mono, in pieces), not the user's file: no tags leave the device and every format the app opens works. `SpeechSegmenter` can find the cuts. A request body is held in memory (`HttpPoster`), so pieces stay small; the read timeout is 180 s.
- OpenAI and Google are new services: a key and a key field each (today the field belongs to a reader). Ids per vendor, so M10 can use the same key.
- The `he`, `ru` and `fr` clips are Gemini TTS, which may flatter Gemini at recognition. FLEURS is the check for `he` and `ru`; it is read speech and public, so a service may have trained on it. The hand test shows quality on the owner's speech.

Tasks (one pull request each, `docs/status.md` updated in each):
1. **Spike and gate**, done 2026-12-12 (`docs/spikes/m9-online-speech.md`, decision 0050). First the terms of both services (retention, training, free tier, age or region limits) and current prices and upload limits. Then the synthetic and FLEURS clips with each candidate model, and one 10-minute file per language with the best model of each service: word error against base and small, language detection, punctuation, skipped, rephrased or made-up text (also on noise, #93), time, cost, cutting of long audio. Gate: go or no-go, which service or services, the model.
2. **Text from audio to the online translator**, done (decision 0051): the second consent, the settings field, the texts, and a long transcript line cut for the translator.
3. **Seam in `core`**, done: `OnlineRecognizer` (with the service's conditions), `OnlineRecognition`, `SelectableSpeechRecognizer`, the two `Settings` fields; `OnlineRecognizerList` and the saving of the settings are in too.
4. **Recognizers in `engine`,** two pull requests (OpenAI, done; Gemini, done): request, pieces of long audio, level, progress, cancel, errors, fake-server tests; a paid real-API test, only on the owner's word.
5. **UI**, done: Settings section (choice, keys, what is sent, Gemini's conditions), consent before the first upload, no model-download offer, the marks on Home and Result; both recognizers are in the apps.
6. **End to end and docs**, done: README (privacy, limits, cost), `architecture.md`, `CLAUDE.md`, `docs/manual/m9.md`, emulator smoke.
7. **Hand test**, done 2026-12-13 (nothing to fix), also with the owner's own voice on the phone and the computer.

## Roadmap (order agreed 2026-12-10)

Each is detailed when it starts. Release cadence (owner, 2026-12-11): M8 is released as `v0.7.0`; M9 and M10 are hand-tested one by one (`docs/manual/m9.md`, `m10.md`) but released together as `v0.8.0` after M10; M11 is released in steps if it is large (for example desktop UI, then phone UI), not in one piece at the end.

1. **M10 - Other services** for reading and translating, all of them; which ones is chosen when it starts.
2. **M11 - UI upgrade** with distinct PC and phone UX. The design session can happen at any time; implementation comes last.

## Later (unscheduled, only if wanted)

- Hebrew speech (#101).
- Microphone recording and live transcription, timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
