# 0039: Speech end to end

Date: 2026-12-04. Status: proposed (M5 task 9; accepted by merging its pull request).

## Test

`FixtureSpeechTranslationTest` (`engine`) takes each speech fixture with speech in it to a translation: recognized by `OnDeviceSpeechRecognizer` (auto-detect; the language is chosen when another one was detected, as a user would), then translated by the engine the apps use, English into German and every other language into English. Once with each speech model that is installed. It fails when a step breaks (no recognition, no translation, another route), never on accuracy, as the speech baseline does.

- The figure is the chrF of the translation of what was heard against the translation of the clip's exact text, by the same models. It shows what recognition mistakes cost the translation, not how good the translation is.
- It also falls where nothing was misheard: the exact texts spell numbers out where the models write digits, punctuation differs, and the exact text has no paragraph break where a pause was.
- CI has base and the models for English and German clips. The table goes to `build/reports/speech/translation.md`, and `scripts/build.ps1` prints it.

## Desktop figures (2026-12-04, Windows, all models installed)

Error is the word error (characters for zh, ja) of decision 0035.

| Language | Voice | Into | base error % | base chrF | small error % | small chrF |
|---|---|---|---|---|---|---|
| English | own | German | 11.3 | 80.9 | 4.6 | 86.2 |
| Russian | own | English | 21.8 | 66.3 | 3.9 | 89.4 |
| Hebrew | own | English | 62.3 | 42.2 | 35.2 | 55.8 |
| English | synthetic | German | 2.0 | 91.6 | 2.1 | 88.3 |
| German | synthetic | English | 11.7 | 78.5 | 5.7 | 86.7 |
| French | synthetic | English | 15.2 | 75.5 | 3.8 | 77.8 |
| Spanish | synthetic | English | 5.7 | 89.2 | 0.0 | 94.7 |
| Russian | synthetic | English | 15.9 | 69.0 | 5.4 | 83.5 |
| Hebrew | synthetic | English | 48.3 | 44.6 | 30.6 | 61.1 |
| Chinese | synthetic | English | 7.6 | 53.3 | 2.1 | 66.6 |
| Japanese | synthetic | English | 15.1 | 46.6 | 11.6 | 58.7 |

- Four clips per row. A clip took 3 to 9 s with base and 5 to 13 s with small, the speech model loaded anew for each.
- Detected wrongly, so the language was chosen: base `de-04` (as English) and three of the four own Hebrew clips (as Russian), small one of them.

## Found: sentences lost where speech has no punctuation

The speech models sometimes write Japanese or Chinese without any punctuation. The translator cuts a text into sentences by it (decision 0015), so such a text reaches the translation model as one long sentence, and **the model then leaves parts out, without any sign**:

- `ja-01`, base: all heard, the sentence about ice cream and summer plans is missing from the translation.
- `ja-02`, small: three sentences heard, the third (the length of the journey) is missing.
- `ja-04`, small: the sentence about flour, sugar and the egg is missing.

Both models do it. Not fixed in this task, and noted in the README and `docs/manual/m5.md`. Ideas, none tried: ask Whisper for punctuated Japanese with a prompt as for Chinese (decision 0035); cut a long run without punctuation before translating. Other languages were not looked into.

## Not run

Android (the emulator rounds of tasks 7 and 8 did not take a translation through this test), a phone, real voices in German, French, Spanish, Chinese or Japanese.
