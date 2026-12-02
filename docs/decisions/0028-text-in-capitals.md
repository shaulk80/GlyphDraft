# 0028: Text in capitals is translated in normal letter case

Date: 2026-12-01. Status: proposed (M4 task 12; accepted by merging its pull request).

- **Problem.** The M4 hand test (finding 3): a Russian page in capitals, read without a mistake, translated into nonsense. The OPUS-MT models handle capitals badly in every direction measured, printed text included.

## Measured

chrF on the reference sentences of `FixtureTranslationTest`, shipped models, Windows, 2026-12-01. "Sentence case" is the text in capitals, lowered, with a capital first letter.

| Direction | As written | In capitals | Sentence case |
|---|---|---|---|
| en to de | 81.5 | 54.3 | 81.7 |
| de to en | 85.9 | 4.6 | 80.6 |
| en to fr | 82.4 | 51.3 | 82.2 |
| fr to en | 79.0 | 13.1 | 78.7 |
| en to es | 83.4 | 71.7 | 84.1 |
| es to en | 81.9 | 37.0 | 81.9 |
| en to ru | 70.3 | 45.0 | 70.9 |
| ru to en | 72.6 | 32.5 | 72.6 |
| en to zh | 37.1 | 21.3 | 35.1 |
| ru to he | 68.2 | 48.3 | 67.7 |

On the handwritten pages (`HandwritingTranslationTest`, all models), the fix takes `ru-01` from 18 (0027) to 86.9 and the Russian mean from 24.0 to 40.1; the other languages' means are as before.

## Decision

1. A sentence in capitals goes to the models in sentence case (`Capitals`, in the translator, after the text is cut into sentences). The lines of the page and the text shown as the original are not changed.
2. A sentence counts as written in capitals when at least 80 % of its letters are capitals, so that a few misread letters do not matter, and it has at least 4 letters, so that a short abbreviation stays. Text without letter case (Chinese, Japanese, Hebrew) never counts.
3. E-mail addresses and web links are neither counted nor changed (0020).
4. The translation comes out in normal letter case (owner, 2026-12-01).

## Cost

- Names and abbreviations in such a sentence are lowered too, and German nouns lose their capital: de to en scores 80.6 instead of 85.9.
- A line that is only an abbreviation of 4 letters or more is lowered as well ("UNESCO" becomes "Unesco").

## Not chosen

- Turning the translation back into capitals: the owner chose normal letters (2026-12-01).
