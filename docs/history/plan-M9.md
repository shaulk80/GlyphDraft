# GlyphDraft: plan of M9 (closed, as it stood when done)

## M9 - Online speech recognition

Goal: write down speech with a cloud service and the user's own key, as an option next to Whisper on the device; let the text of speech be translated online too.

DoD: off by default; audio is sent only after a consent for that service; text from audio goes to an online translator only after its own consent; the app says in text which step went where; the on-device path is unchanged and works offline; a long file (1 hour) works, with progress and cancel; runs on a real device; the owner has tried it (`docs/manual/m9.md`). No release of its own: `v0.8.0` follows M10.

Decided by the owner 2026-12-12:
- **The spike measures OpenAI and Google Gemini** (Claude takes no audio, checked 2026-12-10), **under 2 US dollars** in total.
- **The spike sends synthetic clips and public real speech, never the owner's voice.** Real speech: about 20 clips each of Hebrew and Russian from the `dev` split of Google's FLEURS (CC BY 4.0, no account needed, checked 2026-12-12), kept outside the repository.
- **Any speech text may be translated online**, also text heard on the device, with one consent per translator for text from audio, apart from the one for text from images. Replaces "audio text is never sent" (M7).
- **Both services are offered** (the gate, decision 0050): `gpt-transcribe` and `gemini-transcribe-1`, the app stating Gemini's conditions and limits where it is chosen.

Design notes from the code (2026-12-12):
- `SpeechRecognizer` already fits (hint, progress, cancel); its `model` is a speech pack id, so the online choice comes from the screen state through a `SelectableSpeechRecognizer`, no fallback, as for reading.
- Send the audio the app decodes (16 kHz mono, in pieces), not the user's file: no tags leave the device and every format the app opens works. `SpeechSegmenter` can find the cuts. A request body is held in memory (`HttpPoster`), so pieces stay small; the read timeout is 180 s.
- OpenAI and Google are new services: a key and a key field each (today the field belongs to a reader). Ids per vendor, so M10 can use the same key.
- The `he`, `ru` and `fr` clips are Gemini TTS, which may flatter Gemini at recognition. FLEURS is the check for `he` and `ru`; it is read speech and public, so a service may have trained on it. The hand test shows quality on the owner's speech.

Tasks (one pull request each, `docs/status.md` updated in each):
1. **Spike and gate**, done 2026-12-12 (`docs/spikes/m9-online-speech.md`, decision 0050). First the terms of both services (retention, training, free tier, age or region limits) and current prices and upload limits. Then the synthetic and FLEURS clips with each candidate model, and one 10-minute file per language with the best model of each service: word error against base and small, language detection, punctuation, skipped, rephrased or made-up text (also on noise, #93), time, cost, cutting of long audio. Gate: go or no-go, which service or services, the model.
2. **Text from audio to the online translator**, done (decision 0051): the second consent, the settings field, the texts, and a long transcript line cut for the translator.
3. **Seam in `core`**, done: `OnlineRecognizer` (with the service's conditions), `OnlineRecognition`, `SelectableSpeechRecognizer`, the two `Settings` fields; `OnlineRecognizerList` and the saving of the settings are in too.
4. **Recognizers in `engine`,** two pull requests (OpenAI, done; Gemini, done): request, pieces of long audio, level, progress, cancel, errors, fake-server tests; a paid real-API test, only on the owner's word.
5. **UI**, done: Settings section (choice, keys, what is sent, Gemini's conditions), consent before the first upload, no model-download offer, the marks on Home and Result; both recognizers are in the apps.
6. **End to end and docs**, done: README (privacy, limits, cost), `architecture.md`, `CLAUDE.md`, `docs/manual/m9.md`, emulator smoke.
7. **Hand test**, done 2026-12-13 (nothing to fix), also with the owner's own voice on the phone and the computer.
