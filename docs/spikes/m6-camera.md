# M6 task 1: camera spike

Date: 2026-12-06. Code: `androidApp/src/debug/.../CameraProbeActivity.kt` (debug builds only; CameraX is a `debugImplementation` for now). Gate: decision 0043.

## How to run

With an emulator or a device attached (the debug APK, then the files below into the app's files folder through `run-as`):

```
adb install -r -g androidApp\build\outputs\apk\debug\androidApp-debug.apk
adb shell am start -n com.glyphdraft.app/.CameraProbeActivity --es lang en --es images en-clean.png,en-01.jpg --ei stills 3 --ei frames 8
adb logcat -d -s GlyphDraftProbe:V
```

`images`: OCR time of files in the app's files folder, three runs each. `stills`: photos taken with `ImageCapture` into a memory stream. `frames`: frames of `ImageAnalysis` (1280x720 asked, one frame in flight, latest only), each turned into an upright JPEG and read. The probe downloads the reading model it needs. Machine: Windows 10, i5-10600K; emulator `Medium_Phone_API_37.0` (x86_64, 2 GB, back camera `virtualscene`). **No phone was attached**: the phone figures are still open.

## Results

| Question | Answer |
|---|---|
| CameraX license | Version 1.7.0 (Google Maven, stable since 2026-11-18). All modules and their dependencies (guava-android, concurrent-futures, lifecycle, viewfinder) are Apache 2.0; `camera-core` also lists the 3-clause BSD license. `checkLicense` passes with CameraX as `implementation`. **It does not look at `debugImplementation`**, so the check says nothing until task 3 moves CameraX to `implementation`. |
| APK growth | Debug APK 124.1 MB (2026-12-05) to 128.6 MB: about 4.5 MB. Native libraries: three, 100 KB for both ABIs. Release size is measured in task 3. |
| Capture into memory | Works: `OutputFileOptions.Builder(OutputStream)`. No file stays, but CameraX goes through a temporary one (corrected 2026-12-07, decision 0043). The JPEG carries EXIF (orientation 6 for a portrait phone); `AndroidImageDecoder` applies it, so a still goes into `ImageInput` as it is. Emulator: 1280x960, 198 KB. First photo 3 to 7 s (the camera warms up), later 0.8 to 2.3 s with `CAPTURE_MODE_MINIMIZE_LATENCY`. |
| Frames | `ImageAnalysis` gave 1280x960 (4:3; the 16:9 request was not met on the emulator), `rotationDegrees` 90. `ImageProxy.toBitmap()`, rotation and JPEG at 90 % take 0.05 to 0.2 s. |
| Emulator camera | Preview, capture and analysis ran together on the back camera (`virtualscene`) and on the front one. The virtual scene shows a room, not text: its poster could not be steered in front of the camera headless (the orientation sensor did not move it), so **no photo of text was read**. That is task 4's work, with phone photos. |
| Camera in the CI emulator | **Not tried** (CI creates its own AVD, `hw.camera.back` is not known to be `virtualscene`). Task 3 finds out in the first CI run; if there is no camera, the smoke test checks only that the app starts. |
| OCR time per image, emulator | `en-clean.png` (1100x272, 128 chars): 1.3 to 1.9 s. `handwriting/en-01.jpg` (2047x917): 3.1 to 4.1 s. A 1280x960 frame of a room: 0.8 to 2.3 s (no text found, or one stray character: `M`, `n`, a Chinese character). |
| Memory | The process peaks at 593 MB with the reading models and the camera. |

## Reading the numbers

- The emulator runs on the desktop CPU, which is faster than a Snapdragon 680. On the desktop CPU one frame costs more than the gate's 1 s. A phone will not be faster.
- A frame with no text is not free (the detector runs) and gives stray characters now and then. A live view would show noise whenever the camera moves over something that is not text.
- Still capture is quick enough (under 1 s after warm-up) to be the base of the feature.

## Open

- OCR time and camera behaviour on the Redmi Note 11 (`CameraProbeActivity` runs there; it needs the debug APK, which replaces the release APK and its models: a different signature). Live recognition was dropped without this figure (2026-12-07, decision 0043).
- The photo fixtures (task 4) will say how well photos read at all.
