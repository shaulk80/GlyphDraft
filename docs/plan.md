# GlyphDraft: plan

Milestones with a goal and a Definition of Done (DoD). The current and next milestone are in detail; closed ones are one line each, and their full text (task lists, DoD) is in `docs/history/` (`plan-M0-M1.md`, `plan-M2.md` to `plan-M13.md`), which is not read at session start. Task-level detail is written when a milestone starts, not before; each task is one pull request. Order follows the brief (docs/brief.md). Keep this file under 8 KB.

## Closed milestones

- **M0 - Walking skeleton.** CI builds, tests, packages and smoke-tests on Windows, Linux and Android; release path proven (`v0.0.1`); Android signing (decisions/0002). Done 2026-11-13 (PR #1).
- **M1 - Clickable skeleton.** Pick image, language, result, copy/save, settings on both platforms with a stub engine (docs/manual/m1.md). Done 2026-11-14 (PR #4).
- **M2 - OCR with language detection.** PP-OCR on ONNX Runtime, Hebrew through Tesseract, language detection, model download on first use, icons, signed APK (docs/manual/m2.md). `v0.1.0` 2026-11-22.
- **M3 - Translation.** On-device OPUS-MT on ONNX Runtime, own tokenizer, routes through English and Russian, translation UI (decisions 0012 to 0021; docs/manual/m3.md). `v0.2.0` 2026-11-26.
- **M4 - Handwriting.** PP-OCRv6 on the device (English good, Russian experimental, Hebrew poor), handwriting fixtures, the online reader (Claude Opus 5.5, opt-in, own key) with optional correction (decisions 0022 to 0030; docs/manual/m4.md). `v0.3.0` 2026-12-02.
- **M5 - Audio.** Whisper (base, small) on ONNX Runtime, audio decoding, long files, speech model choice and removal in Settings (decisions 0031 to 0042; docs/manual/m5.md, android-device.md). `v0.4.0` 2026-12-05.
- **M6 - Android camera.** CameraX capture with permission flow, tap to focus, zoom, light, review; photo fixtures; no live reading (decisions 0043, 0044; docs/manual/m6.md). `v0.5.0` 2026-12-08.
- **M7 - Online translation.** Claude Haiku 5.5 with the user's own key, off by default, text from audio never sent (decisions 0045 to 0047; docs/manual/m7.md). `v0.6.0` 2026-12-10.
- **M8 - Claude model choice.** Haiku, Sonnet or Opus 5.5 for online reading and, apart from it, for online translation; the Result screen names the model that answered (decision 0049; docs/manual/m8.md, docs/spikes/m8-model-choice.md). `v0.7.0`.
- **M9 - Online speech recognition.** OpenAI `gpt-transcribe` or Gemini `gemini-transcribe-1` with the user's own key, off by default; text from audio may be translated online after its own consent (decisions 0050, 0051; docs/manual/m9.md, docs/spikes/m9-online-speech.md). Done 2026-12-13, released with M10.
- **M10 - Other services for reading and translating.** OpenAI and Google Gemini next to Claude and the device, off by default, one key per vendor (decisions 0052, 0053; docs/manual/m10.md, docs/spikes/m10-online-services.md). `v0.8.0` 2026-12-16, with M9.
- **M11 - Studio UI for PC and phone.** One screen on the computer, tabs on the phone; correct the text and translate it again, type a text, picture preview and audio player, Settings in pages, one consent per online service (decisions 0054 to 0063; docs/manual/m11.md, docs/mockups/m11/). `v0.9.0` 2026-12-21 (PC), `v0.10.0` 2026-12-23 (phone).
- **M12 - The app in English, Russian and Hebrew.** Every text of the app is a string resource, one file per language; the language is chosen in Settings, Hebrew goes from right to left (decisions 0064 to 0068; docs/manual/m12.md). `v0.11.0` 2026-12-25, the first regular release.
- **M13 - Batch: many files in one run.** On the computer: a list of images and audio files, one after another, texts and translations in a folder; also encrypted API keys on Windows (decisions 0069 to 0075; docs/manual/m13.md, docs/mockups/m13/). `v0.12.0` 2026-12-28.

Releases up to `v0.10.0` are pre-releases on GitHub; from `v0.11.0` on they are regular releases (owner, 2026-12-25).
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M14 - Live text from the microphone

Goal: press Record, speak and see the text appear; after Stop it is edited, translated and saved like any other text. PC first (`v0.13.0`), then the phone (`v0.14.0`).

DoD: a 30 minute recording with live text runs on Windows; what was tried on Linux is stated; the owner has tried it (`docs/manual/m14.md`).

Agreed with the owner 2026-12-29:
- **Recording never waits for the model:** the sound goes to a WAV file and, apart from it, to the live recognizer. If that falls behind or fails, the recording is still whole.
- **Live text is a draft, made on the device only,** read-only while recording. After Stop the recording is read again like an audio file, by the recognizer of the settings (online only after its consent); after Cancel the draft stays.
- **The recording is temporary,** in `<data>/recordings/`, with "Save recording". The app asks before an unsaved one is lost (new recording, closing); leftovers of a crash are deleted at the next start.
- The user's own words are not replaced without asking.
- **In `core`:** a microphone seam, and a live recognizer beside `SpeechRecognizer` that gives segments with start, end and whether they are finished (for subtitles and M15).

Part 1, PC, one pull request each:
1. **Plan** (this).
2. **Spike and gate:** clips fed at speaking speed; delay, word error (against 0041), load and memory of base and small with several cutting rules, and what is left for a translation model; a voice detector (candidate Silero VAD, license to check) on the noises of #93. **Go** when text comes within about 5 s after a phrase, the model keeps up for 30 minutes and the draft can be followed. **Else** record, then transcribe: no task 5, the others without live text. A draft as good as the second reading makes that one unnecessary.
3. **Mock-up** of the studio while recording; the owner approves it.
4. **Recording:** default microphone (`javax.sound`), WAV file, clean-up; messages for no microphone, blocked access, silence, full disk.
5. **Live recognizer,** with the voice detector if the spike supports it; clips and long files measured again.
6. **Studio screen** in the three languages; closing the app while recording.
7. **End to end:** 30 minutes, smoke tests, README (privacy), hand test; `/release 0.13.0`.

Part 2, phone, detailed after part 1: microphone permission, a foreground service for the screen off, the phone screen; live text only if the phone keeps up, else record, then transcribe.

Risks: short pieces are faster but less exact; Hebrew stays poor (#101); a language detected from a short first phrase is unreliable, so the screen encourages choosing it; WSL may have no microphone.

Not in M14: live text from online services, system audio, choosing a microphone, pausing, telling speakers apart, subtitles, recording during a batch.

## Next, in this order

1. **Spike: Hebrew speech (#101),** also for live text, with the measuring setup of M14; then the owner decides on an optional Hebrew model.
2. **M15 (proposed) - Translation while speaking:** each finished phrase is translated beside the live text, the whole text again after Stop. To settle: translation models that stay loaded, quality on single phrases, online translators (cost, consent).

## Later (unscheduled, only if wanted)

- DeepL (translation) and Mistral OCR (reading) as further services (not taken for M10).
- Subtitle export (after M14), system audio and other sources of live sound.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
