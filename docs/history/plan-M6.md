# M6 - Android camera (full plan, closed 2026-12-08)

Goal: point the camera at text, get the text.

DoD: CameraX preview with permission flow; capture-and-recognise (no live recognition, decision 0043); runs on a real device; the owner has tried it; released as `v0.5.0` (pre-release).

Planned 2026-12-06; one pull request per task, `docs/status.md` updated in each. Defaults until the owner says otherwise: Android only (no desktop webcam); in-app CameraX preview, not the system camera app (the brief wants the app to open the camera); the photo goes through the existing image path (`ImageInput`, `OcrEngine`, translation, online reader), so Result, translation, copy and save stay as they are; the app writes no file (the photo stays in memory; CameraX's own temporary file is in decision 0043); the camera button appears only on a device that has a camera, the app stays installable without one; no live recognition (dropped 2026-12-07, decision 0043).

Design notes from the code (2026-12-06):
- `ImagePicker.pick()` returns an `ImageInput` from a system picker; a photo is the same value from another source. `AndroidImageDecoder` already decodes at 2048 px or less and applies EXIF orientation, so a JPEG with EXIF is enough. CameraX can write the JPEG to an `OutputStream` (in memory, EXIF included): to verify in the spike.
- The preview is Compose on Android only, so `ui` gets a slot, not CameraX: `App` takes an optional camera composable, and `AppState` holds whether it is open (survives rotation like the pickers, `MainViewModel` owns the controller). Back closes it.
- Photos differ from scans: perspective, blur, glare, low light. The detector levels tilt (`PageTilt`) but nothing is known of photos; M6 needs a photo fixture set first, as M4 needed handwriting fixtures.
- New dependencies: CameraX (Apache 2.0, to check against `config/allowed-licenses.json`), `CAMERA` permission. `architecture.md` and the manifest comment say "INTERNET only": update.
- OCR time on the phone was never measured (speech base took 5 s for 13 s of audio on the Redmi Note 11): note it in the hand test.

Tasks:
1. **Camera spike** (`docs/spikes/m6-camera.md`, decision 0043; done 2026-12-06: live is no-go as continuous reading, phone figures open). CameraX license and APK growth; in-memory capture with EXIF; does the emulator's virtual scene camera run in the CI emulator; OCR time per frame on the phone and the emulator through a debug probe (like `AudioProbe`). Gate: record go or no-go for live recognition (go if a frame reads in about 1 s or less, else live is a repeated still).
2. **Seam and state** (done 2026-12-06; the open flag is a `Screen.Camera` on the back stack, so Back and rotation come for free). Camera slot in `App`, `AppState` open flag, `AppController.openCamera` and `photoTaken(ImageInput)` that sets the image like `pickImage`; "Take photo" next to "Choose image" when the host offers a camera; tests in `ui`.
3. **CameraX capture** (done 2026-12-06; the CI emulator may have no camera, `smoke-android.sh` handles both). `CameraScreen` in `androidApp`: permission flow (ask, rationale, denied for good: open app settings), preview, shutter, capture to memory, rotation, closed on Back; manifest (`CAMERA`, `uses-feature` not required); licenses; emulator smoke through the virtual scene if the spike allows (`scripts/smoke-android.sh`).
4. **Photo fixtures** (done 2026-12-07; glare is synthetic; Hebrew found no text when tilted, #108, fixed by decision 0044). Photos of print and handwriting taken with the phone (plain, dim, tilted, glare), kept in the style of the handwriting fixtures (README, the owner's content stays private if personal); opt-in test reports CER per case, never judges; compare with the scans.
5. **Capture aids** (done 2026-12-07). Tap to focus, torch, pinch zoom, a review with "Use photo" or "Retake", and on a poor read of a photo ("looks wrong" card, decision 0011) a "Retake photo" next to the online-reader hint.
6. **Live recognition**: dropped by the owner 2026-12-07 (decision 0043).
7. **End to end and docs** (done 2026-12-07). README, `architecture.md`, `CLAUDE.md`, checklist `docs/manual/m6.md`; the camera screen was run on the emulator.
8. **Hand test and v0.5.0** (done 2026-12-08). Owner ran the checklist on the phone, no fixes needed; `v0.5.0` published.
