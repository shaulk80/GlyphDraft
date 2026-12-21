# 0058: The image preview: zoom, pan and a turn that counts for the reading

Date: 2026-12-19. Status: proposed (M11 task 7; accepted by merging its pull request). Follows the owner's agreement of 2026-12-18 in `docs/plan.md` and the mock-up (`docs/mockups/m11/`). Completes 0056 and 0057.

## Decision

1. **The turn belongs to the image** (`ImageInput.quarterTurns`, clockwise, after the EXIF orientation). The file is not changed or encoded again. Every reader, on the device and online, decodes through one function that applies it (`ImageDecoder.decode(ImageInput)`), so what shows is what is read.
2. **A turned image is still the same file:** the text read from it stays, and the hint of a doubted reading can still read it again. Nothing is read by itself after a turn. While a step runs the image cannot be turned.
3. **The host decodes the picture** (`PreviewDecoder`), with the decoder that also reads it: 4096 pixels on the longer side at most on a computer, 2048 on Android. An image that cannot be shown says why in its place.
4. **Zoom from 50 % to 800 % of the fitted size,** by buttons, menu, Ctrl with plus, minus and 0, the mouse wheel (at the mouse) and two fingers. The image cannot be dragged out of its pane. Another image, or a turn, shows it whole again.
5. **The picture is drawn from half-size copies** (`PictureSizes`). Compose's filter qualities do not smooth a strong reduction (measured on the desktop at 1:7: whole letters vanish), and a phone photo in the pane is reduced about 1:8. The copies cost a third more memory.
6. **The phone shows the same preview on Home** until its workspace comes (task 10). One finger scrolls the screen while the image fits, and moves the image while it is zoomed.
7. **The desktop decoder reads from memory.** ImageIO put a temporary copy of the picture into the temp folder of the system (#69); the preview would have done that for every image that is opened.

## Accepted

- The turn goes in steps of 90 degrees. A tilted page is levelled by the reader (decision 0044).
- The zoom is not kept for an image that is opened again.
- On the phone the picture is softer than the photo at the largest zoom.

## Checked

- Tests of the turn (pixels, EXIF and turn together, the image sent online), of the zoom and its limits, of the copies, and click-throughs with buttons, menu, keys, wheel, mouse and fingers on both layouts.
- With the real models: a page stored on its side in each direction and turned upright is read like the original.
- The app's screen with the real decoder and reader: a photo lying on its side, opened, turned, read and zoomed.
- The Android smoke test turns the photo that it took.
- Not run: the preview by hand in the real window and on a real phone (hand test, task 9).
