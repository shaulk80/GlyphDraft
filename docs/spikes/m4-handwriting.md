# M4 spikes: handwriting

## Task 2: on-device

Date: 2026-11-29. Code: `spikes/handwriting` (stand-alone Gradle build, not part of the product build). It compiles the product sources as they are, so detection, cropping, reading order and scoring are the app's. Everything ran on the JVM on Windows 10 (x64, i5-10600K, 4 ORT threads, greedy decoding). With the shipped models it reproduces the baseline of decision 0022 exactly.

From the repository root (`<bin>` is `.\spikes\handwriting\build\install\handwriting-spike\bin\handwriting-spike.bat`; the shipped models must be in `engine/build/test-models`):

```
python -I spikes/handwriting/download.py              # 2 GB into data/spike-models/m4, checked against models.tsv
.\gradlew -p spikes/handwriting installDist
<bin> bench handwriting "v5@960:shipped" "v6-small@960:v6-small+level" --rotate=15
```

All figures are CER % on the 41 handwriting fixtures unless said. Five pages per language are few: one misread word moves a mean by about a point, so differences of 1 to 2 points say little.

### Result

| Language | Samples | Shipped | Recommended | Setup | Against the bar (0022, answer 3) |
|---|---|---|---|---|---|
| English | real | 3.1 | 2.8 | v6 small detector and recognizer | good |
| German | AI-drawn | 0.4 | 1.3 | as above | experimental at best |
| French | AI-drawn | 9.7 | 0.9 | as above | experimental at best |
| Spanish | AI-drawn | 0.6 | 0.4 | as above | experimental at best |
| Chinese | AI-drawn | 0.0 | 0.0 | as above | experimental at best |
| Japanese | AI-drawn | 0.8 | 0.9 | as above | experimental at best |
| Russian | real | 20.9 | 19.7 | v6 small detector, shipped `eslav` | experimental |
| Hebrew | real | 64.1 | 64.1 | unchanged (no on-device candidate) | poor |

Recommendation:

1. Replace the v5 detector with **PP-OCRv6 small**, and the `latin` and `cjk` recognizers with **PP-OCRv6 small** (one 21 MB file for six languages). Keep `eslav` and Tesseract `heb`. The models read print and handwriting through today's pipeline, so by proposal 3 of decision 0022 there is no "Handwritten" switch: tasks 6 and 7 are not needed. German is where they are not "at least as good" as the shipped ones: handwriting 1.3 against 0.4, and `„` is lost.
2. Keeping `cjk` for Chinese and Japanese is equally good (0.0 and 0.8); replacing it is only about having one file less.
3. Order the lines in the levelled frame of the page (below). It fixes part of a fault that today's app also has on printed pages (#63).
4. No TrOCR for English: it needs its own pipeline, a switch and a download of 68 MB or more, to gain at most 1.6 points.

Russian stays experimental. **No TrOCR export** (owner, 2026-11-29): see "Russian".

### Recognizers (shipped v5 detector, input 960)

| Recognizer | MB | en | ru | de | fr | es | zh | ja | Read ms per page |
|---|---|---|---|---|---|---|---|---|---|
| shipped (`latin` 8.0, `eslav` 7.9, `cjk` 16.7) | | 3.1 | 20.9 | 0.4 | 9.7 | 0.6 | 0.0 | 0.8 | 77 |
| v6 tiny | 4.5 | 7.0 | | 2.2 | 4.0 | 0.8 | 1.6 | no kana | 31 |
| **v6 small** | 21.3 | 2.6 | | 0.5 | 1.4 | 0.4 | 0.5 | 1.4 | 73 |
| v6 medium | 76.7 | 2.3 | | 0.5 | 7.7 | 0.3 | 0.0 | 0.9 | 205 |
| v5 server | 84.7 | 3.6 | | | | | 0.5 | 0.7 | 3926 |
| shipped `cjk` on English | 16.7 | 3.8 | | | | | | | 76 |
| v5 `en` | 7.9 | 2.9 | | | | | | | 95 |
| v5 `cyrillic` | 8.1 | | 19.5 | | | | | | 94 |

