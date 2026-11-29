# 0023: PP-OCRv6 models, and what changes with them

Date: 2026-11-29. Status: proposed (M4 task 5; the owner accepts by merging the pull request). Follows the gate of 0022; changes 0007 (packs), 0008 (reading order), 0009 (auto-detect), 0011 (low-quality hint) and 0021 (line breaks).

- **Problem.** The gate of 0022 chose new on-device models. With them come a changed download for existing installs, boxes of another size, slanted pages read in the wrong order (#63) and handwriting that auto-detect gives to the wrong model (#64).

## Decision

1. **Models.** PP-OCRv6 small detector (9.9 MB) and PP-OCRv6 small recognizer (21.3 MB, with its dictionary) for English, German, French, Spanish, Chinese and Japanese; `eslav` (PP-OCRv5) and Tesseract `heb` stay. The detector's post-processing values come from its `inference.yml` (threshold 0.2, box score 0.45, unclip 1.4); the input's long side stays 960.
2. **One pack, `latin-cjk`**, replaces `latin` and `cjk`: it is one file, and two packs of the same files would install each other. Six languages are a 31 MB download (before: 13 and 21 MB), Russian is 18 MB.
3. **Updates.** A pack that an earlier version had installed and that now lacks files is *outdated* (`ModelCatalog.outdatedPackIds`, told by `PackManifest.earlierPaths` on disk). Auto-detect offers all outdated packs before it reads, and the dialog says why; without this, an update left Hebrew as the only installed pack and read every page as Hebrew without an offer (seen on the emulator). A chosen language offers its pack as before.
4. **Old files** (`ModelManifest.retiredPaths`) are deleted at start, only the named files and their empty folders. The old `latin` and `cjk` recognizers stay until the new pack is installed, because they are what tells the app to ask.
5. **Reading order** (#63): rows are formed as the boxes would lie on a level page (`PageTilt`), not by their height on the photo.
6. **Auto-detect** (#64): a pack that reads the two probe lines mostly in a script that only it serves, not Latin, with at least 4 letters of it, wins over confidence. Every recognizer knows Latin letters and writes them for text it cannot read; On the probe lines `eslav` wrote Cyrillic on all handwritten Russian pages (94 % of the letters or more) and on no page of another language; on the mixed printed page, which counts as Russian, 53 %.
7. **Low-quality hint:** a reading by `latin-cjk` with a mean confidence under 0.85 counts as wrong. It gave handwritten Hebrew 0.60 to 0.75 and every fixture it reads rightly 0.94 or more. The Russian recognizer's confidence is not used (down to 0.51 on handwritten Russian it reads usefully). The density bars (1.2, 0.8) stay: right readings give 1.9 to 3.4 (Chinese and Japanese 1.07 to 1.6), wrong readings of printed pages up to 0.67.
8. **Line breaks:** the figures of 0021 stay. On drawn English, Russian and Chinese pages (line spacing 1.2 to 2.0) v5 and v6 boxes gave the same running text. On handwriting v6 boxes are up to 23 % thinner, so more lines count as long, and two dash lists written without a space after the dash were joined. Now two lines in a row that start with a dash keep their break.

## Results

Handwriting fixtures, CER %, each page in its own language: English 2.8 (before 3.1), Russian 19.7 (20.9), Hebrew 64.1 (64.1), German 1.3 (0.4), French 0.9 (9.7), Spanish 0.4 (0.6), Chinese 0.0 (0.0), Japanese 0.9 (0.8); the figures of the spike. Printed fixtures: all at 0.0. Auto-detect: all 35 pages that are not Hebrew come back in their language without a warning; the 6 Hebrew pages come back in another language, all marked low quality. A Chinese printed page turned by 15 degrees went from 43 % to 0.0.

## Not covered

- **Handwritten Hebrew is still not detected**, only doubted: the Tesseract probe gives it 0.34 to 0.63 and gives pages of other languages up to 0.69 with Hebrew letters, so a lower bar does not separate them.
- The script rule, the 0.85 bar and the dash rule were set on the fixtures they were measured on. A photo with specks read as junk can pull the mean confidence under the bar; Latin capitals that look Cyrillic could go to `eslav` (not seen).
- `„` and `¡` are not read (not in the v6 dictionary), and v6 drops some umlaut dots in German handwriting.
- The offered size counts the shared detector once per pack and the Russian recognizer that is already there, so two outdated packs show 46.6 MB and download 29.7.
- Whoever declines the offer is asked again at the next auto-detect; choosing an installed language reads without it. Going back to an older version downloads its models again.
- The update path was run on Windows (packaged app, old data folder) and, before rule 3, on the Android emulator; the offer after an update is tested with the stub catalog only.

## Tests

`ReadingOrderTest` (slanted rows), `FixtureEngineTest` (slanted printed pages, auto-detect on the handwriting fixtures, wrong-pack cases), `PaddleReaderTest` (script rule), `ReadQualityTest`, `PageLayoutTest` (dash lines), `RetiredModelFilesTest` (cleanup and outdated packs), `AppControllerTest` and `ClickThroughTest` (the offer after an update).
