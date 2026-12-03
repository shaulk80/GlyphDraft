# 0035: The Whisper pipeline

Date: 2026-12-03. Status: done, M5 task 6. Builds on decisions 0032 to 0034.

## Pipeline

`OnDeviceSpeechRecognizer` (`engine/speech`): audio from `AudioDecoder` in pieces, cut into windows (`SpeechSegmenter`), each read by Whisper (`WindowReader`: log-mel, encoder, greedy decoder without timestamps), texts joined (`Transcript`). Not wired into the apps yet (task 7).

## Choices

- **Model.** `speech-small` when installed, else `speech-base` (left open by decision 0033).
- **Loaded per recognition, released after it.** It needs 1.2 to 2.6 GB, which must not stay taken while the text is translated. The cost is the load time on every file.
- **Language.** Without a hint, the most likely of the app's eight languages in the first window with speech; it then stays for the whole audio.
- **Windows.** A frame of 0.1 s is quiet when it is 20 dB below the loudest so far (limit kept between -55 and -40 dBFS). A pause of 2 s ends a window and starts a paragraph; a window that reaches 30 s is cut at its quietest 0.3 s in the second half.
- **No speech, no text.** Sound that never rises above the quiet limit is not given to the model; a window with a no-speech probability above 0.65 gives no text; writing stops when it loops (a group of ids four times in a row, twelve ids at least) and keeps the group once.
- **Chinese** is asked for with the sentence 以下是简体中文的句子。 before the window. Without it the models often wrote traditional characters, base without punctuation too. No conversion table.
- **Not done:** timestamps, beam search, temperature fallback, the text of the previous window as context, `lowQuality` for speech (always false).

## Measured

Desktop, `SpeechBaselineTest`, all fixtures, language given: mean word error (characters for zh, ja) in percent. In brackets the spike (single window per clip) where it differs by more than one point.

| Voice | Language | base | small |
|---|---|---|---|
| own | en | 11.3 | 4.6 |
| own | ru | 21.8 | 3.9 |
| own | he | 62.3 (61.1) | 35.2 |
| synthetic | en | 2.0 | 2.1 |
| synthetic | ru | 15.9 | 5.4 |
| synthetic | he | 48.3 (45.4) | 30.6 (29.4) |
| synthetic | de | 11.7 (9.0) | 5.7 (3.7) |
| synthetic | es | 5.7 | 0.0 |
| synthetic | fr | 15.2 | 3.8 (1.9) |
| synthetic | zh | 7.6 (30.4) | 2.1 |
| synthetic | ja | 15.1 | 11.6 |

- The silence clip gives no text with either model. No quality mark of decision 0032 changes, except that Chinese needs no conversion.
- **The pause clips are now two windows**, which costs the second one its context: `de-04` got worse (base 10.8 to 21.6, small 0.0 to 8.1), others better or the same. On base, `de-04` is also detected as English from its short first part.
- Hebrew detection on the owner's voice: base 1 of 4, small 3 of 4.
- All 45 clips (about 12 minutes of audio) took 104 s with base and 218 s with small on the desktop (i5-10600K), the model loaded anew for each.

## Not measured

Android (task 8), audio of many minutes (task 8), a phone.