- Printed fixtures: every row reads English, German, Russian, Chinese and Japanese at 0.0, as far as it reads the language.
- The committed printed fixtures have no French or Spanish, so five more pages (fr, es, de, Arial and Times, accented letters and marks) were drawn for this spike and not committed. French: 0.0 for `latin` and v6 small. Spanish: 1.5 for both, because neither reads `¡`. German: `latin` 0.0, v6 small 1.1, because `„` is not in the v6 dictionary (nor is `¡`).
- v6 has no Cyrillic. The v6 recognizers load into the product's `TextRecognizer` unchanged and their class counts match their dictionaries.
- On German handwriting v6 small drops some umlaut dots (`Apfel` for `Äpfel`), which `latin` does not.

### Detectors (input long side 960)

v6 detectors use the values of their `inference.yml` (threshold 0.2, box score 0.45, tiny 0.4, unclip 1.4); the shipped one uses 0.3, 0.6, 1.5.

| Detector, recognizer | Detector MB | Detect ms | en | ru | de | fr | es | zh | ja |
|---|---|---|---|---|---|---|---|---|---|
| v5, shipped | 4.8 | 129 | 3.1 | 20.9 | 0.4 | 9.7 | 0.6 | 0.0 | 0.8 |
| v6 tiny, shipped | 1.8 | 54 | 3.4 | 21.0 | 1.0 | 3.6 | 0.6 | 0.5 | 1.2 |
| v6 small, shipped | 9.9 | 86 | 3.0 | 19.7 | 0.4 | 2.9 | 0.6 | 0.0 | 0.8 |
| v6 medium, shipped | 62.0 | 351 | 3.8 | 20.2 | 0.9 | 2.5 | 0.6 | 0.0 | 1.2 |
| v5, v6 small | | | 2.6 | | 0.5 | 1.4 | 0.4 | 0.5 | 1.4 |
| v6 tiny, v6 small | | | 3.3 | | 1.1 | 2.1 | 0.4 | 0.0 | 0.5 |
| v6 small, v6 small | | | 2.8 | | 1.3 | 0.9 | 0.4 | 0.0 | 0.9 |
| v6 medium, v6 small | | | 3.3 | | 0.7 | 1.4 | 0.6 | 0.0 | 0.5 |

- Printed fixtures: all at 0.0, except German 0.4 with v6 tiny.
- A larger input does not help. The shipped detector gets worse (at 1280: ru 22.7, fr 18.8; at 2048: en 4.3, ru 28.1, fr 17.6); the v6 detectors move up and down without a trend (1280, 1600, 2048 measured). Keep 960.
- v6 small over v6 tiny: better on Russian rotated by 15° (26.5 against 36.5, shipped recognizer, level order) and on printed German, for 8 MB and about 30 ms.

### Line finding on slanted lines

Every page rotated by the program (white corners), which is cleaner than a tilted photo. "Level" groups the boxes into rows after taking out the page's tilt (`PageTilt`, which the product already uses for layout but not for reading order). On the unrotated pages it changes no figure.

