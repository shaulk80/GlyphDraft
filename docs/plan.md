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

All pre-releases.
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M8 - Claude model choice

Goal: choose Haiku 5.5, Sonnet 5.5 or Opus 5.5 for online reading and, separately, for online translation.

DoD: both choices in Settings, the defaults unchanged (Opus 5.5 reads, Haiku 5.5 translates), also for an existing settings file; every offered model has answered a real request through the app's engine; the owner has tried it on a real device; released as `v0.7.0` (pre-release).

Decided by the owner 2026-12-11:
- **All three models for both**, Haiku reading with a plain note that it is poor on handwriting, worst in Hebrew (M4 spike: 27 to 31 % CER against 1 to 5 for Opus, and made-up lines; measured through Claude Code only).
- **Paid comparison approved, under 1 US dollar** (task 2).
- **Settings shows the name and a short note** per model; prices only in the README.

Design notes from the code (2026-12-11):
- `OnlineReader.model` and `OnlineTranslator.model` are single strings that the engines read. Each service gets a list of models with the default marked; `Settings.readingModel` and `translationModel`, an unknown or missing one counts as the default.
- One engine per model, so `OcrEngine` and `Translator` do not change; the choice comes from the screen state (decision 0025).
- Per request: effort `low` for all (Sonnet's default is `high`); `fallbacks` for Opus and Sonnet, never for Haiku, which has none. With fallbacks on a translation, the translator's data-use text must say that another model may translate.
- Consent and key stay per service: the recipient is the same, so a change of model does not ask again.
- The Result screen names the model that did the step, kept with the result, not taken from the current setting.
- Not measured: `max_tokens` (it includes thinking) and the 180 s read timeout with Sonnet and Opus on long translations.

Tasks (one pull request each, `docs/status.md` updated in each):
1. **Models in `core` and `engine`:** model lists, one engine per model, the request per model, the two settings fields; fake-server tests; `GLYPHDRAFT_ONLINE_MODEL` for the `RealAnthropic*` tests. The app behaves as before.
2. **Paid comparison and gate** (`docs/spikes/m8-model-choice.md`, decision 0049): the 16 real handwriting pages with Haiku and Sonnet, as written and corrected, through the app's engine; the M7 sentence set and a long text with Opus. Gate: the notes per model, fallbacks for translation.
3. **UI:** the choices under Reading and Translation, notes, the model on the Result screen; controller tests, click-through, emulator. With it, decision 0049: Sonnet reads at effort `medium`; a translation asks for a fallback with Sonnet and Opus, the data-use text says so, and the Result screen names the model that answered.
4. **End to end and docs:** README (models, costs, handwriting), `architecture.md`, `CLAUDE.md`, `docs/manual/m8.md`.
5. **Hand test and `v0.7.0`.**

## Roadmap (order agreed 2026-12-10)

Each is detailed when it starts. Release cadence (owner, 2026-12-11): M8 is released as `v0.7.0`; M9 and M10 are hand-tested one by one (`docs/manual/m9.md`, `m10.md`) but released together as `v0.8.0` after M10; M11 is released in steps if it is large (for example desktop UI, then phone UI), not in one piece at the end.

1. **M9 - Online speech recognition**, as an option. Starts with a spike to pick the service (Claude takes no audio, checked 2026-12-10). Decided by the owner: the recognised text may be translated online, with its own consent. This replaces "audio and its text are never sent" (M5, M7) and needs a decision record.
2. **M10 - Other services** for reading and translating, all of them; which ones is chosen when it starts.
3. **M11 - UI upgrade** with distinct PC and phone UX. The design session can happen at any time; implementation comes last.

## Later (unscheduled, only if wanted)

- Hebrew speech (#101).
- Microphone recording and live transcription, timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
