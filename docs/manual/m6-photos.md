# M6 photo shot list

What to photograph with the phone for the photo fixtures (M6 task 4, `engine/src/test/resources/fixtures/photos/README.md`). Photos of texts that already exist as fixtures, so the expected text is known and the result can be compared with the scan.

## How to take them

- Use the phone's own camera app, the main camera, no filters, no HDR "enhance" if it can be switched off, no flash.
- Print texts: print the PNG on A4 paper (the file is the same text as the scan; print it large enough to read, one page each). Hold the phone as you would to read a sign: about 30 cm from the page, the text filling most of the frame.
- Handwriting: the pages you photographed for M4 (`en-03`, `ru-03`, `he-03`) already are the **plain** case, so only dim and tilted are new. Photograph the paper originals, not a screen, and crop to the text the same way as the old photos, so that only the light and the angle differ.
- Keep the page alone in the frame: no other text, no names, no screens.
- Conditions: **plain** is even daylight or lamp light, the phone steady. **dim** is a dim room, no flash (the paper reads about 120 to 150 of 255). **dark** is a weak lamp and no flash (about 50 to 90 of 255). **tilted** is the phone held at about 30 to 40 degrees to the page, so the page shows in perspective. **glare** is a lamp or window reflected on the paper so that a bright patch covers part of the text.
- One photo per row. If a shot is blurred, take it again.

## Print (done 2026-12-07)

One page with all four texts, cut apart afterwards. No `dim` shots: print reads without errors even in `dark`. `glare` is made by `scripts/fixtures/AddGlare.java`, because the phone evens real glare out.

| Text (PNG to print) | plain | dim | dark | tilted | glare |
|---|---|---|---|---|---|
| `en-clean` (English) | done | not needed | done | done | script |
| `de-clean` (German) | done | not needed | done | done | script |
| `ru-clean` (Russian) | done | not needed | done | done | script |
| `he-clean` (Hebrew) | done | not needed | done | done | script |

## Handwriting (9, done 2026-12-06)

| Page | plain | dim | dark | tilted |
|---|---|---|---|---|
| `en-03` (English, cursive, lined) | exists | done | done | done |
| `ru-03` (Russian, cursive, lined) | exists | done | done | done |
| `he-03` (Hebrew, cursive, lined) | exists | done | done | done |

## Handing them over

Copy the photos into one folder, for example `C:\Vibe\z_tmp\GlyphDraftTests\Photos`, named `<text>-<condition>` (`en-clean-dim.jpg`, `he-03-tilted.jpg`; the phone's own format is fine, HEIC excepted: set the camera to JPEG). Then tell me the folder. I turn each one into a fixture with the preparation tool, look at the result with you, and write the report.

The photos become public with the repository: tell me if one shows anything you do not want published.
