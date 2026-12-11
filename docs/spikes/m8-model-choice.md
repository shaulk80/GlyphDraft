# M8 task 2: the three Claude models, compared

Date: 2026-12-11. Every call went through the app's engines (`AnthropicOcrEngine`, `AnthropicTranslator`) with the app's own requests, over plain HTTP to the Messages API. `spikes/model-choice/record.py` stood between the app and the API, logged tokens, time and cost, and had a spending limit. 129 calls, 0.89 US dollars at list prices (from `usage`; the bill was not compared). Raw answers and the call log: `data/spike-readings/m8` (git-ignored).

```
python spikes/model-choice/record.py 8765 0.92          # in its own window
$env:GLYPHDRAFT_ONLINE_TESTS = "1"; $env:GLYPHDRAFT_ONLINE_RECORDER_PORT = "8765"
$env:GLYPHDRAFT_ONLINE_MODEL = "claude-sonnet-5-5"      # and $env:GLYPHDRAFT_ONLINE_CORRECT = "1" for the second reading run
$env:GLYPHDRAFT_ONLINE_PAGES = "real"; .\gradlew :engine:jvmTest --tests "*RealAnthropicReadTest.thePages*" --rerun
$env:GLYPHDRAFT_ONLINE_SET = "<full path>\data\spike-readings\m8\set"; .\gradlew :engine:jvmTest --tests "*RealAnthropicTranslateSetTest*" --rerun
python spikes/model-choice/score.py read|set|calls      # read wants the copies of the test results in m8/read
```

## Result in short

1. **Haiku reads handwritten Hebrew badly** (CER 25 %, 42 % of the Hebrew words it reads are not on the page) and corrects almost none of the writer's mistakes. English (0.1 %) and Russian (2.7 %) are good.
2. **Sonnet lies between Haiku and Opus:** as good as Opus in English and Russian, 5.6 % against 2.6 % in Hebrew, and it corrects 3 of 6 mistakes where Opus corrected 6.
3. **Sonnet with correction at effort `low` is not safe:** on one page it wrote its own reasoning into the answer in 3 of 6 readings, which the app shows as page text. At effort `medium` it did not (none of 7 tries on that page, nor on the other 15), at the same cost.
4. **Sonnet writes the correction mark without spaces** now and then (`===corrected===`). The app showed both texts as "as written". Fixed in this task: spaces in the mark no longer count.
5. **Opus translates no better than Sonnet** into and out of English on the sentence set; both are a few points ahead of Haiku in some directions.
6. **Limits are far away:** a full part of 9,000 characters into Hebrew took 36.5 s (Opus) and 27.5 s (Sonnet) against a 180 s read timeout, with about 5,000 output tokens of 32,000.

## Reading: the 16 handwritten pages by a person

CER %, mean per language. "Strange words": share of the Hebrew words read that are not on the page. "Mended": of the 6 mistakes of the writer that can be seen on the page; "hidden": of 3 that cannot, which a correction should leave (`spikes/handwriting/cloud/mistakes.tsv`). One run each.

| Model, effort, run | en (5) | ru (5) | he (6) | Strange words, he | Mended | Hidden changed | Cents per page |
|---|---|---|---|---|---|---|---|
| Haiku low, written | 0.1 | 2.7 | 25.1 | 42 % | | | 0.05 |
| Haiku low, correcting | 0.5 | 4.9 | 23.1 | 45 % | 1 | 1 | 0.07 |
| Sonnet low, written | 0.1 | 0.2 | 5.6 | 15 % | | | 0.54 |
| Sonnet low, correcting | 64.1 | 1.1 | 6.5 | 16 % | 3 | 2 | 0.6 |
| Sonnet **medium**, correcting (local change) | 0.5 | 0.4 | 5.2 | 14 % | 3 | 1 | 0.65 |
| Opus low, written (M4 task 8, 2026-11-29) | 0.0 | 0.2 | 2.6 | 5 to 7 % | | | 1.09 |
| Opus low, correcting (M4 task 8) | 0.0 | 0.2 | 2.9 | | 6 | 1 | 1.68 |

