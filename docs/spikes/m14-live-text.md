# M14 task 2: live text spike

2026-12-30 and 2027-01-01, on the owner's computer (i5-10600K, 12 threads, 32 GB, Windows 10), nothing else running during the timed parts. Decision: `docs/decisions/0076-live-text.md`.

## Result

**Live text works on a computer like this one, as a draft.** Measured against the gate of `docs/plan.md`, with Whisper small, the voice detector and the rule `grow5c10i3` (below):

| Gate | Measured | Met |
|---|---|---|
| Text within about 5 s after a phrase | median 2.6 to 3.4 s, 95 % within 4.6 to 6.6 s (en, ru, de, zh) | mostly: the slowest phrases take 1 to 2 s longer |
| Keeps up for 30 minutes | 30 minutes of the owner's Russian on the clock, each finished piece translated into English beside it: median delay 3.8 to 4.9 s in every 5 minutes, memory 3.3 GB and level | yes |
| The draft can be followed | words are added at the end; 4 to 17 % change after they were shown (Hebrew 22 %), often because the first words of a window were guessed | with small mostly yes, German starts badly; with base 18 to 53 % change |

- **A slower computer needs base.** Half as fast: small 7 to 8 s behind (median), base 3 to 4 s. A third as fast: small 12 to 15 s, base 4 to 5 s. Base makes two to five times as many mistakes in English and Russian.
- **The second reading after Stop stays.** The draft is as exact as the reading of a file in most languages, but in Chinese it lost the same whole sentence in 4 of 5 places.
- **Made-up sentences on noise (#93) are gone from live text:** the recognizer is not asked when the detector hears no speech.

## How to run

From the repository root. Build in PowerShell, the rest in Git Bash:

```
python -I spikes/live-speech/download.py              # Silero VAD into data/spike-models/m14
.\gradlew -p spikes/live-speech installDist           # after a change to the spike
bash spikes/live-speech/sweep.sh                      # base, then small; leaves out the tables that are there
bash spikes/live-speech/run.sh vad|file|live|real|first ...    # usage: run.sh without arguments
python -I spikes/live-speech/follow.py "data/spike-readings/m14/log-*.txt"    # ways to show the draft
```

The spike compiles the app's own speech code. `live` feeds a file frame by frame, runs each reading at once and adds its measured time to a counted clock, so other work on the computer spoils the delays; `JOPT=-Dslower=2` counts every reading double. `real` does the same on the clock, with `JOPT=-Dto=ru` also translating each finished piece beside it, and prints memory and processor time. Tables, texts and logs go to `data/spike-readings/m14` (git-ignored).

## Rules

- **piece**: each phrase is read by itself. **grow**: a phrase is read again together with what came before it, until the window is 15 s long (`c10`: 10 s) at the end of a phrase; then it is finished.
- The digit is the pause that ends a phrase (`5` = 0.5 s, `3` = 0.3 s). `i2`, `i3`: also read in the middle of a phrase, after 2 or 3 s of new sound, when the recognizer is free. `level`: pauses by the app's loudness rule instead of the voice detector. `mixed`: what is read in the middle of a phrase is read by base, the rest by small.
- Delay: from a sound until a text that has heard it is shown, so it includes up to 3 s of waiting for the next reading. Rewritten: words that changed or went after they were shown, as a share of the final words. Error: word error, for Chinese and Japanese character error.

## Base: which rule

**Rules, base, 5 minutes of the owner's English** (`en-own1`; the only file with every rule). Delay: from a sound until a text that has heard it is shown. Rewritten: words that changed or went after they were shown, as a share of the final words.

| Rule | Error % | Delay median, 95 %, max (s) | Recognizer busy % | Rewritten % |
|---|---|---|---|---|
| read as a file | 8.2 | | 6.6 | |
| piece5 | 7.5 | 6.3, 15.4, 18.0 | 7.4 | 0 |
| piece3 | 11.2 | 4.0, 10.8, 14.7 | 9.7 | 0 |
| piece3max8 | 16.2 | 3.5, 8.1, 9.3 | 13.6 | 2.2 |
| piece3i2 | 11.2 | 1.6, 2.6, 3.2 | 32.3 | 23.1 |
| grow5 | 8.5 | 6.4, 15.7, 18.4 | 8.6 | 6.2 |
| grow5i2 | 8.5 | 1.9, 3.1, 3.9 | 39.1 | 37.9 |
| grow5i3 | 8.5 | 2.4, 4.0, 4.7 | 30.5 | 27.7 |
| grow3i3 | 9.7 | 2.3, 3.9, 4.6 | 29.6 | 26.1 |
| grow5i3level | 8.2 | 2.3, 4.3, 6.2 | 23.7 | 18.4 |

- Without reading in the middle of a phrase the text comes too late: running speech has few pauses.
- `grow5i2` and `grow5i3` stay under 5 s here at about the error of the file reading.
- `piece3max8` and `grow3i3` are left out of `sweep.sh` to save time (worse error here; on the Russian file `piece3max8` was the worst of the three rules that ran).

**Rules, base, the other four 5 minute files** (2027-01-01, computer idle). Error % / delay 95 % in s / recognizer busy % / rewritten %:

| Rule | ru-own1 | de-syn1 | es-syn1 | zh-syn1 |
|---|---|---|---|---|
| read as a file | 20.6 | 11.1 | 9.5 | 7.3 |
| piece5 | 18.7 / 13.6 / 9 / 0 | 15.0 / 15.4 / 9 / 0 | 7.9 / 8.9 / 11 / 0 | 16.0 / 8.3 / 15 / 0 |
| piece3 | 18.3 / 12.9 / 10 / 0 | 17.1 / 9.6 / 11 / 0 | 7.3 / 5.0 / 15 / 0 | 19.0 / 5.2 / 18 / 0 |
| piece3i2 | 16.8 / 3.1 / 40 / 51 | 17.9 / 2.6 / 36 / 24 | 7.2 / 2.5 / 32 / 8 | 19.0 / 2.5 / 31 / 8 |
| grow5 | 17.4 / 13.6 / 12 / 7 | 11.6 / 15.7 / 19 / 4 | 7.6 / 9.5 / 17 / 2 | 8.4 / 9.7 / 28 / 7 |
| grow5i2 | 17.8 / 3.1 / 43 / 62 | 11.6 / 3.8 / 58 / 26 | 7.6 / 3.4 / 43 / 21 | 8.4 / 5.2 / 54 / 30 |
| grow5i3 | 17.4 / 4.0 / 32 / 49 | 11.6 / 4.7 / 44 / 24 | 7.8 / 4.2 / 34 / 23 | 8.4 / 5.7 / 43 / 18 |
| grow5i3level | 18.3 / 4.3 / 27 / 28 | 16.1 / 4.6 / 40 / 18 | 8.4 / 4.1 / 31 / 11 | 10.6 / 5.3 / 41 / 21 |

- Rules that do not read in the middle of a phrase are out (95 % of the delays up to 16 s).
- `grow` stays within about 1 point of the file reading or is better; `piece` is much worse in German and Chinese (short pieces lack what came before).
- The loudness rule makes more mistakes than the voice detector: clearly in German and Chinese, slightly in Russian and Spanish; in English slightly fewer.
- So small was measured with fewer rules, and with a shorter window (`c10`) because each of its readings takes two to three times as long.

## Small

Five minute files, `grow5c10i3`. `own` is the owner's voice, the others are synthetic.

| File | Error %, as a file | Error %, live | Delay median, 95 %, max (s) | Busy % | Rewritten % |
|---|---|---|---|---|---|
| en-own1 | 4.8 | 3.8 | 3.4, 5.0, 5.5 | 59 | 12 |
| ru-own1 | 3.9 | 3.9 | 3.9, 5.8, 6.8 | 73 | 11 |
| de-syn1 | 5.5 | 4.1 | 4.5, 7.7, 12.2 | 79 | 16 |
| es-syn1 | 0.0 | 0.0 | 4.6, 6.8, 9.6 | 85 | 4 |
| fr-syn1 | 4.8 | 6.2 | 4.3, 6.4, 7.9 | 73 | 8 |
| zh-syn1 | 1.9 | 11.1 | 4.5, 7.8, 10.5 | 78 | 7 |
| ja-syn1 | 11.0 | 12.2 | 4.4, 6.8, 8.4 | 78 | 4 |
| he-own1 | 41.8 | 35.0 | 4.2, 6.7, 9.3 | 73 | 22 |

The other rules on en, ru, de, es, zh: `grow5i3` (15 s windows) has about the same error but for German (6.0) and Chinese (3.7) and is later (95 %: 5.6 to 12.8 s); `piece3i2` is earlier (95 %: 3.9 to 5.2 s) and worse (German 14.7, English 6.7, Spanish 1.7, Chinese 6.6).

- **Chinese:** the 11.1 % is one sentence (the train to Hangzhou) that is missing in 4 of 5 repetitions, and a part of the next one once. It is there in the reading of the file and with 15 s windows. Two runs gave the same.
- **Noisy clips** (`03`, 13 to 19 s each), live and as a file: en 12.1 and 15.2, ru 8.3 and 12.5, he 59.3 and 63.0; live only: de 3.7, es 0.0, fr 5.1, zh 4.8, ja 7.9.

**30 minutes on the clock**, `ru-own30` (the owner's four Russian clips in turn), translated into English beside it: error 4.9 %, delay median 4.2 s, 95 % 6.6 s, max 12.8 s, 3.2 of 12 threads on average. Each of the 127 finished pieces was translated in 0.74 s (median; 2.5 s at most) with the model kept loaded. Base, 5 minutes of the same: 2.1 GB, delay median 2.7 s, 1.7 threads.

**As on a slower computer** (reading times doubled or tripled, `grow5c10i3`, en-own1 / ru-own1 / es-syn1):

| | Delay median (s) | Delay 95 % (s) | Error % |
|---|---|---|---|
| small, twice | 6.9 / 8.4 / 8.4 | 10.3 / 13.1 / 12.4 | 3.8 / 4.1 / 0.0 |
| base, twice | 3.2 / 3.6 / 3.4 | 4.7 / 5.5 / 5.3 | 7.5 / 18.9 / 14.5 |
| small, three times | 11.9 / 14.9 / 14.2 | 18.8 / 25.6 / 19.5 | 3.8 / 3.7 / 0.0 |
| base, three times | 4.1 / 5.0 / 4.6 | 6.0 / 8.2 / 7.0 | 7.5 / 19.4 / 14.3 |

With the 10 s window base gets Spanish wrong more often (14.5) than with 15 s (7.8).

## Showing the draft

Worked out from the logs of every reading (`follow.py`): words rewritten in %, and how much later than at once a word is there (mean).

| | All at once | Last 2 words held back | Only what two readings agree on |
|---|---|---|---|
| small, en-own1 | 12.2 | 7.0, 0.7 s later | 0.5, 3.5 s later |
| small, ru-own1 | 11.5 | 5.1, 0.8 s | 2.8, 3.2 s |
| small, de-syn1 | 17.4 | 15.6, 0.6 s | 10.7, 3.7 s |
| small, zh-syn1 | 7.3 | 7.0, 0.5 s | 3.9, 3.7 s |
| base (`grow5i3`), en / ru / de | 27.6 / 53.2 / 34.8 | 23.7 / 43.3 / 34.1 | 22.5 / 8.6 / 27.9, about 5 s |

What changes, by the logs: in Russian and Chinese mostly the last three words; in English also numbers ("eight", "8") and single words further back; in German the start of a window, which is sometimes nonsense after 3 s ("Geh's down in my brother and ease to food some park") and right one to three readings later. Base swings between spellings far back in the window.

So holding back the last words helps in some languages only. Best: show everything at once, what two readings agree on in the normal colour and the rest in grey. Nothing comes later, and what looks settled seldom changes with small (German: 11 %).

**Mixed** (base drafts, small for the finished text): median delay 1.8 to 2.6 s instead of 3.4 to 4.2 s, but 25 to 69 % of the words are rewritten, and both models are in memory. Not worth it.

## Sound without speech, and the language

**Voice detector.** Silero VAD (repository license MIT, 2.2 MB, ONNX) hears nothing in 6 of the 7 sounds of #93 and one short blip in the melody, nothing in `silence-01`, and speech in every clip, the noisy ones too, where the loudness rule finds no pause at all. It takes about 4 ms per second of sound.

- The 7 sounds of #93 and `silence-01`: with the detector nothing is read and no text comes, with either model; only the melody has a blip that would be read (no text came of it), and the rule "less than 0.3 s of speech is not read" stops that too. With the loudness rule small writes "Thank you." and the like for 4 of the 7 sounds, base sentences for 6 of 7.
- **Language from the first seconds of speech,** 32 synthetic clips and 12 of the owner: after 3 s small is right in 31 and 10, base in 30 and 10. The mistakes: German `de-04` (taken for English by both, by base also after 10 s), base `de-01`; the owner's Hebrew is taken for Russian in 2 of 4 clips, and waiting for 10 s helps small in one of them; base then takes a third one for Russian. All others, 2 s included, are right (but for `es-03` with small, which needs 3 s, and `de-03` with base).

## Not measured

A real microphone (task 4), a phone (part 2), Linux, a slow computer for real (only counted), real voices but the owner's, two people speaking, a language that changes while speaking.
