# M4 spikes: handwriting

## Task 2: on-device

Date: 2026-11-29. Code: `spikes/handwriting` (stand-alone Gradle build, not part of the product build). It compiles the product sources as they are, so detection, cropping, reading order and scoring are the app's. Everything ran on the JVM on Windows 10 (x64, i5-10600K, 4 ORT threads, greedy decoding). With the shipped models it reproduces the baseline of decision 0022 exactly. "Shipped" and `v5` mean the models of 0.2; since M4 task 5 the app has others and its tests no longer download those, and rows are formed level in the app too (decision 0023).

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

## Task 3: cloud

Date: 2026-11-29. `spikes/handwriting/cloud` (Python, standard library) asks the providers and saves the answers; the spike's `score` command scores them with the app's `HandwritingScore`. The answers are in `data/spike-readings/m4` (git-ignored). From the repository root (`<bin>` as above):

```
python spikes/handwriting/cloud/read.py claude-sonnet-5-5:low:written gemini-3.5-flash-lite:minimal:written
python spikes/handwriting/cloud/read.py claude-sonnet-5-5:low:written --pages=ai
<bin> score data/spike-readings/m4 --out=data/spike-readings/m4-report
```

### How the providers were asked

- **Gemini:** the `generateContent` API with a free-tier key (`GEMINI_API_KEY`), the fixture as it is (long side up to 2048 pixels, no metadata), a thinking level.
- **Claude:** Claude Code 2.1.332, headless, signed in with the owner's Pro plan. The image was part of the message (no Read tool, unlike the run decision 0022 intended), no tools, Claude Code's system prompt replaced, one new session and one request per page. Claude Code still adds about 720 input tokens; the image's token count matches the full resolution. **An indication only:** the API itself was not asked. Seconds are the API time Claude Code reports; USD are the tokens, the added ones included, at list prices.
- **Prompts** (in `read.py`): `written` asks for the text as written; `both` for the text as written and then with the writer's mistakes corrected.
- One run per page and setting. The accuracy figures are CER % unless said.

### Real samples (`written`)

16 pages: 5 English, 5 Russian, 6 Hebrew. "Strange words" is the share of the Hebrew words read that are not on the page, misread and invented alike.

| Model, level | en | ru | he | Strange words, he % | Median s | USD per 100 pages |
|---|---|---|---|---|---|---|
| `claude-sonnet-5-5`, low | 0.0 | 0.2 | **0.5** | 1.8 | 1.0 | 0.67 |
| `claude-opus-5-5`, low | 0.0 | 0.0 | 0.7 | 4.7 | 1.1 | 1.30 |
| `claude-opus-5-5`, medium | 0.0 | 0.3 | 2.0 | 3.6 | 2.3 | 2.00 |
| `claude-haiku-5-5`, low | 0.1 | 1.6 | 31.4 | 38.2 | 0.9 | 0.05 |
| `claude-haiku-5-5`, medium | 0.1 | 2.0 | 27.4 | 43.1 | 0.9 | 0.05 |
| `gemini-3.5-flash-lite`, minimal | 0.0 | 0.0 | **6.2** | 22.3 | 2.6 | 0.05 |
| `gemini-3.5-flash-lite`, high | 0.2 | 0.0 | 7.3 | 26.3 | 6.7 | 0.41 |
| `gemini-4-hydrogen`, medium (8 pages) | not read | 0.0 (3 p.) | 0.6 (5 p.) | 5.5 | 10.6 | 1.32 |
| `gemini-3.8-flash`, low (6 pages) | not read | 0.0 (1 p.) | 22.1 (5 p.; 2.6 without the empty answer) | 12.6 | 87.1 | 0.14 |
| on-device, recommended by task 2 | 2.8 | 19.7 | 64.1 | | | none |

**Drawn pages** (25: German, French, Spanish, Chinese, Japanese): Sonnet low, Opus low, Haiku low and Flash-Lite minimal all stay at or under 0.2 % in every language. Hydrogen and 3.8 Flash did not read them.

### Findings

