# 0026: Correcting the writer's mistakes

Date: 2026-11-29. Status: proposed (M4 task 10; accepted by merging its pull request). The owner asked for an optional switch (decision 0022, answer 9); the rest follows 0022 (proposal 6) and 0024.

## Request

- **Online reader only.** `OcrEngine.recognize` takes `correct`; an engine that cannot correct ignores it. The setting is `Settings.correctMistakes`, off by default.
- **One request, both texts.** The prompt is the one measured as `both` in `docs/spikes/m4-handwriting.md`, task 8, changed in two places: it asks for text "handwritten or printed" (as 0024 does), and the line between the texts is `=== corrected ===` instead of `===`, which a page can hold itself. **Neither change was measured with the real API.**
- **A missing corrected text does not lose the reading.** Without the line, or with nothing after it, the text as written is shown with a message (`RecognitionResult.corrected` is a failure). Nothing is asked again, since it would be billed again. An answer with nothing as written counts as "no text". A cut or declined answer stays a failure, as in 0024.
- Without the line, whatever the model sent counts as the text as written. If it separated the two texts in another way, both are in it; the screen then says that no corrected text came.

## Screen

- The switch is in Settings under the chosen online reader, with what it costs.
- A result with both texts offers "As written / Corrected". **The corrected one is shown first**, because the user asked for it. Translating, copying and saving use the text shown.
- Choosing the other text drops the translation, which was made from the first; "Translate" makes it again (as after a change of the target). The choice is locked while the app is busy.

## Limits

- Figures of task 8 (Opus 5.5 low, 16 real pages): all 6 visible mistakes mended, 1 of 3 mistakes that cannot be seen from the page also changed; some changes on the long Hebrew page are guesses; the text as written scored 2.9 % CER in Hebrew against 2.6 without correction. About 1.7 US cents and 4 s per page, against 1.1 and 1.9.
- "As written" is the model's reading and may already hold fixes (0022).
