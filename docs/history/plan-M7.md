# GlyphDraft: plan of M7 (closed 2026-12-10)

## M7 - Online translation (#114)

Goal: translate with a cloud model and the user's own key, as an option next to the on-device translation.

DoD: off by default; the text is sent only after a consent for translation; the app says in text, wherever it happens, that a step is online; the on-device translation is unchanged and works offline; runs on a real device; the owner has tried it; released as `v0.6.0` (pre-release).

Decided by the owner 2026-12-09:
- **Text from an audio file is never sent.** It is translated on the device, with a notice saying so. The README's "never leaves the device" is narrowed to what it is true of: anything done by the local models; once online translation exists the README says what can be sent (image, text of an image) and what cannot (audio, text of audio).
- **A visible mark whenever a step is online**: the Result screen says in plain text which step went to which service (read, translated), and Settings and the Home screen say that online is on. Checked for reading too (decision 0025), made consistent.
- **Claude only for now** (the provider list stays, so another service fits later). Later: a setting to choose among a few models; not decided, not in M7.
- **Start with Haiku 5.5** (`claude-haiku-5-5`), move to Sonnet 5.5 only if the spike shows Haiku is not good enough. Cost counts, quality decides.

Design notes from the code (2026-12-09):
- `Translator` in `core` already fits: `translate(text, from, to)`; `Translation.route` is `[from, to]` for a direct online call. `AppController.runTranslation` calls it; `translateResult` first offers model downloads, which an online translation skips.
- Reuse: key storage (`ApiKeyStore`, the `anthropic` key serves reading and translating), the HTTP poster, retries, `FakeClaudeServer`. `AnthropicOcrEngine` holds the key check, headers and error text: move these into a shared client first (no duplication).
- `OnlineReader` and `OnlineProvider` are about images; translation gets its own description and its own consent set in `Settings` (consent to send images is not consent to send text).
- The translated text is data, not instructions: the prompt must say so (prompt injection). Layout (line breaks, lists, gaps), e-mail addresses and links must come back as sent.
- Quality figures cannot use the fixture chrF: its reference is the OPUS-MT output of the exact lines (decision 0027), which rewards copying it. The spike needs a native reader or a judge for a few ru, he and ja pages.
- The target picker can offer pairs the device cannot do (en to ja, en to he, direct) while online translation is on.

Tasks (one pull request each, `docs/status.md` updated in each):
1. **Spike and gate** (`docs/spikes/m7-online-translation.md`, decision 0045). **Done 2026-12-09: go, Haiku 5.5 at effort low, numbered lines; Sonnet not needed.** Current prices; Haiku 5.5 (then Sonnet 5.5 if needed) against OPUS-MT on the fixtures: quality, cost and time per page, long texts (chunking), the Hebrew to Russian page that took 45 s on the phone. Prompt and failure cases (empty, refused, cut). Gate: go or no-go, the model, the prompt.
2. **Shared Claude client**, behaviour unchanged: key check, headers, post, error text out of `AnthropicOcrEngine`.
3. **Seam in `core`** (done 2026-12-09; `OnlineTranslatorList` and the saving of the settings are in too): description of an online translator, `SelectableTranslator` (no fallback, like `SelectableOcrEngine`), `Settings` fields (chosen translator, translation consents), stubs, tests.
4. **`AnthropicTranslator`** (done 2026-12-09, except the paid run) in `engine`: request, chunking of long texts, cancel, errors, fake-server tests; `RealAnthropicTranslateTest` (paid, only on the owner's word, `GLYPHDRAFT_ONLINE_TESTS=1`).
5. **UI** (done 2026-12-09, decision 0046): Settings section (choice, key field shared with the reader, what is sent), the consent at the one gate before the call, no model-download offer, audio text kept on the device with its notice, the online marks on Home and Result, extra targets.
6. **End to end and docs** (done 2026-12-09; the real call through the screens is left to the owner's hand test): README (privacy, translation, limits, cost), `architecture.md`, `CLAUDE.md`, `docs/manual/m7.md`; the screens run on the emulator (`smoke-android.sh` as far as a key allows), a real call checked by the owner.
7. **Hand test and `v0.6.0`.** Owner runs the checklist on the phone (done 2026-12-10; one finding, Latin letters in printed Hebrew, fixed by decision 0047); `/release 0.6.0` (done 2026-12-10).
