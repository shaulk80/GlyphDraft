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

## Roadmap (order agreed 2026-12-10)

Each is detailed when it starts. Release cadence (owner, 2026-12-11): M8 is released as `v0.7.0`; M9 and M10 are hand-tested one by one (`docs/manual/m9.md`, `m10.md`) but released together as `v0.8.0` after M10; M11 is released in steps if it is large (for example desktop UI, then phone UI), not in one piece at the end.

1. **M9 - Online speech recognition**, as an option. Starts with a spike to pick the service (Claude takes no audio, checked 2026-12-10). Decided by the owner: the recognised text may be translated online, with its own consent. This replaces "audio and its text are never sent" (M5, M7) and needs a decision record.
2. **M10 - Other services** for reading and translating, all of them; which ones is chosen when it starts.
3. **M11 - UI upgrade** with distinct PC and phone UX. The design session can happen at any time; implementation comes last.

## Later (unscheduled, only if wanted)

- Hebrew speech (#101).
- Microphone recording and live transcription, timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
