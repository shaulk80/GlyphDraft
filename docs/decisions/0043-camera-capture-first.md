# 0043: Camera: capture first, live recognition only as a repeated still

Date: 2026-12-06. Status: **proposed** (M6 task 1; the owner accepts by merging the pull request). Evidence: `docs/spikes/m6-camera.md`.

- **Problem.** The plan for M6 asks whether the phone can read live camera frames (gate: a frame reads in about 1 s or less) and which CameraX parts to take.

## Decision

1. **CameraX 1.7.0** (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`; Apache 2.0). Task 3 moves it from `debugImplementation` to `implementation` and runs `checkLicense`, which does not cover debug-only dependencies.
2. **A photo goes in memory.** `ImageCapture` writes the JPEG with EXIF to a memory stream, which becomes an `ImageInput`; `AndroidImageDecoder` already applies the orientation. No file is written.
3. **Live recognition: no-go as a continuous reading.** On the desktop CPU a frame takes 0.8 to 2.3 s, a phone will not be faster, and frames without text give stray characters. Task 6 is reduced to what the numbers allow: an optional "live" mode that reads the latest frame again and again while the camera is held still (one frame in flight), with the text shown under the preview, or it is dropped. The owner decides when task 5 is done; the phone measurement (open in the spike note) comes first.
4. **No camera in CI is acceptable.** If the CI emulator has none, the smoke test only checks that the app starts and that the camera button is hidden (decision for task 3 after the first run).

Not chosen: sending frames to the online reader for live reading (costs money per frame, text leaves the device without a per-image choice).