| Rotation | Detector, recognizer, order | en | ru | de | fr | es | zh | ja |
|---|---|---|---|---|---|---|---|---|
| 5° | v5, shipped, today | 5.6 | 21.8 | 0.9 | 8.7 | 0.4 | 0.0 | 2.0 |
| 5° | v6 small, v6 small, level | 3.1 | | 0.9 | 0.9 | 0.3 | 0.0 | 0.5 |
| -8° | v5, shipped, today | 4.5 | 30.8 | 2.0 | 11.0 | 6.3 | 0.0 | 1.6 |
| -8° | v6 small, v6 small, level | 2.5 | | 2.3 | 0.5 | 0.3 | 0.0 | 0.5 |
| 15° | v5, shipped, today | **77.6** | **97.1** | 8.4 | 35.2 | 50.2 | 0.0 | 9.4 |
| 15° | v5, shipped, level | 75.7 | 97.1 | 8.4 | 31.8 | 41.8 | 0.0 | 1.6 |
| 15° | v6 tiny, v6 small, level | 2.7 | | 1.2 | 1.7 | 0.4 | 0.6 | 2.9 |
| 15° | v6 small, shipped, today | 2.9 | 32.8 | 3.0 | 7.5 | 7.3 | 0.0 | 11.4 |
| 15° | v6 small, shipped, level | 2.9 | 26.5 | 3.0 | 7.5 | 0.6 | 0.0 | 2.7 |
| 15° | v6 small, v6 small, today | 2.9 | | 0.8 | 0.7 | 7.1 | 0.6 | 9.2 |
| 15° | v6 small, v6 small, level | 2.9 | | 0.8 | 0.7 | 0.4 | 0.6 | 0.5 |

