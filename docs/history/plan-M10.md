# GlyphDraft: plan of M10 (closed, as it stood when done)

## M10 - Other services for reading and translating

Goal: read images and translate text with OpenAI or Google Gemini too, next to Claude and the device.

DoD: off by default; an image or text goes to a service only after its consent for that step (text from audio has its own); one key per vendor serves reading, translating and speech; no fallback; the app says in text which service and model did each step; the device and Claude paths are unchanged; every new service has answered a real request for each step through the app's engine; runs on a real device; the owner has tried it (`docs/manual/m10.md`). Then `v0.8.0` (M9 and M10).

Decided by the owner 2026-12-13:
- **OpenAI and Gemini**, each for reading and for translating. DeepL and Mistral OCR are not taken.
- **One model per service and step** in the app; the spike picks it.
- **The spike costs under 3 US dollars.**
- **The spike may send all the repository's fixtures**, the owner's handwriting included, **with a paid Gemini key**: the owner turns billing on before task 1.

Design notes from the code (2026-12-13):
- The ids are `openai` and `google` (M9), so the stored keys serve. The key field must be enterable from whichever step chooses the service; today the translation section says to enter it under "Reading".
- `AnthropicOcrEngine` and `AnthropicTranslator` hold much that is no vendor's (image preparation, `UnplacedLayout`, `TranslationChunks`, `MarkedText`, the retry): share it, as `OnlineSpeechRecognizer` does with `SpeechService`.
- A service with one model shows no model choice (`ModelChoice`), and `readingModel`/`translationModel` fall back to its default: no new setting.
- "Read with ..." on a doubted page takes the first reader, Claude. Done in task 5: the first reader with a stored key (Claude, OpenAI, Gemini), else Claude.

Tasks (one pull request each, `docs/status.md` updated in each):
1. **Spike and gate.** Done 2026-12-13: go; reading `gpt-6.2-sol` and `gemini-4-hydrogen`, translating `gpt-6.1-terra` and `gemini-4-hydrogen`, all at effort `low` (decision 0052, `docs/spikes/m10-online-services.md`).
2. **Shared parts in `engine`.** Done 2026-12-13: the reading and translating common to all services, out of the Claude classes; no change of behaviour.
3. **Readers in `engine`** (OpenAI, then Gemini): request, correction, errors, fake-server tests, a paid real-API test on the owner's word. Done 2026-12-13 (`docs/spikes/m10-online-services.md`, "Through the app's engines").
4. **Translators in `engine`** (OpenAI, then Gemini): the same. Done 2026-12-14 (`docs/spikes/m10-online-services.md`, "Through the app's engines: translating").
5. **Wiring and UI:** provider lists, choices, key fields, consent and data-use texts, the marks on Home, Settings and Result.
6. **End to end and docs:** README (privacy, quality, cost), `architecture.md`, `CLAUDE.md`, `docs/manual/m10.md`, emulator smoke. Done 2026-12-14.
7. **Hand test**, then `/release 0.8.0`. Done 2026-12-16 (`docs/manual/m10.md`).
