# GlyphDraft: plan

Milestones with a goal and a Definition of Done (DoD). The current and next milestone are in detail; closed ones are one line each, and their full text (task lists, DoD) is in `docs/history/` (`plan-M0-M1.md`, `plan-M2.md`, `plan-M3.md`, `plan-M4.md`, `plan-M5.md`, `plan-M6.md`, `plan-M7.md`, `plan-M8.md`, `plan-M9.md`, `plan-M10.md`), which is not read at session start. Task-level detail is written when a milestone starts, not before; each task is one pull request. Order follows the brief (docs/brief.md). Keep this file under 8 KB.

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

All releases are pre-releases.
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M11 - Studio UI for PC and phone

Goal: the existing features become easy to use: see the source, correct the text, translate again, never lose work.

DoD: source, text and translation stay available together on both platforms; each step runs alone or with the next; Settings are grouped; runs on a real device; the owner has tried it (`docs/manual/m11.md`).

Agreed with the owner 2026-12-18 (drafts of the PC screens: `MainScreen.png`, `Settings.png` in `C:\Vibe\z_tmp\GlyphDraftTests`, outside the repository):
- **The joined text (`runningText`) is edited**, which is what gets translated; the page's line breaks stay as a read-only view.
- **After an edit the old translation stays**, marked "outdated". Recognizing again asks before it overwrites edits.
- **"Translate" also takes typed or pasted text**, with its own consent for each online service (since decision 0060 one consent for each service covers all data).
- **PC window:** maximized on first start; its state, size and position are saved on exit and restored.
- **PC layout:** action bar (Recognize, Translate, Recognize + translate; Cancel while running), left source with preview and below it short options (languages, device or service, correction), right the editable text and below it the translation; draggable dividers. The main buttons look alike (pale teal, thin grey border, slightly round corners) and have icons, on the phone too. A menu bar (File, Edit, Action, About) repeats the screen's functions and shows their key shortcuts.
- **Phone layout:** tabs Source, Text, Translation; the main buttons of each tab at the bottom ("Recognize" and "Recognize + translate"; "Translate"); a language line on top unfolds the options in place (folded at first): the tabs move below them and the middle scrolls, while the action buttons stay fixed at the bottom. Starting a step folds them again.
- **As in the mock-up:** colours from the app icon; "Turn" also turns the image that is recognized; the service chosen on the main screen is the saved setting; "Clear" starts a text of the user's own.
- **Android:** the text, edits included, survives the system closing the app in the background; the image or audio does not.

Part 1, shared base and PC, released as `v0.9.0` (one pull request per task, `docs/status.md` updated in each):
1. **Mockups:** clickable PC and phone layouts, Settings included (`docs/mockups/m11/index.html`). Approved by the owner 2026-12-18.
2. **Work session:** source, text, edits and translation in one state, split out of `AppController`. The current phone screens get a way back to the result.
3. **Separate actions:** recognize, translate, or both; edited and typed text; the "outdated" mark; the new consent (decision 0054).
4. **Settings, both platforms:** General, Reading, Speech, Translation, API keys, About. Models sit in their step's group; consent can be withdrawn. Tabs on the PC, list and pages on the phone (decision 0055).
5. **PC studio screen:** the four panes, the action bar and the menu bar; progress in the pane being filled.
6. **PC window:** the saved state is in the data folder; a position on a monitor that is gone falls back to the main one. Drag and drop, the shortcuts of the mock-up's menu (also with a Hebrew or Russian keyboard layout).
7. **Image preview:** zoom, pan, correct rotation; shared with the phone.
8. **Audio player:** first a short trial of seeking in a one-hour MP3 on the PC, then play, pause and seek on both platforms.
9. **Docs and hand test on the PC,** plus a phone check of tasks 2, 4, 7 and 8; then `/release 0.9.0`.

Part 2, phone, released as `v0.10.0`:
10. **Phone workspace:** the three tabs, the language line with its unfolding options, the text kept when Android closes the app.
11. **Checking while editing:** collapsible image strip or small player above the text, usable with the keyboard open. Landscape keeps the phone layout.
12. **Emulator smoke script, docs and hand test on the phone;** then `/release 0.10.0`.

Not in M11: linking a text line to its place in the image or audio (the engines return no positions to the UI).

## Roadmap

1. **M12 - Batch:** many separate files in one run (queue, errors per file, saving to a folder, consent and downloads settled first). Planned when it starts; the session of M11 task 2 is built so that a list of them is possible.

## Later (unscheduled, only if wanted)

- Hebrew speech (#101).
- DeepL (translation) and Mistral OCR (reading) as further services (not taken for M10).
- Microphone recording and live transcription, timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
