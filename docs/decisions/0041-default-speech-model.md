# 0041: The speech model offered first

Date: 2026-12-05. Status: **accepted** by the owner on 2026-12-05. Replaces "base: default" in decision 0032 (point 2).

- **Problem.** The hand test of M5 (`docs/manual/m5.md`, finding 1): the owner did not like the quality of the default model, base.

## Decision

1. **Windows and Linux offer `speech-small` first, Android `speech-base`.** On the 4 GB emulator small left under 0.5 GB free (decision 0037), and no phone has been tested.
2. Each app says which pack it prefers (`OnDeviceEngine`, `ModelPack.preferred`); `speechPack` offers that one when none is installed. The list stays ordered from the least to the most accurate, and the most accurate installed one is still the one used.
3. The packs are named "Speech (smaller)" and "Speech (more accurate)".

Not chosen: small everywhere (risk of Android closing the app); choosing by the device's memory (a threshold would be a guess without real devices).

No migration: audio has not been in a release.

## Measured again, desktop (i5-10600K)

42 long files of 5 and 10 minutes through `LongSpeechTest`, language given, both models on the same files. Mean word error in percent (characters for zh, ja).

| Voice | Language | Files | base | small |
|---|---|---|---|---|
| own | en | 4 | 9.1 | 4.6 |
| own | ru | 4 | 19.9 | 4.5 |
| own | he | 3 | 62.3 | 37.0 |
| synthetic | en | 5 | 2.0 | 2.1 |
| synthetic | de | 4 | 12.0 | 5.0 |
| synthetic | es | 4 | 8.7 | 0.0 |
| synthetic | fr | 4 | 13.2 | 4.6 |
| synthetic | ru | 4 | 14.1 | 5.1 |
| synthetic | he | 3 | 45.8 | 29.5 |
| synthetic | zh | 4 | 8.6 | 2.2 |
| synthetic | ja | 3 | 16.8 | 11.8 |

- The only files where small was worse: four of English by an AI voice, by 0.5 points at most.
- One hour of English: small 8 min 28 s, error 2.1 (base in decision 0037: 3 min 37 s, 1.7). Ten minutes of audio: small about 1.5 to 3 min, base 45 s to 1.5 min.
- Cancel half way: small 1.7 s on a 10 minute file, 0.1 s on the hour; base 0.6 s.
- Failing files (small): refused or read as in decision 0037; the silent file gives no text.
- Short clips: figures as in decisions 0039 and 0040.

## What small does not cure

- **Made-up words on sound without speech (#93).** The sounds of the issue, made again (40 s each, so not the same files):

| Sound | base | small |
|---|---|---|
| Loud white noise | a sentence | "Thank you." |
| White noise, 0.05 | a sentence | "Thank you." |
| White noise, 0.01 | no text | no text |
| Melody | "The" | "Thank you." |
| Clicks | two sentences | no text |
| Hum in bursts | sentences | a sentence |
| Tone | "..." | "Thank you. BEEP" |

- **Chinese punctuation (#96).** In the 10 minute Chinese file small left one stretch of 105 characters without a sentence mark (base: 33 at most), the case decision 0040 left open. In the other Chinese and Japanese files no stretch passed 51 characters with either model. Since small is now offered on a computer, that case is more likely to be met there.

## Not run

Android with these builds, a phone, the memory of small over an hour. CI still measures base only: `SpeechBaselineTest` and `FixtureSpeechTranslationTest` measure small only where it is already in the models folder.
