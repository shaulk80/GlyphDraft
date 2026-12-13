# M9 task 1: online speech recognition, OpenAI and Google Gemini

Date: 2026-12-12. Result: **go**. The spike proposed OpenAI `gpt-transcribe` alone; the owner decided on both services, with Gemini's conditions stated in the app (decision 0050).

## Result in short

1. **Both speech models are far better than Whisper on this computer**, most of all in Hebrew: on 20 clips of real speech (FLEURS) 18 % word error against 53 % with small.
2. **`gpt-transcribe` is the more dependable of the two.** It was equal or better on 9 of 10 sets of short clips and better on 4 of the 6 long files both read (0.6 points worse on German, 1.8 on the levelled Hebrew). `gemini-transcribe-1` once returned 5 words for a 34 s piece of clear English, the same way each time it was asked again.
3. **Quiet speech beside loud speech is lost.** On a long Hebrew file joined from FLEURS clips of very different levels, `gpt-transcribe` left out 19 to 36 % of the words; with the levels evened out, 2 %. The app has to even out the level before it sends.
4. **The general Gemini models are not usable for this:** `gemini-3.5-flash-lite` leaves out speech (65 % error on the German clip with a pause, 96 % on one Chinese clip), `gemini-3.8-flash` allows 20 requests a day unpaid and took 38 s per short clip.
5. **No made-up text:** the two speech models and flash-lite gave no text on all 7 sounds without speech and on the silent clip (Whisper's weakness, #93).
6. **Google's terms are a problem for this app** (below); OpenAI's are not.

## Terms, prices and limits

Read 2026-12-12: OpenAI's [speech guide](https://developers.openai.com/api/docs/guides/speech-to-text), [pricing](https://developers.openai.com/api/docs/pricing), [data controls](https://developers.openai.com/api/docs/guides/your-data) and [services agreement](https://openai.com/policies/services-agreement/); Google's [Gemini API terms](https://ai.google.dev/gemini-api/terms) (effective 2026-03-23), [pricing](https://ai.google.dev/gemini-api/docs/pricing), [transcription guide](https://ai.google.dev/gemini-api/docs/transcribe) and [usage policies](https://ai.google.dev/gemini-api/docs/usage-policies). This is what the pages say, not legal advice.

| | OpenAI | Google Gemini |
|---|---|---|
| Training on what is sent | No, unless the customer opts in | Unpaid key: **yes**, and human reviewers may read it. Paid key: no. Users in the EEA, Switzerland and the UK get the paid terms either way |
| Kept | Transcription endpoint: no abuse-monitoring log and no stored state in the endpoint table (the same page says up to 30 days for the API in general) | Logged for a limited time to detect abuse; the usage policies page says 55 days and names no tier |
| Who may use it | Minors only with a parent's consent. The app's users' consent is the developer's to obtain | 18 or older, also for apps "likely to be accessed by" younger people. "For developers building with Google AI models for professional or business purposes, **not for consumer use**". An app offered in the EEA, Switzerland or the UK may use paid services only |
| Model for files | `gpt-transcribe`. `whisper-1` and the `gpt-4o` transcription models shut down 2027-02-26 | `gemini-transcribe-1` |
| Price per hour of audio | 0.27 US dollars | 0.19 US dollars (paid); unpaid key free |
| Upload limit | 25 MB per file (13 minutes as the app decodes audio); no length limit stated | Inline request 20 MB on one page, 100 MB on another; 8 hours with an uploaded file |
| Unpaid tier, measured | none | `transcribe-1`: **300 requests a day**; flash-lite: 15 a minute; 3.8 Flash: 20 a day |

The app cannot tell whether a Gemini key is paid or unpaid, so it could not say whether Google may use the user's audio. OpenAI's list of supported countries was not read.

## What was sent

Only synthetic clips, generated sounds and public speech; never the owner's voice.

- The 33 committed speech fixtures (8 languages, synthetic; the `he`, `ru` and `fr` clips are Gemini TTS).
- 20 Hebrew and 20 Russian clips of the `dev` split of [FLEURS](https://huggingface.co/datasets/google/fleurs) (CC BY 4.0): different sentences without digits, 8 to 20 s, seed 7 (`spikes/online-speech/fleurs.py`), kept in `C:\Vibe\z_tmp\GlyphDraftTests\Speech\fleurs`.
- The 7 sounds without speech of #93.
- One 10 minute file per language, the clips joined again and again (`m9-long` beside `fleurs`): synthetic for en, de, es, fr, zh, ja; FLEURS for he and ru. Sent in pieces of at most 60 s cut at the quietest place, one after another, with the language given.

Base and small read the same clips and files on this computer (i5-10600K).

## Short clips

Mean error per clip in percent (words; characters for zh and ja), language given. Flash-lite zh: 9.4 % when it detects the language, 27.1 % with the language given.

| Voice, language | clips | gpt-transcribe | transcribe-1 | 3.5-flash-lite | base | small |
|---|---|---|---|---|---|---|
| FLEURS he | 20 | 18.4 | 17.6 | 39.8 | 67.6 | 52.8 |
| FLEURS ru | 20 | 1.4 | 2.3 | 2.5 | 28.8 | 12.4 |
| synthetic he | 4 | 1.9 | 8.9 | 16.4 | 48.3 | 30.6 |
| synthetic ru | 4 | 0.0 | 0.0 | 1.8 | 15.9 | 5.4 |
| synthetic en | 4 | 0.0 | 0.8 | 0.0 | 2.0 | 2.1 |
| synthetic de | 4 | 0.6 | 2.8 | 19.0 | 11.7 | 5.7 |
| synthetic es | 4 | 0.0 | 2.0 | 2.8 | 5.7 | 0.0 |
| synthetic fr | 4 | 0.0 | 1.4 | 1.4 | 15.2 | 3.8 |
| synthetic zh | 4 | 0.0 | 0.0 | 27.1 | 7.6 | 2.1 |
| synthetic ja | 4 | 3.6 | 6.1 | 9.3 | 14.8 | 10.6 |

- **Skipped and added words:** `gpt-transcribe` 2.6 % and 1.0 % on FLEURS he, under 1 % everywhere else; `transcribe-1` 1 % and 1 % on FLEURS he, at most 3 % added on synthetic he.
- **Language detection:** both speech models were right on every clip but one of the 20 Hebrew FLEURS clips. Giving the language changed little (FLEURS he with `gpt-transcribe`: 20.2 detecting, 18.4 given).
- **Punctuation:** as many sentence marks as in the texts or somewhat more; fewer in Chinese (73 %). On the device small writes about half the marks in Hebrew.
- One FLEURS clip (`he-13`) reads 93 to 100 % wrong with `gpt-transcribe`: the speaker says the phrases in another order than the written sentence.
- `gemini-3.8-flash`, 19 clips before its daily limit, language detected: de 2.8, en 0.0, es 2.0, fr 0.0, he 8.7 (3 clips).

## Long files

Error in percent, 10 minutes each; skipped words in brackets where above 1 %.

| File | gpt-transcribe | transcribe-1 | base | small |
|---|---|---|---|---|
| en | 0.2 | 6.0 (5.8) | 1.6 | 2.1 |
| de | 1.3 | 0.7 | 11.9 (1.3) | 2.8 |
| es | 0.0 | 2.1 | 7.3 | 0.0 |
| fr | 0.0 | 1.6 | 13.7 (1.2) | 4.1 |
| ja | 3.5 | 6.3 (1.2) | 16.1 (2.5) | 11.1 |
| zh | 0.6 | not measured | 10.6 | 2.5 |
| ru, FLEURS | 1.8 | not measured | 38.8 (14.8) | 20.7 (10.8) |
| he, FLEURS | 38.6 (18.9) | not measured | 68.3 (30.9) | 63.4 (38.5) |
| he, FLEURS, levels evened out | 20.0 (2.3) | 18.2 (5.5) | 63.6 | 46.3 |

- **Pieces against the whole file** (`gpt-transcribe`): 60 s pieces were as good or better: en 0.2 against 0.5, ru 1.8 against 2.4, zh 0.6 against 2.7, he 38.6 against 53.7.
- **Time for 10 minutes:** `gpt-transcribe` 24 to 28 s in pieces (13 to 17 s whole), `transcribe-1` 19 to 23 s; small 84 to 149 s, base 39 to 72 s. One hour online would take about 3 minutes (extrapolated, not run).
- **Chinese and Japanese marks** (#96): the longest stretch without a sentence mark was 55 characters in Chinese and 48 in Japanese with `gpt-transcribe`, close to base.
- **The level:** five Hebrew clips peak at about -40 dB, most of the others near 0 dB. Those sentences are mostly missing from the long reading, and each of them reads well when sent alone. Evening out was done per clip before joining; doing it per stretch between pauses, as the app would, is not measured. `small` gains from it too (63.4 to 46.3), so the on-device path loses quiet speech as well.

**Added with task 4 (2026-12-12):** the app levels with a moving window, not per clip: each 0.1 s is amplified until the loudest sample within 1 s of it is at 0.7 of full scale, by 40 dB at most (`SpeechLeveller`). On the unlevelled Hebrew file `small` then has 46.1 % word error (as recorded 63.4, per clip 46.3). With the app's recognizer `gpt-transcribe` then had 17.2 % on that file (1.7 % of the words skipped; as recorded it was 38.6 and 18.9, levelled per clip 20.0 and 2.3), and on one fixture clip per language 0 % to 3.7 % (`RealOpenAiSpeechTest`, about 5 US cents).

**Gemini with the app's recognizer (2026-12-13, task 4, `RealGeminiSpeechTest`):** all files were read, the Chinese one and the unlevelled Hebrew one included. Percent; long files with the language given, clips without.

| File, 10 minutes | error | skipped | added | longest stretch without a mark, characters | seconds |
|---|---|---|---|---|---|
| en | 0.0 | 0.0 | 0.0 | 122 | 20 |
| zh | 1.4 | 0.0 | 0.1 | 45 | 46 |
| ru, FLEURS | 2.3 | 0.2 | 0.0 | 228 | 34 |
| he, FLEURS, as recorded | 14.3 | 0.4 | 1.8 | 172 | 43 |

- **Against `gpt-transcribe`** with the same pieces and levelling: better on the Hebrew file (17.2 before). On en, zh and ru its figures are those of the spike's pieces (0.2, 0.6, 1.8), so they are close but not the same test.
- **The left-out piece** of the spike was in the English file (6.0 % error, 5.8 % skipped then). Cut as the app cuts, nothing is missing. This does not show that it cannot happen again.
- **One fixture clip per language:** he 10.3, ja 2.4, de 2.3, the other five 0.0; the language was detected on all 8.
- About 41 minutes of audio, 0.13 US dollars at list price, not billed.

## Calls and cost

| Model | answered | refused by a limit | 503 "high demand" | mean s, short clip | US dollars at list price |
|---|---|---|---|---|---|
| gpt-transcribe | 287 | 0 | 0 | 1.2 | 0.82 |
| gemini-transcribe-1 | 260 | 6 | 35 (12 % of calls) | 1.1 | 0.36, not billed |
| gemini-3.5-flash-lite | 153 | 2 | 3 | 1.5 | 0.05, not billed |
| gemini-3.8-flash | 19 | 29 | 1 | 38 | 0.01, not billed |

Paid in total: 0.82 US dollars to OpenAI (from the seconds each answer reports; the bill was not compared). The limit was 2.

The daily limit of `transcribe-1` was reached before the long Chinese file, half of the Russian one and one piece of the unlevelled Hebrew one. It can be run again after the reset.

## For the next tasks

- **Request:** `POST https://api.openai.com/v1/audio/transcriptions`, multipart, fields `model=gpt-transcribe`, `file`, and `languages[]` when the user chose one. The answer has `text`, `languages` (empty when none is sure) and `usage.seconds`. `HttpPoster` takes a finished body, so the multipart body has to be built in front of it.
- **Pieces:** at most 60 s of 16 kHz mono 16 bit WAV is 1.9 MB, far under the limit; progress and cancel work between pieces.
- **Level:** even out quiet stretches before sending, and check it on the levelled and unlevelled Hebrew file.
- **Gemini request:** `generateContent` with the audio inline works, stateless (the Interactions API of the guide stores by default); the language goes into `generationConfig.audioTranscriptionConfig.languageCodes`; the detected one is in each part's `audioTranscription.languageCode`.

## Not measured

The owner's own voice and any recording of a conversation (hand test), Android, a one hour file, cancel, several speakers, music with speech, MP3 input (the app sends what it decoded).

## To run again

```
python -I spikes/online-speech/fleurs.py <download folder> <speech folder>\fleurs\picked
python -I spikes/online-speech/transcribe.py <model> [--hint] [--piece 60] <wav files>
$env:GLYPHDRAFT_PRIVATE_SPEECH_DIR = "<speech folder>\fleurs\picked\fixtures"; .\gradlew :engine:jvmTest --tests "*SpeechBaselineTest*" --rerun
python -I -X utf8 spikes/online-speech/score.py <speech folder>
```

The log of every call with its text is `data/spike-readings/m9/calls.jsonl` (git-ignored). For the device columns of the long files, run `LongSpeechTest` with each model and copy its `long-*.txt` into `data/spike-readings/m9/device-<model>/`.