1. **The online reader meets the bar where the on-device models do not.** Sonnet, Opus and Flash-Lite are "good" (up to 10 %) in Russian and Hebrew; so is Hydrogen on the pages it read. Haiku is poor in Hebrew.
2. **Invented text.** Haiku turned parts of `he-04` into sentences of other words, and wrote an unrelated line for `he-05` (CER 83). Flash-Lite, on the long page `he-school`, read the year תשפ"ז as תשפ"ד and replaced many words. `gemini-3.8-flash` answered `he-05` with nothing (finish reason `OTHER`; counted as 100 %). Sonnet and Opus invented little, but a swapped word can turn the meaning (Opus, long page: "my culture" read as "your culture").
3. **"As written" is not literal.** Of 9 mistakes of the writer (`cloud/mistakes.tsv`), the text as written kept: Flash-Lite 7, Sonnet 7, Opus 6, Haiku 4 (low), Hydrogen 1 of the 6 on its pages. A lost one is either silently corrected (Sonnet, Opus and Hydrogen all wrote the meant word on `he-05`) or misread. Sonnet also wrote the block capitals of `ru-01` in normal letters, which that fixture allows.
4. **More thinking did not help.** Opus at medium was worse than at low (long page: lines out of order, 36 s). Flash-Lite at high cost eight times as much for the same quality. Haiku at medium stayed poor. Hydrogen was run at medium only.
5. **A rerun is close.** The six Hebrew pages a second time: Sonnet 0.6 (first 0.5), Flash-Lite 6.5 (6.2).
6. **Availability, free Gemini tier.** `gemini-4-hydrogen` refused 13 requests as busy (503), answered 8, then its daily quota was used up. `gemini-3.8-flash` refused 14 as busy, answered 6, took well over a minute at the median and was stopped. Flash-Lite answered all its requests, some after a retry. Claude through the plan answered all of about 210 requests; the plan's five-hour window went from 20 to 43 % and the weekly one from 42 to 45 %, the agent's own session included.

### Correction (`both`, 16 real pages)

Of the 9 mistakes, 6 can be noticed from the page itself (spelling, grammar or sense) and 3 cannot (the words as written read correctly, for example "have one" where "own one" was meant), so a good correction mends the first and leaves the second.

| Model, level | Visible mended, of 6 | Hidden changed | Word runs changed | he as written (`written` run) | USD per 100 pages |
|---|---|---|---|---|---|
| `claude-sonnet-5-5`, low | 5 | 0 of 3 | 17 | 0.6 (0.5) | 1.09 |
| `claude-opus-5-5`, low | 6 | 1 of 3 | 17 | 2.1 (0.7) | 1.79 |
| `claude-haiku-5-5`, low | 2 | 0 of 3 | 30 | 26.9 (31.4) | 0.08 |
| `gemini-3.5-flash-lite`, minimal | 1 | 1 of 3 | 23 | 6.2 (6.2) | 0.07 |

- The one Sonnet left is the mildest: "две больших" on `ru-05`.
- On the long Hebrew page the corrected text goes beyond the listed mistakes. Many further changes are spelling or grammar fixes, but some are guesses: Opus turned an unfinished word into "and play". The text as written must stay on show (decision 0022, proposal 6).
- The agent made the list of mistakes; the owner checked it and agrees with all of it (2026-11-29).
- Asked for both texts, Opus moved a boxed note of the long page to another place.

### Limits of these figures

- One person wrote the English and Russian pages and five of the six Hebrew ones, copying short texts written for this project. A language model can guess such text from its context, so the figures probably flatter it. With figures this low the fixtures hardly separate the best models.
- Claude was measured through Claude Code only. The Gemini paid tier (other availability, other data use) was not measured.
- Not measured: Hydrogen on `he-04`, `ru-04`, `ru-05`, English and the drawn pages, and at low effort (the quota resets daily; the same command reads only the missing pages); 3.8 Flash on most pages; OpenAI (no key); printed pages; images larger than the fixtures.

### Proposal for the gate

As proposed to the owner, who accepted it on 2026-11-29 and added that the providers form a list a user can later choose from (decision 0022, "Gate").

| Language | On-device (task 2), shipped as | Online reader (Sonnet, indication) |
|---|---|---|
| English | good (2.8) | 0.0 |
| German, French, Spanish, Chinese, Japanese | experimental (AI-drawn samples only) | up to 0.2 (AI-drawn) |
| Russian | experimental (19.7) | 0.2 |
| Hebrew | poor (64.1) | 0.5 |

