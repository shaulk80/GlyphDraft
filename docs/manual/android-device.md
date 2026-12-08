# Android on a real device: results

First run of the app on a real phone, 2026-12-06. Until now Android was tried on the emulator only (API 37).

## Device

| Item | Value |
|---|---|
| Phone | Xiaomi Redmi Note 11 |
| OS | MIUI 1.0.8.0.TGCMIXM (as reported by the owner), Android 13 TKQ1.221114.001 |
| Memory, storage | 6 GB RAM, 128 GB storage |
| Processor | Snapdragon 680, 8 cores, 2.4 GHz (arm64-v8a) |
| Build | `v0.4.0` release APK |

## Results, first round

| # | Feature | Result | Date |
|---|---|---|---|
| 1 | OCR: all the sample images (the online reader was not tried) | ok, quality matches the PC tests | 2026-12-06 |
| 2 | Translation | ok | 2026-12-06 |
| 3 | Audio, "Speech (smaller)": `en-s01.wav` (synthetic voice, 13 s) | ok, about 5 s | 2026-12-06 |
| 4 | Audio, "Speech (more accurate)" (downloaded after the smaller one): the same file | ok, about 21 s (4 times slower), no crash | 2026-12-06 |
| 5 | Model download | ok | 2026-12-06 |
| 6 | Background work: screen turned off during recognition | The work seems to pause. On return the app sometimes finished the recognition, sometimes it had restarted (the process was killed) | 2026-12-06 |

## Findings

| # | What | Decision (fix, issue, accept) | Date |
|---|---|---|---|
| 1 | A downloaded model cannot be removed in the app; only "Clear data" in the Android app settings (or uninstalling) frees it, and that also removes the other models and settings | Issue #100 | 2026-12-06 |
| 2 | Recognition is not reliable in the background: it pauses with the screen off, and the app process can be killed (known gap, "state is lost when the OS kills the background process"). The MIUI battery setting "No restrictions" changes nothing (second round, row 4) | Accepted (owner, 2026-12-06): many phone apps behave so; not worth a foreground service. The README says to keep the screen on | 2026-12-06 |
| 3 | With both speech models installed the app always uses the more accurate one (decision 0041, point 2); the owner cannot choose the smaller one, or free a model, without clearing the app data. Proposal by the owner: an option to set the active model | Issue #100 | 2026-12-06 |
| 4 | Hebrew speech is poor with the smaller model and mistaken with the more accurate one, as on the PC: a limit of the Whisper models | Issue #101 (spike: a better Hebrew model) | 2026-12-06 |

## Second round: the next hand test on the phone

Real voice (the owner's own clips) and a 5-minute file, screen on. Times by stopwatch. Files: `C:\Vibe\z_tmp\GlyphDraftTests\Speech\long\en-5min-own.wav` (300 s: `en-01` to `en-04` joined) and the owner's `ru-01.wav`, `he-01.wav`.

| # | Do | Expect | Result | Date |
|---|---|---|---|---|
| 1 | An English clip, 64 s, "Speech (smaller)", then "Speech (more accurate)" | Read; time noted | smaller 24 s, good with few mistakes; more accurate 57 s, almost perfect | 2026-12-06 |
| 2 | `ru-01.wav` (16 s) and `he-01.wav` (18 s), both models | Read | smaller: 9 s for each; Russian ok, Hebrew poor (as on the PC). More accurate: Russian 20 s, Hebrew 21 s; Hebrew readable, with some mistakes and mixed-up words (as on the PC) | 2026-12-06 |
| 3 | `en-5min-own.wav`, both models, screen on | Read; time noted | smaller 1:19, good; more accurate 3:33 (the owner wrote "3.33"), good; no crash on 6 GB | 2026-12-06 |
| 4 | A file, screen off, back after a minute, with the MIUI battery setting "No restrictions" | Note whether it finished | no effect: the work paused while the screen was off | 2026-12-06 |

Row 4 does not say whether Autostart and the lock in the recent-apps list were tried as well; a short repeat with them would tell.

## Third round: choosing and removing a speech model (issue #100, decision 0042)

On the phone, with both speech models installed (the build with the change; not in `v0.4.0`). Run on the M6 build; all ok, reported 2026-12-08.

| # | Do | Expect | Result | Date |
|---|---|---|---|---|
| 1 | "Settings", "Language models" | Both speech models show "In use" or "Use this model", and "Remove" | ok | |
| 2 | "Use this model" on "Speech (smaller)", read a 64 s clip | 24 s as in the second round | ok | |
| 3 | Close the app and open it again | The choice is kept | ok | |
| 4 | "Remove" on "Speech (more accurate)", "Cancel", then "Remove" again and confirm | Cancel deletes nothing; then "Removed Speech (more accurate)."; it offers "Download 238.5 MB"; the free space grew | ok | |
| 5 | "Remove" on the last speech model | The dialog warns that audio cannot be read until one is downloaded | ok | |
