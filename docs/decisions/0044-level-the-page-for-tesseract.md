# 0044: A tilted page is turned level before Tesseract reads it

Date: 2026-12-07. Status: proposed (#108; the owner accepts by merging the pull request). Follows 0010 (Hebrew).

- **Problem.** Tesseract found no text on a Hebrew page tilted by about 10 degrees or more, which a hand-held camera shot easily is.

## Decision

1. **`PageLeveller` turns the whole image** before `TesseractHebrewReader` hands it over, the probe of auto-detect included. The PP-OCR path is unchanged: it cuts out each line along its own angle.
2. **The tilt is told from the pixels**: the angle along which the ink (pixels darker than their surroundings by a share of the brightness there) is most concentrated in rows. The PP-OCR detector could tell it too, but a Hebrew-only install does not have it. No new dependency.
3. **Under 2 degrees nothing is done**, so straight pages are read exactly as before: the lines of straight handwriting measure up to 1.5 degrees.
4. A page that is turned is first made at most 3000 pixels long, to bound the memory of the turned canvas on a phone.

## Measured and not covered

Printed Hebrew turned by -40 to 40 degrees reads at 0.0 % (`FixtureHebrewTest`); the photo `he-clean-tilted` went from no text to 0.0 %, `he-03-tilted` (handwriting) from no text to 88 %, near the 79 % of the same page straight. One angle serves the whole page, so strong perspective stays partly tilted. Tilts beyond 45 degrees and pages on their side or upside down are not handled.
