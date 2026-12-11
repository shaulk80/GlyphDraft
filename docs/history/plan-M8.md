# GlyphDraft: plan of M8 (closed, as it stood when released)

## M8 - Claude model choice

Goal: choose Haiku 5.5, Sonnet 5.5 or Opus 5.5 for online reading and, separately, for online translation.

DoD: both choices in Settings, the defaults unchanged (Opus 5.5 reads, Haiku 5.5 translates), also for an existing settings file; every offered model has answered a real request through the app's engine; the owner has tried it on a real device; released as `v0.7.0` (pre-release).

Decided by the owner 2026-12-11:
- **All three models for both**, Haiku reading with a plain note that it is poor on handwriting, worst in Hebrew (M4 spike: 27 to 31 % CER against 1 to 5 for Opus, and made-up lines; measured through Claude Code only).
- **Paid comparison approved, under 1 US dollar** (task 2).
- **Settings shows the name and a short note** per model; prices only in the README.

Design notes from the code (2026-12-11):
- `OnlineReader.model` and `OnlineTranslator.model` are single strings that the engines read. Each service gets a list of models with the default marked; `Settings.readingModel` and `translationModel`, an unknown or missing one counts as the default.
- One engine per model, so `OcrEngine` and `Translator` do not change; the choice comes from the screen state (decision 0025).
- Per request: effort `low` for all (Sonnet's default is `high`); `fallbacks` for Opus and Sonnet, never for Haiku, which has none. With fallbacks on a translation, the translator's data-use text must say that another model may translate.
- Consent and key stay per service: the recipient is the same, so a change of model does not ask again.
- The Result screen names the model that did the step, kept with the result, not taken from the current setting.
- Not measured: `max_tokens` (it includes thinking) and the 180 s read timeout with Sonnet and Opus on long translations.

Tasks (one pull request each, `docs/status.md` updated in each):
1. **Models in `core` and `engine`:** model lists, one engine per model, the request per model, the two settings fields; fake-server tests; `GLYPHDRAFT_ONLINE_MODEL` for the `RealAnthropic*` tests. The app behaves as before.
2. **Paid comparison and gate** (`docs/spikes/m8-model-choice.md`, decision 0049): the 16 real handwriting pages with Haiku and Sonnet, as written and corrected, through the app's engine; the M7 sentence set and a long text with Opus. Gate: the notes per model, fallbacks for translation.
3. **UI:** the choices under Reading and Translation, notes, the model on the Result screen; controller tests, click-through, emulator. With it, decision 0049: Sonnet reads at effort `medium`; a translation asks for a fallback with Sonnet and Opus, the data-use text says so, and the Result screen names the model that answered.
4. **End to end and docs:** README (models, costs, handwriting), `architecture.md`, `CLAUDE.md`, `docs/manual/m8.md`.
5. **Hand test and `v0.7.0`.**
