# Photo fixtures

Phone photos (`<name>.jpg`) of pages whose text and scan already are fixtures, and `manifest.tsv`. `PhotoBaselineTest` reads each photo and the scan of the same text with the shipped models and reports both character error rates, so the table shows what the camera costs; accuracy never fails a test. The shot list is `docs/manual/m6-photos.md`.

## Manifest columns

| Column | Values |
|---|---|
| `name` | `<source>-<condition>`, for example `en-clean-dim`; the same source and condition twice get a number (`en-clean-dim-2`) |
| `source` | The fixture the photo shows, below `fixtures`: `en-clean` (a printed text, scan `en-clean.png`) or `handwriting/en-03` (a handwritten page, scan `handwriting/en-03.jpg`). Its `.txt` is the expected text, so a text is never copied |
| `language` | `en`, `de`, `ru`, `he` |
| `kind` | `print` or `handwriting` |
| `condition` | `plain` (steady, even light), `dim` (a dim room, no flash, the paper at about 120 to 150 of 255), `dark` (a weak lamp, no flash, the paper at about 50 to 90 of 255), `tilted` (the phone held at an angle, the page in perspective) or `glare` (a bright patch over the middle of the text; synthetic, see below) |
| `case` | `exact` or `either`, as in `handwriting/manifest.tsv` for the same page (`either` for `ru-01` and `ru-02` only) |

For a handwritten page the comparison is the page that already is a fixture (`handwriting/en-03.jpg`, itself a photo, the plain case), so only the other conditions are added here and its row in the report reads as a difference from that photo.

## Adding a photo

1. Make the image with `java scripts/fixtures/PrepareHandwriting.java <input> engine/src/test/resources/fixtures/photos/<name>.jpg`. It turns the photo upright, limits the long side to 2048 pixels and writes a JPEG without metadata (a phone records the place and time); never copy a photo in directly. Look at the result.
2. Add the manifest row. Check that the page shows the text of `source` and nothing else readable: no names, addresses, screens or documents in the frame.
3. Add the photo to the table below.

A phone evens real glare out (a shot almost against a bright lamp showed none), so a `glare` image is made from the `plain` fixture with `java scripts/fixtures/AddGlare.java <name>-plain.jpg <name>-glare.jpg`. After a `plain` photo changes, make its `glare` image again.

`PhotoFixturesTest` checks the manifest against the folder, the size, and that no metadata is left.

## Photos

| Photos | Origin and consent | Checked |
|---|---|---|
| `en-clean-*`, `de-clean-*`, `ru-clean-*`, `he-clean-*`: `plain`, `dark`, `dark-2`, `tilted` | Phone photos by the owner of one printed A4 page with the four texts (the lines of the `*-clean.txt` fixtures), cut to one text each; `dark` and `dark-2` are two dim-room shots without flash (paper about 75 and 60 of 255). In `tilted` the neighbouring texts are painted over with flat paper colour, as on the handwritten pages. Approved by the owner (2026-12-07). | Looked at by an AI agent: one text each, nothing cut off |
| `*-clean-glare` | Synthetic, from `*-clean-plain` with `AddGlare.java`. | Looked at by an AI agent |
| `en-03-dim`, `ru-03-dim`, `he-03-dim` | Phone photos by the owner of the original handwritten pages `en-03`, `ru-03`, `he-03` (the pages of `handwriting/`), in a dim room without flash, cropped to the text; the owner approved their use as test fixtures (2026-12-06). | Looked at by an AI agent: one block each, nothing cut off |
| `en-03-dark`, `ru-03-dark`, `he-03-dark` | The same pages under a weak lamp, no flash, cropped to the text (`ru` shows some motion blur); approved by the owner (2026-12-06). | Looked at by an AI agent: one block each, nothing cut off |
| `en-03-tilted`, `ru-03-tilted`, `he-03-tilted` | The same pages with the phone held at about 30 to 40 degrees. The lines of neighbouring blocks that a rectangle could not cut away are painted over with flat paper colour (cut lines along the ruling), so these show no ruled lines in that area and are a little cleaner than a real photo. | Looked at by an AI agent, approved by the owner (2026-12-06) |
