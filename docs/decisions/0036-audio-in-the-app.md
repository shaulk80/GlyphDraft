# 0036: Audio in the app

Date: 2026-12-03. Status: done, M5 task 7. Builds on decisions 0032 to 0035.

## Choices

- **Home.** "Image" or "Audio" at the top of the first card. Both chosen files are kept; switching drops the result. Language and translation target are shared. The online reader, its mark and its consent concern images only.
- **First use.** With no speech model that hears the language, `speech-base` is offered; the recognizer starts after the download. Which pack is in use is one rule in `core` (`List<ModelPack>.speechPack`): the last installed one in catalog order (so `speech-small`), else the first listed, to offer.
- **Progress.** "Loading the speech model…" until the first report, then audio done of total (`0:12 of 1:05`) and Cancel. Reports that arrive after Cancel are ignored.
- **No speech.** An empty transcript shows the notice "No speech was heard in <file>." and stays on Home: its language would be a guess.
- **Result.** The screen of an image; the save name comes from the audio file.
- **Quality on screen** (left open by decision 0033). `ModelPack.accuracy` carries the marks of decision 0032. Home (language chosen) and Result say "experimental" or "often written down wrongly" for the model in use, and name the more accurate model while it is not installed. With auto-detect, Home says that detection often fails for Hebrew.
- **Credit.** Settings credits Whisper (OpenAI, MIT) and Xenova's conversion.
- **Android.** The picked file is not copied: it is read through the content resolver. A provider that hands out a pipe cannot be read by position, and the recognition then fails with a message.

## Left open

- Long files, memory, other failing files, Android in the background (task 8).
- README: formats, quality, privacy and the credit (task 9).
