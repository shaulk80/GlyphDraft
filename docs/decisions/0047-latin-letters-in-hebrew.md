# 0047: Latin words inside Hebrew are read a second time with `eng`

Date: 2026-12-10. Status: proposed (M7 hand test, finding 1; the owner accepts by merging the pull request). Follows 0010 (Hebrew).

- **Problem.** Tesseract is opened with `heb`, which has no Latin letters: in a printed Hebrew page `A` came out as `\/`, `B` as `8`, `Windows` as Hebrew-like junk and an e-mail address as symbols.

## Looked at

Rendered Hebrew lines with Latin letters (Arial, Times New Roman, Tahoma) and the Hebrew fixtures.

- **A second language on the whole page** (`heb+eng`, `Hebrew+eng`, the `script/Hebrew` model): none reads every case, with it Hebrew words come out as Latin (`שבע` as `yaw`), and handwriting, already poor, gets worse.
- **A second read of the whole page with `eng`, merged word by word.** It cuts the words elsewhere than `heb`, glues a Hebrew prefix to the Latin word (`Windows-2` for `ב-Windows`) and gives right readings a confidence as low as 0.
- **`eng` on the doubtful words only.** `heb` reads printed Hebrew words with a confidence of 90 to 97; where it meets Latin it writes symbols, digits, or Hebrew with low confidence. Cut out and given to `eng`, those pieces read right, mostly with 90 or more.

## Decision

1. **The `heb` reading stands.** Words that follow each other with no Hebrew letter or a confidence under 80 make a stretch; `eng` (`tessdata_fast`, single-word mode) reads that area of the same level page (`LatinWords`). An area no wider than high is read as one character: on a book page the word mode doubted a lone `A` (`Ai` at 24, `WX` at 21), the character mode read it at 96.
2. **A Hebrew prefix stays.** In `ב-Windows` only what follows the hyphen is judged, and the area ends at the hyphen.
3. **The English text is taken** when it has a Latin letter and a confidence of 50 or more; an e-mail or web address at any confidence. A lower bar let noise in on the Hebrew glare photo (25.6 to 43.0 % wrong; with 50 it is as before). A lone capital read twice (`Cc`) is read once; a sentence mark read at the left end goes to the end.
4. **Only print.** The second reading is made when the mean `heb` confidence of the page is 0.65 or more (handwriting measured 0.34 to 0.63). The probe of auto-detect stays `heb` alone.
5. **The Hebrew pack holds both files**, about 5 MB instead of 1. An install of 0.5 or earlier counts as outdated (`earlierPaths`) and is offered the download.

## Not covered

- Measured on rendered pages, one fixture and one photographed book page of the owner (5 of 6 Latin letters right; `B` behind a maqaf stayed `3`). The owner then read it on the computer and the phone: OK (2026-12-10).
- On that page `heb` alone also read `30` as `0` and `100` as `0`, and lost parts of three lines (#125). This change does not touch that.
- The full stop right after an e-mail or web address at the end of a sentence can be lost, as can a `?` behind a Latin word.
- A word that `eng` reads right but doubts, seen before a `?` or a full stop in some fonts (`Wi-Fi`, `ב-Windows.`), stays as `heb` wrote it: junk is easier to see than a wrong word.
- Some lone letters still read wrong (`D` as `L`, `G`), the more so on a line that is mostly Latin. `A, B` can lose its space.
- A page that is mostly Latin letters can probe under the 0.8 of auto-detect and not be taken for Hebrew, as before. Choose "Hebrew".
- Letters with marks that `eng` does not know (umlauts) come out without them.

## Tests

`LatinWordsTest` (stretches, areas and rules, no model), `FixtureHebrewTest` and `FixtureEngineTest` (`he-latin`, with and without a language), `RetiredModelFilesTest` (the update offer).
