# 0032: Speech engine for M5

Date: 2026-12-03. Status: **accepted** by the owner on 2026-12-03. Evidence: `docs/spikes/m5-speech.md`.

- **Problem.** M5 needs on-device speech to text for the eight languages on Windows, Linux and Android, with a license that allows shipping.

## Decision

1. **Engine: Whisper, int8 ONNX, on the ONNX Runtime the app already ships**, with our own log-mel spectrogram, byte-level BPE decoder and greedy loop. No new native library. sherpa-onnx and whisper.cpp were not run: each adds native code, and ours works.
2. **Two models, both multilingual** (one download serves all languages):

| Model | Download | Use | Peak memory | Desktop time for an hour of audio |
|---|---|---|---|---|
| base | 78 MB | default | 1.2 GB | about 5 min |
| small | 250 MB | optional download marked "more accurate" (the exception to the 150 MB ceiling that the plan allows, like `he-en`); offered on Android too, with its memory need shown | 2.4 to 2.6 GB | about 10 min |

3. **Quality marks** by the bar of the plan (up to 10 % good, up to 25 % experimental, above poor). Own-voice figures count for en, ru, he; the others have synthetic voices only, so they are at most experimental, as AI-drawn pages were in M4.

| Language | base | small | Figures from |
|---|---|---|---|
| English | experimental (11.2) | good (4.6) | own voice |
| Russian | experimental (21.0) | good (4.8) | own voice |
| Hebrew | poor (61.1) | poor (35.2) | own voice |
| German, Spanish | experimental (9.0, 5.7) | experimental (3.7, 0.0) | synthetic |
| Chinese | experimental (10.5, after conversion to simplified) | experimental (2.1) | synthetic |
| Japanese | experimental (15.4) | experimental (11.6) | synthetic |
| French | experimental (14.5) | experimental (1.9) | synthetic, the clips of 2026-12-03 (point 7) |

4. **The user can give the language**; automatic detection fails for Hebrew half of the time.
5. **Guards** (task 6): no text when the no-speech probability is above about 0.65, an energy check for plain silence, a stop for repetition.
6. **Formats.** Android: WAV, MP3, M4A, Ogg, FLAC through `MediaExtractor`. Desktop in `v0.4.0`: WAV and MP3 (`javamp3`, MIT; not run yet, task 5 starts with real files and checks the code's origin). **No M4A, Ogg or FLAC on the desktop** in `v0.4.0`; the app says so, and a user converts such a file to WAV or MP3 first.
7. **French clips** are made again with the Gemini voice used for ru and he, before task 6. Done 2026-12-03: all four are detected as French; mean word error tiny 30.4, base 14.5, small 1.9 (the first clips: 275.6, 209.4, 32.1).

## Consequences

- Task 4: manifest entries for both models (the pinned hashes are in `spikes/speech/models.tsv`) and a kind on `ModelPack`.
- Task 6: tiny and base write Chinese in traditional characters. base needs a conversion or a simplified-Chinese prompt; both are extra work.
- A phone is not measured. small at 2.4 GB may be killed by Android on many devices; task 8 measures the app on the emulator, and no real-device claim is made.

## Not chosen for M4A on the desktop

- `jaad`, a pure Java AAC decoder: its code appears to be ported from the GPL decoder FAAD2 (spike report, "JAAD's origin"), and a shipped AAC decoder also raises the patent pool question.
- `ffmpeg` when the user has installed it: nothing shipped, but process handling and a hint in the app. The candidate if converting proves a nuisance.
- The operating system's decoder: native code for Windows (Media Foundation) and Linux (GStreamer, not always present); a task of its own.

## Long file for task 8

The plan's task 2 asked for one file of 10 minutes or more; it was not made. Task 8 starts by making it: a script joins the committed synthetic clips of one language with short pauses. About 19 MB, so it is generated when needed and never committed.
