# 0073: A fixed mark for a picture without text

Date: 2026-12-26. Status: proposed (M13 task 5, issue #154; accepted by merging its pull request).

## Context

The online readers were asked to "reply with nothing" to a picture without text. Claude Sonnet answered a photo of textured paper with a sentence ("I can't read any text in this image ..."), which was taken for the text and translated (`docs/manual/m10.md`, D7). In a batch such a sentence would be saved as a result that nobody looks at.

## Decision

1. All three services are asked to reply with only the line `=== no text ===` when the image holds no text or not one word of it can be read. It is in `ReadingPrompts`, for reading and for reading with correction.
2. An answer with that line gives "No text was found in the image", **also when there is other text around it**: a remark next to the mark is the very thing to keep out. Spaces and capitals do not count, as for `=== corrected ===`. The mark inside a line is ordinary text.
3. In place of the corrected text the mark means that there is no corrected text; the text as written stays.
4. An empty answer still means no text.
5. The app does not guess from the wording of an answer.

## Consequences

- A model that writes a sentence and no mark is still taken at its word.
- A page that holds this very line, alone in a line, is reported as having no text. If a model reads one part of a picture and puts the mark for another part, the part it read is lost too; the message is seen, a wrongly saved remark would not be.
- The accuracy figures in the README were measured with the earlier sentence in the prompt.

## Checked

2026-12-26, the real services through `RealAnthropicReadTest`, `RealOpenAiReadTest` and `RealGeminiReadTest`, one run per model.

- **Pictures without text** (`picturesWithoutTextGiveNoText`: ruled paper, and paper with a grain and smudges): "no text" from all five models, with the plain and with the correcting prompt, 20 of 20 answers. The test does not tell the mark from an empty answer.
- **Ordinary pages,** plain prompt: every page was read, none was given up as "no text". CER in %:

| Model | `en-01` | `ru-05` | `he-school` | `de-clean` |
|---|---|---|---|---|
| Opus 5.5 | 0.0 | 0.9 | 11.1 | 0.0 |
| Sonnet 5.5 | 0.0 | 0.9 | 20.5 | 0.0 |
| Haiku 5.5 | 0.0 | 0.9 | 23.9 | 0.0 |
| GPT-6.2 Sol | 0.0 | 1.7 | 1.4 | 0.0 |
| Gemini 4 Hydrogen | 0.0 | 0.0 | 2.0 | 0.0 |

- **Sonnet on `he-school`** had 15.1 with the earlier prompt (M8, one run, effort low; now medium). One run each does not tell whether the prompt, the effort or chance makes the difference. Opus had 12.1 there before.

**Not checked:** the photo of the issue itself, and whether the drawn pictures would have brought a sentence with the earlier prompt. The owner's hand test of M13 (task 7) tries the photo again with Sonnet.
