# GlyphDraft: plan

Milestones with a goal and a Definition of Done (DoD). The current and next milestone are in detail; closed ones are one line each, and their full text (task lists, DoD) is in `docs/history/` (`plan-M0-M1.md`, `plan-M2.md`, `plan-M3.md`, `plan-M4.md`, `plan-M5.md`), which is not read at session start. Task-level detail is written when a milestone starts, not before; each task is one pull request. Order follows the brief (docs/brief.md). Keep this file under 8 KB.

## Closed milestones

- **M0 - Walking skeleton.** CI builds, tests, packages and smoke-tests on Windows, Linux and Android; release path proven (`v0.0.1`); Android signing (decisions/0002). Done 2026-11-13 (PR #1).
- **M1 - Clickable skeleton.** Pick image, language, result, copy/save, settings on both platforms with a stub engine (docs/manual/m1.md). Done 2026-11-14 (PR #4).
- **M2 - OCR with language detection.** PP-OCR on ONNX Runtime, Hebrew through Tesseract, language detection, model download on first use, icons, signed APK (docs/manual/m2.md). `v0.1.0` 2026-11-22.
- **M3 - Translation.** On-device OPUS-MT on ONNX Runtime, own tokenizer, routes through English and Russian, translation UI (decisions 0012 to 0021; docs/manual/m3.md). `v0.2.0` 2026-11-26.
- **M4 - Handwriting.** PP-OCRv6 on the device (English good, Russian experimental, Hebrew poor), handwriting fixtures, the online reader (Claude Opus 5.5, opt-in, own key) with optional correction (decisions 0022 to 0030; docs/manual/m4.md). `v0.3.0` 2026-12-02.
- **M5 - Audio.** Whisper (base, small) on ONNX Runtime, audio decoding, long files, speech model choice and removal in Settings (decisions 0031 to 0042; docs/manual/m5.md, android-device.md). `v0.4.0` 2026-12-05. Full plan: `docs/history/plan-M5.md`.
All pre-releases.
- Open from M0: `stacks/kotlin-multiplatform.md` for the newproject skill is the owner's call.

## M6 - Android camera

Goal: point the camera at text, get the text.

DoD: CameraX preview with permission flow; capture-and-recognise first, live recognition if performance allows; runs on a real device; the owner has tried it; released as `v0.5.0` (pre-release).

Planned 2026-12-06; one pull request per task, `docs/status.md` updated in each. Defaults until the owner says otherwise: Android only (no desktop webcam); in-app CameraX preview, not the system camera app (the brief wants the app to open the camera); the photo goes through the existing image path (`ImageInput`, `OcrEngine`, translation, online reader), so Result, translation, copy and save stay as they are; nothing is written to disk (the photo stays in memory, the app keeps no copy); the camera button appears only on a device that has a camera, the app stays installable without one; live recognition only if the spike gate says the phone can do it.

Design notes from the code (2026-12-06):
- `ImagePicker.pick()` returns an `ImageInput` from a system picker; a photo is the same value from another source. `AndroidImageDecoder` already decodes at 2048 px or less and applies EXIF orientation, so a JPEG with EXIF is enough. CameraX can write the JPEG to an `OutputStream` (in memory, EXIF included): to verify in the spike.
- The preview is Compose on Android only, so `ui` gets a slot, not CameraX: `App` takes an optional camera composable, and `AppState` holds whether it is open (survives rotation like the pickers, `MainViewModel` owns the controller). Back closes it.
- Photos differ from scans: perspective, blur, glare, low light. The detector levels tilt (`PageTilt`) but nothing is known of photos; M6 needs a photo fixture set first, as M4 needed handwriting fixtures.
- New dependencies: CameraX (Apache 2.0, to check against `config/allowed-licenses.json`), `CAMERA` permission. `architecture.md` and the manifest comment say "INTERNET only": update.
- OCR time per frame on the phone is unknown (PP-OCR on a page: measure; speech base took 5 s for 13 s of audio on the Redmi Note 11). Live recognition lives or dies on it.

Tasks:
1. **Camera spike** (`docs/spikes/m6-camera.md`, decision 0043; done 2026-12-06: live is no-go as continuous reading, phone figures open). CameraX license and APK growth; in-memory capture with EXIF; does the emulator's virtual scene camera run in the CI emulator; OCR time per frame on the phone and the emulator through a debug probe (like `AudioProbe`). Gate: record go or no-go for live recognition (go if a frame reads in about 1 s or less, else live is a repeated still).
2. **Seam and state** (done 2026-12-06; the open flag is a `Screen.Camera` on the back stack, so Back and rotation come for free). Camera slot in `App`, `AppState` open flag, `AppController.openCamera` and `photoTaken(ImageInput)` that sets the image like `pickImage`; "Take photo" next to "Choose image" when the host offers a camera; tests in `ui`.
3. **CameraX capture** (done 2026-12-06; the CI emulator may have no camera, `smoke-android.sh` handles both). `CameraScreen` in `androidApp`: permission flow (ask, rationale, denied for good: open app settings), preview, shutter, capture to memory, rotation, closed on Back; manifest (`CAMERA`, `uses-feature` not required); licenses; emulator smoke through the virtual scene if the spike allows (`scripts/smoke-android.sh`).
4. **Photo fixtures** (done 2026-12-07; glare is synthetic; Hebrew found no text when tilted, #108, fixed by decision 0044). Photos of print and handwriting taken with the phone (plain, dim, tilted, glare), kept in the style of the handwriting fixtures (README, the owner's content stays private if personal); opt-in test reports CER per case, never judges; compare with the scans.
5. **Capture aids** (done 2026-12-07; not yet run on a phone). Tap to focus, torch, pinch zoom, a review with "Use photo" or "Retake", and on a poor read of a photo ("looks wrong" card, decision 0011) a "Retake photo" next to the online-reader hint.
6. **Live recognition** (only after a go in task 1). `ImageAnalysis`, one frame in flight, latest frame only; the text read so far shows under the preview; "Use this text" freezes it and goes to Result; no translation while live; note on battery and heat.
7. **End to end and docs.** README, `architecture.md`, `CLAUDE.md` if needed, checklist `docs/manual/m6.md`.
8. **Hand test and v0.5.0.** Owner runs the checklist on the phone; fixes; `/release 0.5.0`.

## Later (unscheduled, only if wanted)

- Engine settings screen and further cloud engines (M4 brings the first, for reading, and the provider list; `gemini-3.5-flash-lite` was the other candidate).
- Online translation (idea 2026-11-23, not decided): an optional `Translator` calling a cloud service with the user's own key, off by default. Gains: no gaps (en to ja, en to he), better quality, no downloads. Costs: text leaves the device (opt-in, README), key storage, provider terms. The 2026-11-27 yes to an online path covers reading only.
- Microphone recording and live transcription, timestamps and subtitle export.
- Play Store listing, Windows code signing or installer, Linux packages (deb, AppImage). Each is an optional gate; v1 does not depend on them.
