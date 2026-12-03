# 0037: Long audio, and where the text got lost

Date: 2026-12-03. Status: done, M5 task 8; "Left open" has a question for the owner. Builds on decisions 0032 to 0036.

## What was run

Files of 10 and 60 minutes joined from the speech fixtures (`PrepareSpeech.java --join`, 1 s between clips), and of the owner's own clips (kept outside the repository), through `LongSpeechTest` on the desktop (i5-10600K) and through the app on the emulator (API 37, x86_64, 4 GB).

## The cut of a long stretch

A window that reaches 30 s was cut at its quietest 0.3 s (decision 0035). A silent comma pause then beat the longer pause between two sentences, the next window began in the middle of a sentence, and the model often wrote that rest only and left out what followed. **Now it is cut in the longest pause (0.3 s or more) of the second half**, of equals the last; without a pause, at the quietest place as before. Every figure of decision 0035 is unchanged (clips, both models).

Word error of the long files (characters for zh), percent:

| File (about 10 min) | base before | base now | base with timestamps (tried, not kept) | small now |
|---|---|---|---|---|
| en synthetic, WAV | 18.4 | 1.6 | 5.3 | 2.1 |
| en synthetic, MP3 | 3.8 | 2.0 | 5.5 | |
| en own | 9.1 | 8.9 | 15.0 | |
| ru own | 17.2 | 17.3 | 17.7 | 4.3 |
| ru synthetic | 13.8 | 14.5 | 15.3 | |
| de synthetic | 17.1 | 11.9 | 12.0 | 2.8 |
| fr synthetic | 13.5 | 13.7 | 13.6 | |
| es synthetic | 30.6 | 24.2 | 6.5 | 0.0 |
| zh synthetic | 9.7 | 10.8 | 24.0 | |

**The cut does not cure it.** base still ends some windows early (es: after the first sentence and a word of the next). The cause is decoding without timestamps.

## Time, memory, Cancel

| | base | small |
|---|---|---|
| Desktop, 10 min | 33 to 53 s | 83 to 107 s |
| Desktop, 60 min | 3 min 37 s, error 1.7 % | not run |
| Desktop, peak working set (test process) | 1.5 GB, flat over the hour | 2.9 GB |
| Emulator, 10 min WAV / MP3 / M4A | 63 / 93 / 105 s | WAV 180 s |
| Emulator, peak resident memory | 1.2 GB, about 0.25 GB afterwards | 2.5 GB, under 0.5 GB left free |

- Cancel ends the work within 0.2 s on the desktop; on the emulator the screen was free and the memory released a few seconds later.
- Progress moves in steps of up to 37 s of audio; the screen stayed usable.
- **Android in the background:** with Home pressed and with the screen off the recognition went on, the process was not frozen. An emulator on power says little about a phone; **no foreground service and no wake lock are added**. The 60 minute file was cancelled on purpose at 35 minutes.

## Files that fail

| File | Desktop | Android |
|---|---|---|
| Text, random bytes, empty file, cut-off header | refused, names the file | same |
| WAV header without sound, silent file, noise after a valid header | "No speech was heard" | same |
| Cut-off WAV or MP3 | the part that is there, no warning | same |
| MP3 with 30 kB of rubbish in the middle | refused as a whole | reads what it can |
| Cut-off M4A | M4A is refused anyway | refused |

No crash. An empty file is called damaged or not audio, not "empty"; left as it is.

## Left open

- **Missing sentences with base** (README says so). The usual cure is to decode with timestamps and go on from the last one written. Switching the timestamps on alone, as tried here, helps Spanish and hurts own English and Chinese; the resume and the timestamp rules in full, then a new measurement of every language, are a task of their own. The owner decides whether it comes before `v0.4.0`.
- Not run: the desktop app's own screens with a long file (its audio dialog is the owner's hand test), a phone, small on 60 minutes.
