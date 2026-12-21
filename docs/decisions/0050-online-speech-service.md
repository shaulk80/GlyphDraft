# 0050: The services for online speech recognition

Date: 2026-12-12. Status: **accepted** by the owner on 2026-12-12 at the M9 task 1 gate, with one change to the proposal: Gemini is offered too. Evidence: `docs/spikes/m9-online-speech.md`. The consent for audio alone is replaced by 0060.

## Decision

1. **Go.** Online speech recognition is built as planned: it is far better than Whisper on the device, above all in Hebrew.
2. **Two services:** OpenAI `gpt-transcribe` and Google `gemini-transcribe-1`. One model each, no model choice. The device stays the default; OpenAI is listed first.
3. **The app states Gemini's conditions and limits where the user chooses it** (the owner), in Settings and again in the consent before the first upload.
4. **The app sends pieces of at most 60 s**, cut at pauses, one after another, with the user's chosen language as a hint.
5. **Quiet speech is brought up to the level of the rest before it is sent**; without this a fifth to a third of a recording with quiet and loud speech was lost (measured with `gpt-transcribe`).

The spike proposed OpenAI alone: Google's terms say the API is not for consumer use and is for adults only, an unpaid key lets Google train on the audio, `transcribe-1` answered "high demand" to 12 % of calls and once left out a whole piece. The owner wants Gemini offered anyway, with this said in the app.

## Notes in the app (a draft, settled with the screens)

| Service | Note |
|---|---|
| OpenAI | "About 0.27 US dollars per hour of audio, paid with your OpenAI key." |
| Gemini | "About 0.19 US dollars per hour of audio, or free with limits." and the points below |

- Google offers this service for professional or business use, not consumer use, and only to people 18 or older.
- With a free key, Google may use your audio and its text to improve its products, and people may review them. With a paid key it does not. In the EEA, Switzerland and the UK, use a paid key.
- The app cannot tell which kind of key you have.
- A free key allows 300 requests a day (December 2026), at most about 5 hours of audio.
- The service is sometimes too busy to answer, and in our test it once left out part of a recording.

## Consequences

- Tasks 3 to 5 are built for two online recognizers in `SelectableSpeechRecognizer`, each with its own key, key field and consent.
- Task 4 is two pull requests: OpenAI (multipart request, levelling, measured on the Hebrew files of the spike), then Gemini (`generateContent` with the audio inline).
- A reached daily limit gets a message of its own that says to wait for the next day or use a paid key.
- Not measured for Gemini: the long Chinese file, part of the long Russian one, the Hebrew one as recorded, and whether a left-out piece is read when cut in another place. To be measured with task 4. Measured on 2026-12-13 with the app's recognizer: all four read, nothing left out (`docs/spikes/m9-online-speech.md`).
- The README repeats the figures of the notes; change them together.
