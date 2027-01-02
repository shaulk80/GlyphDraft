# 0079: The live recognizer

Date: 2027-01-01. Status: proposed (M14 task 5; accepted by merging its pull request). Carries out 0076; the studio screen comes with task 6.

## Decision

1. **`LiveSpeechRecognizer` is a seam in `core`.** What it starts is the `SoundListener` of a recording, has one `LiveSpeechState` to show (segments with start, end and whether they are finished; the whole text; how much of it is settled) and is stopped by the caller. The recording never waits for it: the sound is queued, also while the models load.
2. **The voice detector is a pack of its own** (`SpeechManifest.voiceDetector`, 2.2 MB, downloaded like every model). As a file of the speech packs it would have made the installed ones incomplete.
3. **"Too slow" is the median of the last 15 readings over 4 s** (`ReadingPace`). Base then takes over for the rest of the recording, if it is installed; never both in memory. The last 7 readings were too few: small was given up on the owner's computer in 6 of 8 files.
4. **At a pause the window is always read with care,** also when a draft has just heard all of it. Without that, base lost sentences in Chinese (16.0 % wrong, 8.4 % with it).
5. **Far behind** (the hint of 0077, point 8) is 15 s, until it is under 10 s again. When more than 60 s of speech waits, the waiting windows are given up and "…" stands in their place; a window that was read, or is being read, keeps its text.
6. **Stop breaks off at once** and releases the models for the second reading; the last seconds may be missing in the draft.
7. **A failure** ends the live text, keeps what is written and is told in the state; the recording does not notice.

## Measured

Owner's computer, idle, on 2027-01-02, with the rule of point 3; base on 2027-01-01, kept from the start (`GLYPHDRAFT_LIVE_SPEECH_STAYS`), while another program used about one core. Error % / delay median, 95 % in s:

| File | small | longest median of 15 readings (s) | base |
|---|---|---|---|
| en-own1 | 3.8 / 3.5, 5.1 | 2.5 | 8.5 / 2.4, 3.9 |
| ru-own1 | 3.9 / 3.7, 5.5 | 2.5 | 17.4 / 2.5, 4.1 |
| de-syn1 | 3.5 / 4.2, 6.5 | 2.9 | 11.6 / 2.8, 4.9 |
| es-syn1 | 0.0 / 3.7, 5.3 | 2.3 | 7.6 / 2.4, 4.3 |
| fr-syn1 | 6.2 / 5.2, 8.5 | 3.6 | 14.4 / 2.7, 4.5 |
| zh-syn1 | 11.4 / 4.6, 7.4 | 2.9 | 8.4 / 3.2, 6.5 |
| ja-syn1 | 12.2 / 4.4, 6.6 | 2.8 | 15.3 / 2.7, 4.4 |
| he-own1 | 35.0 / 4.0, 6.3 | 2.5 | 69.0 / 2.8, 4.6 |

- **Small was kept in all eight files and for 30 minutes** (`ru-own30`: 4.9 %, delay median 3.8 s, 95 % 5.7 s, at most 7.5 s). With the rule as it was first (7 readings) base had taken over there, and 8.8 % was wrong.
- **Base takes over on a slower computer,** each reading counted several times, in en, ru and es:

  | Readings counted | taken over after | error % | delay median, 95 % (s) |
  |---|---|---|---|
  | 2 times | 33, 15 and 15 readings | 6.0, 14.0, 6.1 | 4.4, 8.7 / 4.0, 9.1 / 4.1, 8.4 |
  | 3 times | 15 readings each | 7.2, 13.3, 4.4 | 5.4, 12.3 / 6.7, 16.4 / 7.0, 15.6 |

  At half the speed it comes close to the limit: a computer a little faster than that keeps small and is later with its text.
- On 2027-01-01, with the computer busy, small took up to 4.9 s by the same measure in Japanese and 4.3 s in Chinese: there base would have taken over.
- **Noisy clips** (13 to 19 s each), small / base: en 15.2 / 39.4, ru 12.5 / 58.3, he 63.0 / 66.7, de 3.7 / 18.5, es 0.0 / 2.9, fr 5.1 / 20.5, zh 4.8 / 16.7, ja 7.9 / 18.4. Small is that of the spike but for one word each in en, ru and he.
- No text from the clip of silence, and (on 2027-01-01) from the seven sounds of #93.

## Accepted

- A computer that is busy only for a while loses small for the rest of that recording. It is the draft only.
- Not tried: a real microphone with live text (task 6 brings the screen for it), Linux but for the tests, a computer that really is slow.
