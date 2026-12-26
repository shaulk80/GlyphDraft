# GlyphDraft: plan

Milestones with a goal and a Definition of Done (DoD). The current and next milestone are in detail; closed ones are one line each, and their full text (task lists, DoD) is in `docs/history/` (`plan-M0-M1.md`, `plan-M2.md`, `plan-M3.md`, `plan-M4.md`, `plan-M5.md`, `plan-M6.md`, `plan-M7.md`, `plan-M8.md`, `plan-M9.md`, `plan-M10.md`, `plan-M11.md`, `plan-M12.md`), which is not read at session start. Task-level detail is written when a milestone starts, not before; each task is one pull request. Order follows the brief (docs/brief.md). Keep this file under 8 KB.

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
- **M9 - Online speech recognition.** OpenAI `gpt-transcribe` or Gemini `gemini-transcribe-1` with the user's own key, off by default; text from audio may be translated online after its own consent (decisions 0050, 0051; docs/manual/m9.md, docs/spikes/m9-online-speech.md). Done 2026-12-13, released with M10. Full plan: `docs/history/plan-M9.md`.
- **M10 - Other services for reading and translating.** OpenAI and Google Gemini next to Claude and the device, off by default, one key per vendor (decisions 0052, 0053; docs/manual/m10.md, docs/spikes/m10-online-services.md). `v0.8.0` 2026-12-16, with M9. Full plan: `docs/history/plan-M10.md`.
- **M11 - Studio UI for PC and phone.** One screen on the computer, tabs on the phone; correct the text and translate it again, type a text, picture preview and audio player, Settings in pages, one consent per online service (decisions 0054 to 0063; docs/manual/m11.md, docs/mockups/m11/). `v0.9.0` 2026-12-21 (PC), `v0.10.0` 2026-12-23 (phone). Full plan: `docs/history/plan-M11.md`.
- **M12 - The app in English, Russian and Hebrew.** Every text of the app is a string resource, one file per language; the language is chosen in Settings, Hebrew goes from right to left (decisions 0064 to 0068; docs/manual/m12.md). `v0.11.0` 2026-12-25, the first regular release. Full plan: `docs/history/plan-M12.md`.

Releases up to `v0.10.0` are pre-releases on GitHub; from `v0.11.0` on they are regular releases (owner, 2026-12-25).
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M13 - Batch: many files in one run

Goal: on the computer, choose many images and audio files, start once, and get their texts (and translations) in a folder. One bad file does not stop the rest. Released as `v0.12.0`, together with the encrypted API keys (#190, merged).

DoD: a mixed batch runs on Windows and Linux; the phone app works as before; the owner has tried it (`docs/manual/m13.md`).

Agreed with the owner 2026-12-26:
- **PC only,** no batch on the phone.
- **A screen of its own,** opened from the menu or by dropping several files: each file with its state (waiting, running, done, doubtful, failed with the reason). "Open" shows a finished file in the studio, which stays as it is.
- **Asked before the start:** languages, result folder, separate or joined results, missing models, API keys, consent. The start says how many files go to which service.
- **One file at a time,** also online. Each result is saved at once (`scan.txt`, `scan.de.txt`); a file that was there before is never overwritten, the new one gets a number.
- **One text file for each input by default; one joined file as an option,** in place of the separate ones (`book.txt`, `book.de.txt`). It follows the order of the list (by name, page 2 before page 10; files can be moved) and is written again after each file. A failed file leaves a line with its name, which "Try again" replaces by the text.
- **Errors:** a fault of one file is noted and the run goes on; one that would hit every file (key refused, no credit, no network, folder not writable) pauses it, with "Continue". "Cancel" keeps what is done; "Try again" repeats the failed files.
- **Doubtful readings** are saved and marked, not translated (0054).
- **Auto-detect with translation on the device:** files whose translation model is missing stay "not translated"; one question at the end offers the download and finishes them.

What the approved mock-up adds (selecting and moving files, when the start asks, the joined file) is in decision 0070.

Tasks, one pull request each:
1. **Mock-up** of the batch screen (`docs/mockups/m13/`). Approved 2026-12-26.
2. **Steps apart from the screen:** reading, listening and translating in `WorkFlow` return a result instead of writing into the state of the studio, so that both use them. Nothing visible changes.
3. **Queue** (`BatchFlow`, outside `AppController`): states, order, pause, cancel, try again. A file is opened only at its turn, because an image is held whole in memory. Tests with fake engines.
4. **Files and folder:** choose or drop several files, choose a folder, safe names, separate or joined results. The Linux dialogs are tried in WSL.
5. **#154:** a fixed marker for "no text", so that no sentence of Claude is saved as a result. One paid check for each model, when the owner asks.
6. **Batch screen,** in the three languages.
7. **End to end:** 50 mixed files with real models (time, memory), smoke tests, docs, hand test (with the two untried checks of #190: the page of the API keys in the packaged app, an online call with an encrypted key, and the photo of #154 read again with Sonnet); then `/release 0.12.0`.

Risk: Whisper is loaded anew for each audio file, and a translation in two steps swaps models for each file. Task 7 measures it; only if loading takes a large share are all files read first and translated afterwards.

Not in M13: folders with subfolders, several files at the same time, a list that survives a restart, subtitles, PDF.

## Later (unscheduled, only if wanted)

- Hebrew speech (#101).
- DeepL (translation) and Mistral OCR (reading) as further services (not taken for M10).
- Microphone recording and live transcription, timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