1. **Provider: Anthropic, `claude-sonnet-5-5` at low effort.** The best Hebrew figure among the settings that read all pages; its correction mended 5 of 6 visible mistakes and left the 3 hidden ones; about a second per page. Against it: a paid Console key (no free tier), about 13 times the price of Flash-Lite (still under 1 US cent per page), and it was measured through Claude Code only. **Condition:** before task 8 is built, repeat its `written` and `both` runs with a paid API key (under 1 USD); reopen the choice if Hebrew is more than 2 points worse.
2. **The alternative: Google, `gemini-3.5-flash-lite`.** Measured on the real API, free to try, "good" in every language. But more than one Hebrew word in five was off, and it mended 1 of 6 mistakes, which makes the correction switch (task 10) weak.
3. This proposal was written by a Claude model; the figures and the code are there to check it.
4. **Tasks 6 and 7 are dropped:** handwriting on the device takes the print path.
5. **For task 8:** low effort set explicitly; an empty answer and an unusual finish reason are failures; send the image no larger than 2048 pixels on the long side, or measure larger ones first.

## Task 8: confirmation with a paid API key

Date: 2026-11-29. The condition of the gate: Sonnet's `written` and `both` runs repeated through the API, Hebrew not more than 2 points worse. **Not met: Hebrew 4.6 against 0.5.**

```
python spikes/handwriting/cloud/read.py api-claude-sonnet-5-5:low:written api-claude-sonnet-5-5:low:both
```

`claude_api.py` sends the fixtures as they are to the Messages API (API version `2026-10-21`, key from `CLAUDE_API_KEY`), with the system prompt and the message that went through Claude Code, no `thinking` field and no fallback model. 56 requests, all answered with `end_turn`, 0.40 USD at list prices.

| Model, level, route | en | ru | he | he, second run | Mistakes mended, of 6 visible | USD per 100 pages |
|---|---|---|---|---|---|---|
| `claude-sonnet-5-5`, low, API | 0.1 | 0.7 | **4.6** | 5.8 | 3 | 0.54 |
| `claude-sonnet-5-5`, low, API, `both` (as-written part) | 0.7 | 0.7 | 5.4 | | as above | 0.65 |
| `claude-sonnet-5-5`, medium, API | | | 5.3 | | | |
| `claude-sonnet-5-5`, high, API | | | 4.7 | | | |
| `claude-opus-5-5`, low, API | | | **2.6** | | not run | 1.35 (Hebrew pages) |
| for comparison: `claude-sonnet-5-5`, low, Claude Code (task 3) | 0.0 | 0.2 | 0.5 | 0.6 | 5 | 0.67 |
| for comparison: `gemini-3.5-flash-lite`, minimal, API (task 3) | 0.0 | 0.0 | 6.2 | 6.5 | 1 | 0.05 |

- Hebrew by page (Sonnet low, first run): `he-02` and `he-03` 0.0, `he-04` 0.8, `he-01` 3.6, `he-05` 9.6, `he-school` 13.8. `he-school` was 12 to 18 in every Sonnet API run, against 0.4 and 0.9 through Claude Code. Opus: 14.6 on `he-school`, at most 1.2 on the others.
- Strange Hebrew words: Sonnet API 15.5 and 14.9, Opus API 6.0 (Sonnet through Claude Code 1.8).
- Effort did not help: the API reported no thinking tokens at low or medium, and at high only on `he-05`.
- **Why Claude Code read better is not known.** On every page checked, Claude Code's request had about 585 input tokens more than the API request, whatever the image size, so the images appear to have been taken at the same size. On `he-school` neither route reported thinking in the `written` run, so thinking alone does not explain it. So a Claude figure measured through Claude Code says nothing reliable about the API.

### Check of Opus 5.5 before choosing it

The owner chose `claude-opus-5-5` at low effort on condition of one more check (2026-11-29): both prompts on all 16 real pages, and the Hebrew `written` run a second time. 32 further requests (the 6 Hebrew pages of the table above are the first `written` pass), all `end_turn`, 0.44 USD.

```
python spikes/handwriting/cloud/read.py api-claude-opus-5-5:low:written api-claude-opus-5-5:low:both
```

| Run | en | ru | he | Mistakes mended, of 6 visible (hidden changed, of 3) | Median s (longest) | USD per 100 pages |
|---|---|---|---|---|---|---|
| `written` | 0.0 | 0.2 | 2.6; second pass 2.0 | | 1.9 (7.1) | 1.09 |
| `both` (as-written part) | 0.0 | 0.2 | 2.9 | 6 (1) | 4.0 (11.9) | 1.68 |

- Hebrew is 1.5 to 2.4 points worse than the 0.5 of Claude Code, so it lies on both sides of the 2 points the gate allowed Sonnet; against Sonnet through the API it is better in every language and in correction.
- The errors are almost all on the long page `he-school` (10.7 to 14.6); no other real page is above 3.6.
- Strange Hebrew words: 4.7 to 6.8.
- The drawn pages (de, fr, es, zh, ja) were not read through the API.