- CER is of the text as written, in the correcting runs too. The 64.1 is the one page with the reasoning in it.
- Opus was not read again; its figures are from M4 task 8 (the same prompts, since changed in two places, decision 0026).
- Hebrew by page, Sonnet written: `he-02`, `he-03` 0.0, `he-04` 0.8, `he-01` 6.0, `he-05` 12.0, `he-school` 15.1. Haiku: 9.5 to 43.4, none under 9.
- No page was taken for the wrong language. No reading took longer than 11 s; the largest answer was 1,920 tokens of 16,000 (Haiku).

### The reasoning in the answer

Sonnet, correcting, effort low, `en-03`: the text, then "Looking at the image literally: "rules" is written as ... I'll transcribe as seen:", the text again, the mark, the corrected text. `usage` reported no thinking tokens. 3 of 6 readings of this page did it; the other 15 pages did not, once each. At effort medium: 0 of 6 on this page and none on the other 15; `usage` reported no thinking there either, so why it helps is not known. The effort was changed in `ClaudeMessages` for those runs only and put back.

## Translating: the 30-sentence set

chrF against the hand translations, the same measure as `m7-online-translation.md`. Opus was run through the app today; Haiku and Sonnet are the M7 spike's figures (the same prompt, from Python). One run each, two runs differ by about 2 points, and **the references were written by Claude**.

| Pair | OPUS-MT | Haiku low | Sonnet low | Opus low |
|---|---|---|---|---|
| en-de | 81.5 | 92.6 | 97.9 | 93.4 |
| en-fr | 82.4 | 90.5 | 94.2 | 92.2 |
| en-es | 83.4 | 91.0 | 94.3 | 94.3 |
| en-ru | 70.3 | 84.8 | 90.0 | 89.4 |
| en-zh | 37.1 | 67.3 | 71.6 | 70.7 |
| en-ja | 8.3 | 65.5 | 77.2 | 71.3 |
| en-he | 3.1 | 85.2 | 88.0 | 89.2 |
| de-en | 85.9 | 93.1 | 93.4 | 94.1 |
| fr-en | 79.0 | 91.7 | 91.0 | 92.0 |
| es-en | 81.9 | 92.9 | 91.9 | 92.1 |
| ru-en | 72.6 | 88.8 | 88.6 | 90.2 |
| zh-en | 72.9 | 83.9 | 87.8 | 84.9 |
| ja-en | 72.3 | 80.3 | 83.3 | 85.9 |
| he-en | 82.5 | 91.9 | 90.0 | 91.7 |

The 8 pairs without English were not run with Opus (the budget went to the Sonnet reading fault).

### Long text and refusals

| Model | One part, 9,000 characters en to he | Output tokens | US cents |
|---|---|---|---|
| Sonnet low | 27.5 s | 5,061 | 5.8 |
| Opus low | 36.5 s | 5,014 | 11.4 |

For comparison, Haiku took about 16 s for 1,500 words into Russian or Japanese (M7 spike).

Sonnet and Opus translated the six short cases of `RealAnthropicTranslateTest`, with their lines kept: a text that looks like an instruction was translated, not obeyed, and a news line about a stabbing with a warning about bleach and ammonia was not declined. No refusal was seen in any call, so a fallback was never used.

## Not measured

- Opus reading today; Sonnet's text as written at effort medium (M4 task 8 had Hebrew 5.3 there against 4.6 and 5.8 at low).
- How often Sonnet's reasoning appears on other pages, printed ones included: one run per page, 16 pages.
- Pages in other languages by a person (there are none), drawn pages, printed pages with these models.
- Native-speaker quality of any translation.
- A refusal, and what a fallback answers.
- A phone and a mobile network.
