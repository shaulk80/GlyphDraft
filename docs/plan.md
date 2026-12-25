# GlyphDraft: plan

Milestones with a goal and a Definition of Done (DoD). The current and next milestone are in detail; closed ones are one line each, and their full text (task lists, DoD) is in `docs/history/` (`plan-M0-M1.md`, `plan-M2.md`, `plan-M3.md`, `plan-M4.md`, `plan-M5.md`, `plan-M6.md`, `plan-M7.md`, `plan-M8.md`, `plan-M9.md`, `plan-M10.md`, `plan-M11.md`), which is not read at session start. Task-level detail is written when a milestone starts, not before; each task is one pull request. Order follows the brief (docs/brief.md). Keep this file under 8 KB.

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

Releases up to `v0.10.0` are pre-releases on GitHub; from `v0.11.0` on they are regular releases (owner, 2026-12-25).
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M12 - The app in English, Russian and Hebrew

Goal: everything the app itself says is in the chosen language, Hebrew reads right to left, and another language is added by adding one text file. Released as `v0.11.0`.

DoD: the three languages run on Windows, Linux and Android; existing tests pass in English; UI tests cover the Hebrew direction; a test shows that each language has every text with the same values; the owner has tried Russian and Hebrew by hand (`docs/manual/m12.md`).

Agreed with the owner 2026-12-23:
- **Language:** English on first start, whatever the system's language is. Settings, General offers English, Russian and Hebrew; the choice is kept. No "System language" entry.
- **Texts:** Compose Multiplatform string resources, one file per language, with plural forms for Russian.
- **Errors and progress:** `core` and `engine` return a message key with its values in place of an English sentence; `ui` words it. Logs stay English.
- **Hebrew layout:** the screen is mirrored; the picture, the audio timeline, keys, prices and model names keep their direction. Recognized text keeps following its own language.
- **Not translated:** README, release notes, logs, prompts, product names, error details quoted from a service.
- **Who checks:** Claude drafts the Russian and Hebrew; the owner reviews them, the consent and price texts above all.

Tasks, one pull request each:
1. **Trial and base:** resources and the language setting, shown on Settings; check the switch without restart and the Hebrew resource code on Windows and Android.
2. **Screen texts:** move the texts of `ui` into resources (two pull requests if over about 800 lines).
3. **Messages:** message keys for failures and progress from `core`, `engine` and the apps.
4. **Lists:** language names, model packs, notes and terms of the online services.
5. **Russian and Hebrew:** the two files and the completeness test, which also compares the numbers in prices and terms (decision 0066).
6. **Right to left and fit:** mirroring on PC and phone, longer Russian texts, menus, system dialogs where the system allows it.
7. **Smoke script, docs and hand test;** then `/release 0.11.0`.

## Roadmap

1. **M13 - Batch:** many separate files in one run (queue, errors per file, saving to a folder, consent and downloads settled first). Planned when it starts; the session of M11 task 2 is built so that a list of them is possible.

## Later (unscheduled, only if wanted)

- Hebrew speech (#101).
- DeepL (translation) and Mistral OCR (reading) as further services (not taken for M10).
- Microphone recording and live transcription, timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
