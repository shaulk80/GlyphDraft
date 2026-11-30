# 0027: Handwriting end to end

Date: 2026-11-30. Status: proposed (M4 task 11; accepted by merging its pull request).

## Test

`HandwritingTranslationTest` (`engine`) takes each handwriting fixture through the engine the apps use: read (auto-detect; Hebrew is chosen, since handwritten Hebrew is not detected, 0023), then translate, English into German and every other language into English. It fails when a step breaks (no reading, another language than the page's, no translation, another route), never on accuracy, as the baseline does (0022).

- The figure is the chrF of the translation of the lines that were read against the translation of the lines of the page's exact text. It shows what reading mistakes cost the translation, not how good the translation is.
- **Line by line, not the running text the app translates.** The exact text has no line places, so its running text could only be judged from the characters, which joins other lines than the engine does: pages read with 0.0 % CER then scored as low as 44. The app's own translation (of the running text) still runs on every page and is printed.
- CI has the models for English and German pages (10 of 41); the others run where the models are. The table goes to `build/reports/handwriting/translation.md`, and `scripts/build.ps1` prints it after the baseline.

## Desktop figures (2026-11-30, Windows, all models installed)

| Language | Samples | Into | Pages | Mean CER % | Mean chrF |
|---|---|---|---|---|---|
| English | real | German | 5 | 2.8 | 79.8 |
| Russian | real | English | 5 | 19.7 | 24.0 |
| Hebrew | real | English | 6 | 64.1 | 12.7 |
| German | AI-drawn | English | 5 | 1.3 | 89.6 |
| French | AI-drawn | English | 5 | 0.9 | 95.4 |
| Spanish | AI-drawn | English | 5 | 0.4 | 100.0 |
| Chinese | AI-drawn | English | 5 | 0.0 | 100.0 |
| Japanese | AI-drawn | English | 5 | 0.9 | 91.1 |

- Every page read with 0.0 % CER scored 100. A few wrong characters cost much: `en-05` (9.5 % CER) scored 51.
- **Russian in capitals translates badly even when read right.** `ru-01` (0.8 % CER) scored 18. The model on its exact text, in capitals, writes a long run of "please" and gets most lines wrong; on the same text in lower case it translates them recognizably. So this is the translation model on capitals, not the reading; printed capitals were not tried.
- **Some wrapped lines are not joined**, so a sentence is translated in two parts (`de-03`: "After lunch we" / "Board games played and tea drunk"; also `de-05`). The cause (0021 on handwritten line places) was not examined.

## Android emulator (API 37, x86_64, debug APK, 2026-11-30)

The app's screens, driven through `adb`: pick the page, choose the target, "Recognize text". The app was started anew before each page, so the peak (resident set, `VmHWM`) belongs to that page; at start it holds about 220 MB. Read: the app's log. Models were copied into the app, not downloaded.

| Page | Language | Into | Read s | Peak MB | Outcome |
|---|---|---|---|---|---|
| `en-04` | detected | German | 4.3 | 841 | translated |
| `de-04` | detected | English | 3.3 | 851 | translated |
| `ru-03` | detected | English | 3.4 | 850 | translated |
| `zh-04` | detected | English | 2.7 | 885 | translated |
| `ja-05` | detected | English | 2.9 | 881 | translated |
| `he-02` | Hebrew chosen | English | 0.5 | 682 | translated, marked experimental |
| `he-school` | Hebrew chosen | English | 1.7 | 699 | "looks wrong", then "Translate": 46 s |

- From the tap to the translation on the screen took 7 to 11 s for the first six pages; the figure includes about 2 s of polling.
- Translation alone, the model load included (debug probe, exact texts of six pages on one line each): 1.9 to 4.1 s, process peak 757 MB.
- The 46 s are the translation of 639 characters of misread Hebrew.
- Without the Russian reading model `ru-03` came back as English, marked "looks wrong" and not translated (#51). Handwritten Hebrew with auto-detect (`he-02`) came out the same way (0023).
- No crash seen. Not run: the online reader, a real device, downloads.
