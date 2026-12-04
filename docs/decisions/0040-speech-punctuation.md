# 0040: Asking the speech model for punctuation

Date: 2026-12-04. Status: done, issue #96. Builds on decisions 0035 and 0039.

## Decision

The sentence put before a window (`LanguagePrompts`, `engine/speech`) now also asks for punctuation:

- **Japanese** is always asked with そうですね。では、始めましょう。まず、お知らせがあります。 (before: no sentence).
- **Chinese** keeps 以下是简体中文的句子。 A window that comes out with a sentence over 40 characters, as the translator cuts it, is written once more after 好的。那么，我们开始吧。首先，有一个通知。 That writing replaces the first when its longest sentence is shorter and it has at least 0.8 of the text.
- Other languages are read as before.

## Why not the translator

The loss came from text without marks. Chinese gives no sound place to cut such a text afterwards, so the marks have to come from the speech model.

## What was tried

Both models, the 4 short clips and 3 joined files of about 5 minutes per language.

| Prompt | Result |
|---|---|
| Japanese: none (before) | sentences up to 164 characters; 2 of 4 short clips without any mark |
| Japanese: three punctuated sentences | all end long runs (51 at most); the one above had the lowest error: **kept** |
| Chinese: the old one alone (before) | up to 136 characters |
| Chinese: two other single prompts naming punctuation or simplified characters | long runs stay: dropped |
| Chinese: the punctuated one alone | 31 at most, but base error 2 to 3 points up: kept only for the second writing |

## Measured with the pipeline

| | base before | base now | small before | small now |
|---|---|---|---|---|
| Japanese, short clips, error % | 15.1 | 14.8 | 11.6 | 10.6 |
| Chinese, short clips, error % | 7.6 | 7.6 | 2.1 | 2.1 |
| Japanese to English, chrF | 46.6 | 63.9 | 58.7 | 59.2 |
| Chinese to English, chrF | 53.3 | 59.2 | 66.6 | 66.6 |
| Chinese, 10 min file, error % | 10.8 | 10.6 | 2.5 | 2.5 |
| Chinese, 10 min file, time | 67 s | 83 s | 152 s | 185 s |

- The three losses of decision 0039 (`ja-01` base, `ja-02` and `ja-04` small) are translated now, and `zh-02` (base) has its marks.
- Joined files of 5 minutes: Japanese error 17.5 to 16.8 (base) and 12.2 to 11.8 (small); no sentence over 51 characters.
- Only a Chinese window that is written twice costs more time, up to about a quarter on a file that has several.
- Noise, melody and clicks: no prompt was echoed. Clicks gave a made-up word with base before and after (#93).
- The other languages' figures are unchanged. Hebrew clips read without punctuation kept their content in translation.

## The figures depend on the machine

Everything above was measured on one PC (i5-10600K). The CI runs of 2026-12-03 and 2026-12-04 give one of two sets of speech figures for the same code, on either operating system: one equal to this PC's, one not. The cause is most likely the processor of the runner (not verified). The default model on the short clips, error in percent:

| | machines like this PC, before → now | the other machines, before → now |
|---|---|---|
| Japanese | 15.1 → 14.8 | 12.3 → **14.1** |
| Chinese | 7.6 → 7.6 | 10.4 → 10.4 |

On the other kind of machine the Japanese prompt costs accuracy, and **whether it and the second Chinese writing give punctuation there is not known**: CI shows the error figures only, and has no model from Japanese or Chinese into another language. So the speech baseline table now has the longest sentence of the Japanese and Chinese readings, which every CI run prints.

## Left open

- **Not every window is cured.** Of 13 overlong Chinese windows in the 10 minute file (small), one stayed without marks after the second writing, and its translation can still lose sentences.
- The translation model still garbles or leaves out words inside a punctuated Japanese sentence, above all where the speech was misheard (`ja-03`).
- Measured on AI voices only. Not run: Android, a real recording.
