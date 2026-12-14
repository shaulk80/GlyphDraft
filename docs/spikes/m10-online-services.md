# M10 task 1: reading and translating with OpenAI and Google Gemini

Date: 2026-12-13. Result: **go** for both services and both steps, accepted by the owner with the proposed models (decision 0052). 798 calls, 2.53 US dollars at list prices (OpenAI 1.09, Google 1.44; from the answers' token counts, the bills were not compared). No call failed or had to be repeated. The limit was 3.

## Result in short

1. **Both services read at least as well as Claude Opus on the 16 handwritten pages by a person.** `gpt-6.2-sol` and `gemini-4-hydrogen` had 0.6 % and 0.5 % CER in Hebrew, where Opus had 2.6 % (recorded, M8). The smallest OpenAI model, `gpt-6-luna`, failed on Hebrew (42 %).
2. **`gemini-3.8-flash` refused ordinary pages:** a `SAFETY` stop with no text on 3 handwritten Hebrew pages (1 of the runs as written, 2 of 16 correcting). It is not usable for reading.
3. **`gpt-6.1-terra` wrote a remark into a page:** `[לא ברור]` ("unclear") in place of a word, in 2 of 6 readings of `he-school`. The app would show it as part of the page. `gpt-6.2-sol` did not, in 3 readings.
4. **Translating is close between the models** (chrF 81 to 85 over 22 directions), and a second run repeats within 1 point. `gpt-6.1-terra` scored highest. Claude's recorded figures for the English directions are 85.7 (Haiku), 88.5 (Sonnet) and 88.0 (Opus), against 86.1 for Terra.
5. **`gemini-3.5-flash-lite` put Arabic letters and a remark into a Hebrew translation** (`מרصيف ארבע. (רציף ארבע)`).
6. **Claude's prompts and line markers work unchanged.** Every translation kept its lines, a text with an instruction in it was translated and not obeyed, and the news line with a warning was not declined.
7. **No made-up text** on a blank page, random noise and empty ruled paper: `gpt-6.1-terra`, `gpt-6.2-sol`, `flash-lite` and `hydrogen` returned nothing.

## Proposal

| Step | OpenAI | Google Gemini |
|---|---|---|
| Reading, with or without correction | `gpt-6.2-sol`, effort `low` | `gemini-4-hydrogen`, level `low` |
| Translating | `gpt-6.1-terra`, effort `low` | `gemini-4-hydrogen`, level `low` |
| Cost of a handwritten page | about 0.5 US cents | about 0.5 US cents |
| Cost of one part of 9,000 characters into Hebrew | about 1.7 US cents, 33 s | about 4 US cents, 16 s |

For comparison: a page costs about 1.1 US cents with Claude Opus (1.7 corrected), and a part about 11 with Opus and 6 with Sonnet.

The cheaper choices, if price weighs more than the differences below: reading with `gpt-6.1-terra` (0.25 cents a page; the remark of point 3), translating with `gpt-6-luna` (0.17 cents a part, 11 s; 1.7 points lower).

## Terms

Read 2026-12-13: OpenAI's [data controls](https://developers.openai.com/api/docs/guides/your-data), [services agreement](https://openai.com/policies/services-agreement/) (effective 2026-01-01), [usage policies](https://openai.com/policies/usage-policies/) and [supported countries](https://developers.openai.com/api/docs/supported-countries); Google's [Gemini API terms](https://ai.google.dev/gemini-api/terms) (effective 2026-03-23), [abuse monitoring](https://ai.google.dev/gemini-api/docs/usage-policies), [logs policy](https://ai.google.dev/gemini-api/docs/logs-policy) and [available regions](https://ai.google.dev/gemini-api/docs/available-regions). This is what the pages say, not legal advice.

| | OpenAI | Google Gemini |
|---|---|---|
| Training on what is sent | No, unless the customer opts in | Unpaid key: **yes**, and human reviewers may read it. Paid key: no. Users in the EEA, Switzerland and the UK get the paid terms either way |
| Kept | Abuse monitoring up to 30 days. The Responses API also keeps request and answer for 30 days **unless the request says `store: false`**. An image flagged as child abuse material is kept for review | Logged for abuse monitoring, 55 days. In projects created from 2026-10-26, `generateContent` calls are also logged in the user's own project by default. No way to switch this off in a request was found, only in AI Studio |
| Who may use it | Minors only with a parent's consent. The developer obtains the users' consent | 18 or older. "For developers building with Google AI models for professional or business purposes, **not for consumer use**". An app offered in the EEA, Switzerland or the UK may use paid services only |
| Israel | supported | supported |

These are the terms of M9 (`m9-online-speech.md`), so the notes and conditions the app states for Gemini speech (decision 0050) serve here too.

## Models and prices

USD per million tokens (input, output), standard paid tier, from the vendors' pricing pages on 2026-12-13.

| Model | Price | Note |
|---|---|---|
| `gpt-6-luna` | 0.10, 0.50 | |
| `gpt-6.1-terra` | 1.00, 5.00 | |
| `gpt-6.2-sol` | 2.00, 10.00 | |
| `gemini-3.5-flash-lite` | 0.30, 2.50 | |
| `gemini-3.8-flash` | 0.75, 3.75 | **doubles on 2027-01-01** |
| `gemini-4-hydrogen` | 1.50, 7.50 | released 2026-11-12, the pages mark it neither stable nor preview |

Not tried, for their price: `gpt-6.3-astra` (8, 40), `gemini-4-neon` (3, 15), `gemini-4-carbon` (4, 20). None of the tried models has an announced shutdown date.

## How it was measured

The scripts are in `spikes/online-services/`. They send what the app would send: Claude's prompts, copied from `ClaudeMessages.kt` and `ClaudeTranslation.kt`, the line markers with the strict check of `MarkedText`, and the images upright, at most 2048 pixels, JPEG 85, written by the app's own decoder and encoder. Claude was not run again.

Unlike M8, these calls did not go through the app's engines, which do not exist yet: tasks 3 and 4 build them and check them against these figures.

## Reading: the 16 handwritten pages by a person

CER %, mean per language, of the text as written. "Strange words": share of the Hebrew words read that are not on the page. "Mended": of the 6 mistakes of the writer that can be seen on the page; "hidden": of 3 that cannot, which a correction should leave (`spikes/handwriting/cloud/mistakes.tsv`). Two numbers are two runs.

| Model, prompt | en (5) | ru (5) | he (6) | Strange words, he | Mended | Hidden changed | Cents a page |
|---|---|---|---|---|---|---|---|
| Opus, written (M4, recorded) | 0.0 | 0.2 | 2.6 | 5 to 7 % | | | 1.09 |
| Opus, correcting (M4) | 0.0 | 0.2 | 2.9 | | 6 | 1 | 1.68 |
| Sonnet medium, correcting (M8) | 0.5 | 0.4 | 5.2 | 14 % | 3 | 1 | 0.65 |
| `gpt-6-luna`, written | 0.2 | 2.4 | 42.3 | 42 % | | | 0.04 |
| `gpt-6.1-terra`, written | 0.3 | 0.0 | 0.8 | 8 % | | | 0.25 |
| `gpt-6.1-terra`, correcting | 0.5, 0.5 | 0.0, 0.0 | 0.9, 1.4 | 7, 8 % | 5, 6 | 1, 2 | 0.30 |
| `gpt-6.2-sol`, written | 0.0 | 0.3 | 0.6 | 6 % | | | 0.46 |
| `gpt-6.2-sol`, correcting | 0.0, 0.0 | 0.5, 0.2 | 0.4, 0.6 | 5, 5 % | 6, 6 | 1, 1 | 0.54 |
| `gemini-3.5-flash-lite`, written | 0.2 | 0.0 | 4.7 | 19 % | | | 0.05 |
| `gemini-3.5-flash-lite`, correcting | 0.0 | 0.0 | 5.1 | 20 % | 4 | 1 | 0.07 |
| `gemini-3.8-flash`, written | 0.0 | 0.0 | 1.5 | 9 % | | | 0.16 |
| `gemini-3.8-flash`, correcting | 0.0 | 0.0 | 2 pages refused | | 5 | 2 | 0.28 |
| `gemini-4-hydrogen`, written | 0.0 | 0.0 | 0.5 | 5 % | | | 0.48 |
| `gemini-4-hydrogen`, correcting | 0.0, 0.0 | 0.0, 0.0 | 0.3, 0.3 | 4, 6 % | 5, 4 | 0, 2 | 0.58 |

- **The corrected text stays close to the page:** it differs from the text as written by 0.1 % (`hydrogen`) to 0.6 % (`sol`) of the characters on average, 5.4 % at most (`sol`, `he-school`), and never has another number of lines.
- `gemini-3.8-flash` `he-05` as written: refused the first time, read on each of 3 further tries. The table shows the last.
- Time for a page: `sol` 2.1 s on average and 9.7 at most, `hydrogen` 3.2 and 8.9.
- No reasoning text appeared in an answer of the two proposed models.

## Reading: photos, printed and drawn pages

As written only. CER %, mean per language.

| Model | 29 photos | 12 printed | 25 handwriting pages by an image model |
|---|---|---|---|
| `gpt-6.1-terra` | 0.0 to 0.1 | 0.0 | 0.0 (fr 0.2) |
| `gpt-6.2-sol` | 0.0 to 0.2 | 0.0 | 0.0 (fr 0.2) |
| `gemini-3.5-flash-lite` | 0.0 (he 2.3; `he-clean-tilted` 14.0) | 0.0 (he 1.6) | 0.0 to 0.5 |
| `gemini-4-hydrogen` | 0.0 | 0.0 | 0.0 (fr 0.2) |

Languages: the photos en, de, ru, he; the printed pages en, de, ru, zh, ja, he and a mixed one; the drawn pages de, es, fr, zh, ja. Claude has no recorded figures for these sets.

## Translating

chrF against the hand translations of the 30-sentence set, one request per direction, lines kept in every one. **The references were written by Claude**, which may favour Claude.

| Model | 14 directions with English | 8 without | all 22 | 2nd run, all 22 | US cents a direction | s |
|---|---|---|---|---|---|---|
| `gpt-6-luna` | 84.9 | 79.2 | 82.8 | 82.8 | 0.03 | 2.9 |
| `gpt-6.1-terra` | 86.1 | 81.3 | 84.4 | 84.6 | 0.32 | 7.6 |
| `gpt-6.2-sol` | 83.1 | 79.4 | 81.8 | | 0.63 | 6.3 |
| `gemini-3.5-flash-lite` | 83.3 | 76.7 | 80.9 | | 0.15 | 1.6 |
| `gemini-3.8-flash` | 84.2 | 79.2 | 82.3 | 82.0 | 0.25 | 4.0 |
| `gemini-4-hydrogen` | 85.4 | 78.9 | 83.0 | 84.0 | 1.22 | 6.0 |

A page each way (`he-school` into English, `ru-05` into Hebrew) and nine short texts that usually go wrong (an instruction, a fake closing tag, a wrong source language, citations that look like markers, reading noise, a violent news line) were read by Claude: all six models handled them, apart from small differences of style, one wrong gender in a Hebrew number (`flash-lite`), and two misread words in the noise text that `gemini-3.8-flash` carried into German instead of mending.

One part of 9,000 characters into Hebrew:

| Model | s | US cents |
|---|---|---|
| `gpt-6-luna` | 11 | 0.17 |
| `gpt-6.1-terra` | 33 | 1.7 |
| `gpt-6.2-sol` | 32 | 3.3 |
| `gemini-3.5-flash-lite` | 7 | 1.0 |
| `gemini-3.8-flash` | 19 | 1.6 |
| `gemini-4-hydrogen` | 16 | 4.1 |

## For the next tasks

- **OpenAI request:** `POST https://api.openai.com/v1/responses` with `instructions`, `input` (`input_image` as a data URL with `detail: original`, then `input_text`), `reasoning.effort`, `max_output_tokens` and **`store: false`**. A finished answer has `status: completed`; text is in the `output_text` parts of the `message` items. A cut answer has `status: incomplete` with `incomplete_details.reason`, a declined one a `refusal` part (not seen here). `model` names the model that answered.
- **Gemini request:** `POST .../v1beta/models/{model}:generateContent` with `systemInstruction`, `contents` (`inlineData`, then `text`) and `generationConfig` (`maxOutputTokens`, `thinkingConfig.thinkingLevel`). Parts marked `thought` are not the answer. A finished answer has `finishReason: STOP`; `SAFETY` was seen, and `RECITATION` and `MAX_TOKENS` need their own messages too. `modelVersion` names the model.
- **Image size:** Gemini counts an image as about 1,100 to 1,200 tokens whatever its size (its default resolution), OpenAI up to about 3,900 for these pages. The default was enough for every page here.
- **Tokens:** reasoning counts as output. The largest reading used 2,224 output tokens (`hydrogen`), so Claude's `max_tokens` of 16,000 and 32,000 serve.
- **A page without text** is answered with nothing by both, as by Claude.

## Not measured

A refusal by the proposed models (none came), other efforts than `low` and `none`, a higher image resolution, `gpt-6.3-astra`, `gemini-4-neon` and `gemini-4-carbon`, rate limits of a new account, native-speaker quality of any translation, pages with columns or tables, a phone and a mobile network. One run of each reading as written.

## Through the app's engines: reading (task 3)

2026-12-13, `RealOpenAiReadTest` and `RealGeminiReadTest` with the 16 handwritten pages by a person. CER % of the text as written, mean per language.

| Model, prompt | en (5) | ru (5) | he (6) |
|---|---|---|---|
| `gpt-6.2-sol`, written | 0.0 | 0.3 | 0.5 |
| `gpt-6.2-sol`, correcting | 0.0 | 0.5 | 0.5 |
| `gemini-4-hydrogen`, written | 0.0 | 0.0 | 0.6 |
| `gemini-4-hydrogen`, correcting | 0.0 | 0.2 | 0.3 |

The figures match the spike's. A page took 1.1 to 9.5 s. A white image and empty ruled paper were answered with nothing by both.

**A solid black image (600x400): `gpt-6.2-sol` made up text in 5 of 5 calls**, 49 to 1,254 characters, in English, Danish and Polish; `gemini-4-hydrogen` answered nothing in 5 of 5. The spike had not tried a black image (point 7). Claude has not been tried with one, and neither has a dark camera photo with its noise. Since then a picture of nearly one colour is not sent (decision 0053).

## Through the app's engines: translating (task 4)

2026-12-14, `RealOpenAiTranslateTest` and `RealGeminiTranslateTest`, one run each. chrF as in "Translating"; the spike's one or two runs in brackets.

| Model | 14 directions with English | 8 without | all 22 | s a direction | s, long text |
|---|---|---|---|---|---|
| `gpt-6.1-terra` | 85.7 (86.1, 86.5) | 80.8 (81.3, 81.3) | 84.0 (84.4, 84.6) | 7.4 | 34 |
| `gemini-4-hydrogen` | 85.0 (85.4, 86.4) | 79.8 (78.9, 79.9) | 83.1 (83.0, 84.0) | 5.3 | 15 |

Both kept every line, translated the text that holds an instruction, and translated the news line with a warning. The largest drop of one direction was Terra's `en-zh`, 7.1 points under the spike's first run: 13 of its 30 lines are worded differently, and none of them is wrong. The cost was not measured, the translator does not report tokens.

## To run again

The images come from a temporary test that was not kept: it wrote every fixture image to `data/spike-readings/m10/images` with `AwtImageDecoder`, `ImageOps.shrink(page, 2048)` and `AwtJpegEncoder`. Keys from `OPENAI_API_KEY` and `GEMINI_API_KEY`; `api.py` stops at `SPIKE_LIMIT_USD` (2.90) of what the log holds.

```
python spikes/online-services/empty.py
python spikes/online-services/read.py gpt-6.2-sol:low:written gemini-4-hydrogen:low:written --pages real     (also ai, photos, printed, blank,noise,ruled)
python spikes/online-services/translate.py set gpt-6.1-terra:low gemini-4-hydrogen:low      (also long, texts)
python spikes/online-services/score.py read real     (also pages, set, calls)
```

The log of every call with its text is `data/spike-readings/m10/calls.jsonl` (git-ignored).
