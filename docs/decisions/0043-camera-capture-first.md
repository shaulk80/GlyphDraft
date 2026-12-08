# 0043: Camera: capture only, no live recognition

Date: 2026-12-06. Status: **accepted** (M6 task 1); point 3 closed by the owner on 2026-12-07: live recognition is dropped. Evidence: `docs/spikes/m6-camera.md`.

- **Problem.** The plan for M6 asks whether the phone can read live camera frames (gate: a frame reads in about 1 s or less) and which CameraX parts to take.

## Decision

1. **CameraX 1.7.0** (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`; Apache 2.0). Task 3 moves it from `debugImplementation` to `implementation` and runs `checkLicense`, which does not cover debug-only dependencies.
2. **A photo goes in memory.** `ImageCapture` writes the JPEG with EXIF to a memory stream, which becomes an `ImageInput`; `AndroidImageDecoder` already applies the orientation. The app writes no file. CameraX 1.7.0 itself does (found 2026-12-07 in its code, `JpegBytes2Disk`): the JPEG goes to a temporary file in the app's private cache, gets its EXIF there, is copied to the stream and deleted. The owner accepts this (2026-12-08, `docs/manual/m6.md`).
3. **No live recognition** (owner, 2026-12-07, after task 5; M6 task 6 is dropped). On the desktop CPU a frame takes 0.8 to 2.3 s, a phone will not be faster, and frames without text give stray characters. The reduced form that was still open (reading the latest frame again and again while the camera is held still) is not built either: a photo with "Use photo" or "Retake" serves the goal. The phone was never measured; a much faster reading there would be the reason to look again.
4. **No camera in CI is acceptable.** If the CI emulator has none, the smoke test only checks that the app starts and that the camera button is hidden (decision for task 3 after the first run).

Not chosen: sending frames to the online reader for live reading (costs money per frame, text leaves the device without a per-image choice).