- At 15° the shipped detector gives boxes that span two lines and cuts other lines apart (#63). The v6 tiny and small detectors still find the lines (medium was not run with level order).
- Much of what is left with them is reading order: today's rows are formed by height on the photo, so a line can move before or into its neighbour. Printed pages show it too: at 15° the two Chinese fixtures average 21.3 with every detector today, and 0.0 with level order (v5, v6 tiny, v6 small); German with the shipped detector goes from 19.5 to 4.4.

### TrOCR for English

Lines from the shipped detector, one box per row (on these pages the rows already are single boxes). "Whitened": each line turned grey and stretched so that the paper is white and the darkest ink black.

| Model | Download MB | As cropped | Whitened | Read ms per page |
|---|---|---|---|---|
| small, int8 | 68 | 74.7 | 1.6 | 620 |
| small, fp32 | 251 | 68.2 | 1.2 | 740 |
| base, int8 | 340 | 32.3 | 22.1 | 2800 |
| base, fp32 encoder and int8 decoder | 596 | 3.8 | 3.2 | 2860 |

- **TrOCR fails on grey paper.** Whitening is required. The result does not hang on its setting: with the share of a line taken as darker than paper at 40, 50, 60, 75 and 85 %, small int8 scored 1.5 to 3.0 with the v5 and v6 small detectors. It reads the printed English fixtures at 0.0.
- **The int8 encoder of the base models loses most of the accuracy** (English and Russian alike). An export of our own must keep the base encoder in fp32 (fp16 not tried).
- Tighter crops (unclip 1.0, measured without whitening) were worse.
- The small model writes a space before punctuation (`following :`); a product would have to undo that. CER here ignores whitespace.

### Russian

| Setup (v5 detector unless said) | ru |
|---|---|
| shipped `eslav` | 20.9 |
| `eslav`, v6 small detector | 19.7 |
| v5 `cyrillic` | 19.5 |
| `eslav`, whitened | 18.6 |
| TrOCR base `kazars24`, int8 | 33.4 |
| the same, fp32 encoder | 23.4 |
| the same, fp32 encoder, whitened, v6 small detector | 27.4 |

- No setup reaches "good". The CTC ones lie within 2.3 points of each other, which five pages cannot tell apart.
- `kazars24` is the only Russian TrOCR found with a ready ONNX export (`Mievst/trocr-base-handwritten-ru-ONNX`). Neither it nor its base model has a license tag, so it cannot ship; it was measured as an indication. It has no key and value cache: 9 s per page, 1.2 GB.
- Two licensed candidates have no ONNX files and were **not measured**: `raxtemur/trocr-base-ru` (Apache 2.0; its card reports CER 6.6 to 9.3 on its own test sets) and `cyrillic-trocr/trocr-handwritten-cyrillic` (MIT; card: validation CER 25).
- **The owner decided on 2026-11-29 not to export them.** If one reached "good", the expected cost, judged from the base models measured here, is: a download of about 600 MB (fp32 encoder, int8 decoder), seconds per page on a desktop and probably far more on a phone, about 1 GB or more of memory, hosting of our own export, a TrOCR pipeline, and tasks 6 and 7.

### Auto-detect on handwriting

The baseline reads each page in its own language. When the language is not given, the product picks the model with the highest confidence on the two longest lines (measured here with the product's `chooseBest`; the Hebrew probe was left out). Printed fixtures: every pick can read its page in all setups. Handwriting:

| Detector and models offered | Russian pages given to a model without Cyrillic (of 5) |
|---|---|
| v5; `latin`, `eslav`, `cjk` (shipped) | 3, all to `cjk` |
| v6 small; `latin`, `eslav`, `cjk` | 4 (3 to `cjk`, 1 to `latin`) |
| v6 small; v6 small, `eslav` | 4, all to v6 small |

- **With the shipped models, auto-detect gives most handwritten Russian pages to the wrong one** (#64). The recommended models do not fix that and lose one more page.
- Every English, German, French, Spanish, Chinese and Japanese page got a model that can read it. Some Latin pages went to `eslav`, which reads Latin letters too (CER with the v5 detector: en 4.4, de 2.0, fr 4.4, es 1.5; `latin`: 3.1, 0.4, 9.7, 0.6).
- Checked with the app's engine, Hebrew probe included (`<bin> auto handwriting`): `ru-03` to `ru-05` come back as Spanish or English (CER 90 to 98), and all 6 Hebrew pages come back as English or French (CER 84 to 99). Only `he-01` and `he-school` of those 9 pages are marked low quality. All printed fixtures are detected correctly.

### Size, time, memory

One process per row (JVM with a 384 MB heap limit), five English pages unless said, time per page after one warm-up read.

| Setup | Download MB | Detect ms | Read ms | Peak working set MB |
|---|---|---|---|---|
| v5, `latin` (shipped) | 13 | 97 | 108 | 407 |
| v6 small, v6 small | 31 | 62 | 97 | 533 |
| v6 tiny, v6 small | 23 | 41 | 109 | 494 |
| v6 small, v6 medium | 87 | 71 | 262 | 593 |
| v6 small, TrOCR small int8 | 78 | 66 | 638 | 632 |
| v6 small, TrOCR small fp32 | 261 | 66 | 743 | 806 |
| v6 small, TrOCR base fp32 encoder | 606 | 67 | 2880 | 1515 |
| v5, `eslav` (shipped), Russian pages | 13 | 89 | 97 | 423 |
| v6 small, TrOCR `kazars24` fp32 encoder, Russian pages | 658 | 60 | 8860 | 1185 |

All PP-OCR models together: today 37 MB (detector, `latin`, `eslav`, `cjk`); recommended 39 MB (v6 detector, v6 recognizer, `eslav`), or 56 MB if `cjk` is kept.

### For task 5

1. Detector post-processing values belong to the model; the input size stays 960.
2. Level reading order, with a test on a slanted page.
3. `ReadQuality` thresholds and the line breaks of decision 0021 were set on v5 boxes; check both with v6 boxes (not measured here).
4. Auto-detect with the new set of models, above all on Russian and Hebrew (#64).
5. `„` and `¡` are lost, as described under "Recognizers".
6. Replaced packs change the download and leave old files in existing installs.

### Not measured

Linux, Android and any phone (time and memory above are desktop figures). Handwriting by people in German, French, Spanish, Chinese and Japanese. Beam search for TrOCR. The licensed Russian TrOCR models. A tilted photo (slant was made by rotating the image). Other thresholds for the v6 detectors than their own.

### Models

Commit-pinned URLs and SHA-256 sums: `spikes/handwriting/models.tsv`. PP-OCRv6 is tagged Apache 2.0; `Xenova/trocr-small-handwritten` MIT; `Xenova/trocr-base-handwritten` and the Russian export carry no tag.
