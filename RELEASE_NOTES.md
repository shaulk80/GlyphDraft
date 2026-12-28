# Release notes

## 0.12.0 (many files in one run)

On a computer the app can now work through a whole list of images and audio files. On your device it reads, listens and translates as before.

- **Batch processing (Windows and Linux):** "File", "Batch processing…" (Ctrl+B), or drop several files on the window. Choose the languages and a folder, press "Start", and each file is read (or written down) and translated, one after another.
- **Each result is saved at once,** as a text file for each input or as one joined file in the order of the list. A file that is there already is never overwritten.
- **One bad file does not stop the rest:** it is marked with the reason and can be tried again. When the network or a service fails, the run pauses, and "Continue" goes on where it stopped.
- **Before anything is sent to an online service,** the app says how many files go to which service.
- **API keys on Windows are now encrypted** for your Windows account. Keys you have already entered are encrypted at the first start; you do not have to enter them again. **If you go back to an older version, you have to enter them again.** A backup made before the update still holds them in the clear.
- **Fixed:** closing the window while the app was working could crash it (also in 0.11.0 and before).
- **Fixed, also on the phone:** for a picture without text, Claude could answer with a sentence that was shown as the text (#154). All three online readers are now asked for a fixed mark, and the app says "No text was found".
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`. Playing audio needs the ALSA library (`libasound2`), which desktop systems usually have.
- Android: APK, signed with the project's own key; it installs over 0.11.0. It has no batch.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- The language of the app: what the system draws (the inside of a file dialog, the camera question and the photo picker of Android) stays in the system's language, and the details of an error can be in English. The app does not take over the system's language by itself. The README is in English only.
- The text, your changes and the translation are not kept after you close the app: save them.
- Android, when the system closes the app in the background: the image or audio has to be chosen again, and undo steps and a running step are lost. A very long text (above 256 KB compressed) is not kept. Tried on one phone only.
- The batch: on a computer only, and one file is worked on at a time. The list, the chosen folder and the kind of result are not kept after you close the app, and closing it during a run ends the run without a question (what was saved stays). It takes files, not folders.
- The batch needs memory: up to 4.6 GB in our test with the more accurate speech model. On a computer with 8 GB choose the smaller one in Settings.
- The main screen takes one file at a time. A picture dragged out of a browser may not open: save it first.
- The places of the dividers are not kept after the app closes.
- Linux: in WSL the window is sometimes black after the start; maximize it (#168). Not checked on a native Linux desktop.
- Linux: the window shows a generic icon in its corner (#30).
- Audio on Windows and Linux: WAV and MP3 only, and no MP3 below 32 kHz.
- Online reading: a picture without text is now reported as such, but a model that answers in its own words anyway is still taken at its word. A dark photo with more in it than plain noise is still sent, and a model may make up text for it.
- Online speech: Gemini refused a one-hour file with a free key (cause unknown; OpenAI took 2 minutes). The services were not measured on a conversation, several speakers, music with speech or a poor microphone, and OpenAI read one noisy Hebrew recording wrong.
- Online speech with Gemini: the service is sometimes too busy to answer, and once left out part of a recording in our test. A free key allows 300 requests a day.
- Nothing online was measured on a phone. Prices are list prices counted from the tokens used, not from a bill.
- A page with short lines (such as opening hours) can lose its lines in translation, with every model.
- Online reading with Haiku: handwritten Hebrew is read badly, and about 4 in 10 of its Hebrew words were not on the page. The note in Settings says so.
- Online reading with Sonnet: weaker than Opus on handwritten Hebrew and on corrections. Printed pages were not measured with Sonnet or Haiku.
- Online translation with Sonnet or Opus is slower and costs much more than with Haiku, with little gain; a long text can take half a minute.
- Online translation needs the network and your own API key. A translation you cancel may still finish on the server and be billed.
- Online translation: an instruction written in the text is translated, not obeyed. This held in the tests, but it is not a guarantee.
- Hebrew read on your device: numbers can lose digits (30 read as 0) and parts of lines can be lost (#125). Some single Latin letters are still read wrong. Check against the page.
- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: press "Turn" before you recognize it.
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio on your device: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio on your device: noise or music without speech can give made-up words (#93).
- Audio on your device: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself, or use online speech recognition.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use an online reader for these, or compare the text with the picture and correct it. The app does not offer the online reader for every poor reading (not for Russian cursive).
- The "This text looks wrong" card does not mention handwriting.
- Translation on your device: a handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation on your device can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds (online: about 3 seconds).
- Translation on your device makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- Translation on your device: a page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept.
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.11.0 (the app in English, Russian and Hebrew)

The app itself now speaks three languages. How well it reads, listens and translates did not change. This is the first version that is not marked as a pre-release.

- **Choose the language of the app** in Settings, "General", "App language": English, Русский or עברית. It changes at once, without a restart, keeps your picture, text and translation, and is remembered. The app starts in English, also after the update.
- **Everything the app says is translated:** buttons, menus, progress, errors, the notes on models and prices, and the questions before something is sent to an online service.
- **In Hebrew the screen goes from right to left,** on the computer and on the phone. The picture, the audio player and the API keys keep their direction, and a text you read or translate follows its own language, as before.
- **The language of the app has nothing to do with the languages of your texts:** all eight can be read in each of the three.
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`. Playing audio needs the ALSA library (`libasound2`), which desktop systems usually have.
- Android: APK, signed with the project's own key; it installs over 0.10.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- The language of the app: what the system draws (the inside of a file dialog, the camera question and the photo picker of Android) stays in the system's language, and the details of an error can be in English. The app does not take over the system's language by itself. The README is in English only.
- The text, your changes and the translation are not kept after you close the app: save them.
- Android, when the system closes the app in the background: the image or audio has to be chosen again, and undo steps and a running step are lost. A very long text (above 256 KB compressed) is not kept. Tried on one phone only.
- One file at a time. A picture dragged out of a browser may not open: save it first.
- The places of the dividers are not kept after the app closes.
- Linux: in WSL the window is sometimes black after the start; maximize it (#168). Not checked on a native Linux desktop.
- Linux: the window shows a generic icon in its corner (#30).
- Audio on Windows and Linux: WAV and MP3 only, and no MP3 below 32 kHz.
- Online reading: for a picture with no text but some texture, Claude can answer with a sentence ("I can't read any text in this image ..."), which is shown as the text and translated (#154). OpenAI and Gemini say "No text was found". A dark photo with more in it than plain noise is still sent, and a model may make up text for it.
- Online speech: Gemini refused a one-hour file with a free key (cause unknown; OpenAI took 2 minutes). The services were not measured on a conversation, several speakers, music with speech or a poor microphone, and OpenAI read one noisy Hebrew recording wrong.
- Online speech with Gemini: the service is sometimes too busy to answer, and once left out part of a recording in our test. A free key allows 300 requests a day.
- Nothing online was measured on a phone. Prices are list prices counted from the tokens used, not from a bill.
- A page with short lines (such as opening hours) can lose its lines in translation, with every model.
- Online reading with Haiku: handwritten Hebrew is read badly, and about 4 in 10 of its Hebrew words were not on the page. The note in Settings says so.
- Online reading with Sonnet: weaker than Opus on handwritten Hebrew and on corrections. Printed pages were not measured with Sonnet or Haiku.
- Online translation with Sonnet or Opus is slower and costs much more than with Haiku, with little gain; a long text can take half a minute.
- Online translation needs the network and your own API key. A translation you cancel may still finish on the server and be billed.
- Online translation: an instruction written in the text is translated, not obeyed. This held in the tests, but it is not a guarantee.
- Hebrew read on your device: numbers can lose digits (30 read as 0) and parts of lines can be lost (#125). Some single Latin letters are still read wrong. Check against the page.
- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: press "Turn" before you recognize it.
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio on your device: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio on your device: noise or music without speech can give made-up words (#93).
- Audio on your device: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself, or use online speech recognition.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use an online reader for these, or compare the text with the picture and correct it. The app does not offer the online reader for every poor reading (not for Russian cursive).
- The "This text looks wrong" card does not mention handwriting.
- Translation on your device: a handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation on your device can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds (online: about 3 seconds).
- Translation on your device makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- Translation on your device: a page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept.
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.10.0 (the new screen on the phone)

The phone now works like the computer since 0.9.0: the source, the text and the translation are tabs of one screen. How well the app reads, listens and translates did not change, and neither did the screen on Windows and Linux.

- **Three tabs on the phone:** "Source", "Text" and "Translation" take the place of the Home and Result screens. Recognizing or translating opens the tab it fills, which shows a progress circle while it works. The buttons of the open tab stay at the bottom.
- **The languages are on one line** at the top, which also says what leaves the phone. Tap it for the options.
- **The file is above the text.** The picture or a small audio player stays in view while you check and correct the text, also with the keyboard open; on a phone on its side it is left of the text. You can listen while you read.
- **Typing:** while the keyboard is open, "Done" and "Translate" are above the text.
- **A taken photo can be zoomed and dragged** before "Use photo", to check that small writing is sharp.
- **Your text is kept when Android closes the app in the background,** with your changes, the translation and the languages. The picture or audio is not: the app names the file to choose again.
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`. Playing audio needs the ALSA library (`libasound2`), which desktop systems usually have.
- Android: APK, signed with the project's own key; it installs over 0.9.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- The text, your changes and the translation are not kept after you close the app: save them.
- Android, when the system closes the app in the background: the image or audio has to be chosen again, and undo steps and a running step are lost. A very long text (above 256 KB compressed) is not kept. Tried on one phone only.
- One file at a time. A picture dragged out of a browser may not open: save it first.
- The places of the dividers are not kept after the app closes.
- Linux: in WSL the window is sometimes black after the start; maximize it (#168). Not checked on a native Linux desktop.
- Linux: the window shows a generic icon in its corner (#30).
- Audio on Windows and Linux: WAV and MP3 only, and no MP3 below 32 kHz.
- Online reading: for a picture with no text but some texture, Claude can answer with a sentence ("I can't read any text in this image ..."), which is shown as the text and translated (#154). OpenAI and Gemini say "No text was found". A dark photo with more in it than plain noise is still sent, and a model may make up text for it.
- Online speech: Gemini refused a one-hour file with a free key (cause unknown; OpenAI took 2 minutes). The services were not measured on a conversation, several speakers, music with speech or a poor microphone, and OpenAI read one noisy Hebrew recording wrong.
- Online speech with Gemini: the service is sometimes too busy to answer, and once left out part of a recording in our test. A free key allows 300 requests a day.
- Nothing online was measured on a phone. Prices are list prices counted from the tokens used, not from a bill.
- A page with short lines (such as opening hours) can lose its lines in translation, with every model.
- Online reading with Haiku: handwritten Hebrew is read badly, and about 4 in 10 of its Hebrew words were not on the page. The note in Settings says so.
- Online reading with Sonnet: weaker than Opus on handwritten Hebrew and on corrections. Printed pages were not measured with Sonnet or Haiku.
- Online translation with Sonnet or Opus is slower and costs much more than with Haiku, with little gain; a long text can take half a minute.
- Online translation needs the network and your own API key. A translation you cancel may still finish on the server and be billed.
- Online translation: an instruction written in the text is translated, not obeyed. This held in the tests, but it is not a guarantee.
- Hebrew read on your device: numbers can lose digits (30 read as 0) and parts of lines can be lost (#125). Some single Latin letters are still read wrong. Check against the page.
- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: press "Turn" before you recognize it.
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio on your device: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio on your device: noise or music without speech can give made-up words (#93).
- Audio on your device: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself, or use online speech recognition.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use an online reader for these, or compare the text with the picture and correct it. The app does not offer the online reader for every poor reading (not for Russian cursive).
- The "This text looks wrong" card does not mention handwriting.
- Translation on your device: a handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation on your device can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds (online: about 3 seconds).
- Translation on your device makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- Translation on your device: a page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept.
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.9.0 (one screen on the computer, correcting the text)

On Windows and Linux the source, the text and the translation are now on one screen, and on every system you can correct the text, translate it again and write a text of your own. How well the app reads, listens and translates did not change. The phone keeps its two screens for now; its new layout is planned for 0.10.0.

- **One screen on the computer.** On the left the picture or the audio player with the options below it, on the right the text and below it the translation; the dividers can be dragged. A menu bar repeats what the screen offers, and F1 lists the keys, which also work with a Russian or Hebrew keyboard layout. Drop an image or an audio file anywhere on the window to open it. The window opens as you left it.
- **Recognize, translate, or both.** Each step has its own button. **Changed on the phone:** "Recognize text" no longer translates by itself when a target language is chosen; use "Recognize + translate" for both.
- **Correct the text and translate it again.** What you copy, save and translate is the text with your changes. After a change the old translation stays, marked "Outdated", until you translate again. "Undo all edits" and "Clear" can be undone, and the app asks before a newly recognized text replaces your changes. "Show page lines" shows the line breaks of the page.
- **Translate a text of your own:** type or paste it, on the phone with "Type or paste text".
- **The picture is shown in the app.** Zoom and drag it to compare it with the text. "Turn" puts a page that lies on its side upright, also for the reading.
- **Audio can be played in the app,** with a slider and jumps of 10 seconds, to check the text against it.
- **On the phone** "Back to the text of …" on the Home screen leads back to your text and its translation, also after you chose another file.
- **Settings are in pages:** General, Reading, Speech, Translation, API keys and About.
- **One consent for each online service.** The app asks once for Claude, OpenAI or Gemini, and the answer covers everything that service can get in the app: images, audio and text, also text you type or paste. A service still gets something only in a step for which you chose it. **You are asked again after the update,** because your earlier answers were given to narrower questions. "Withdraw" in Settings, "API keys", takes it back.
- Fixed: on Windows and Linux the app no longer writes a copy of a picture into the temp folder of the system while it reads it (#69).
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`. Playing audio needs the ALSA library (`libasound2`), which desktop systems usually have.
- Android: APK, signed with the project's own key; it installs over 0.8.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- The text, your changes and the translation are not kept after the app closes: save them. On Android they are also lost when the system closes the app in the background.
- On the phone the audio pauses when you leave the Home screen, so you cannot listen while you look at the text.
- One file at a time. A picture dragged out of a browser may not open: save it first.
- The places of the dividers are not kept after the app closes.
- Linux: in WSL the window is sometimes black after the start; maximize it (#168). Not checked on a native Linux desktop.
- Linux: the window shows a generic icon in its corner (#30).
- Audio on Windows and Linux: WAV and MP3 only, and no MP3 below 32 kHz.
- Online reading: for a picture with no text but some texture, Claude can answer with a sentence ("I can't read any text in this image ..."), which is shown as the text and translated (#154). OpenAI and Gemini say "No text was found". A dark photo with more in it than plain noise is still sent, and a model may make up text for it.
- Online speech: Gemini refused a one-hour file with a free key (cause unknown; OpenAI took 2 minutes). The services were not measured on a conversation, several speakers, music with speech or a poor microphone, and OpenAI read one noisy Hebrew recording wrong.
- Online speech with Gemini: the service is sometimes too busy to answer, and once left out part of a recording in our test. A free key allows 300 requests a day.
- Nothing online was measured on a phone. Prices are list prices counted from the tokens used, not from a bill.
- A page with short lines (such as opening hours) can lose its lines in translation, with every model.
- Online reading with Haiku: handwritten Hebrew is read badly, and about 4 in 10 of its Hebrew words were not on the page. The note in Settings says so.
- Online reading with Sonnet: weaker than Opus on handwritten Hebrew and on corrections. Printed pages were not measured with Sonnet or Haiku.
- Online translation with Sonnet or Opus is slower and costs much more than with Haiku, with little gain; a long text can take half a minute.
- Online translation needs the network and your own API key. A translation you cancel may still finish on the server and be billed.
- Online translation: an instruction written in the text is translated, not obeyed. This held in the tests, but it is not a guarantee.
- Hebrew read on your device: numbers can lose digits (30 read as 0) and parts of lines can be lost (#125). Some single Latin letters are still read wrong. Check against the page.
- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: press "Turn" before you recognize it.
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio on your device: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio on your device: noise or music without speech can give made-up words (#93).
- Audio on your device: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself, or use online speech recognition.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use an online reader for these, or compare the text with the picture and correct it. The app does not offer the online reader for every poor reading (not for Russian cursive).
- The "This text looks wrong" card does not mention handwriting.
- Translation on your device: a handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation on your device can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds (online: about 3 seconds).
- Translation on your device makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- Translation on your device: a page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept.
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.8.0 (online speech recognition, OpenAI and Gemini)

Two new online options, both off by default and both with your own API key: audio can be written down by OpenAI or Gemini, and images can be read and text translated by OpenAI or Gemini instead of Claude. Nothing changes unless you choose it; the models on your device stay the default.

- **Online speech recognition** (OpenAI `gpt-transcribe` or Gemini `gemini-transcribe-1`). In Settings, "Speech recognition", choose one and enter its key. Far better than the models on your device, above all in Hebrew: on 20 recordings of public read speech, 18 % of words wrong with either service against 53 to 68 % on the device; Russian 1 to 2 % against 12 to 29 %. Before the first audio is sent to a service the app asks for your consent, once per service. The audio is sent in pieces of at most 60 seconds; if a piece fails you get a message and no text, never a text with a part missing, and it is not redone on your device. Price about 0.27 US dollars (OpenAI) and 0.19 (Gemini, or free with limits) per hour of audio, list prices of December 2026.
- **The text of audio can be translated online**, after a consent of its own, apart from the one for text from images. Only the text goes to the translator, never the audio. If you say no, nothing is sent and the text is not translated (it is not translated on your device instead). This replaces 0.6.0 and 0.7.0, where the text of audio was always translated on your device; you are asked again before it is first sent, even if you agreed to online translation of image text.
- **OpenAI and Gemini read images and translate text.** In Settings, "Reading" and "Translation" each offer them next to Claude, with a key for each service; the two choices are separate, so one service can read and another translate. One model per service and step (OpenAI `gpt-6.2-sol` to read and `gpt-6.1-terra` to translate; Gemini `gemini-4-hydrogen` for both). Both readers take "Correct the writer's mistakes". On 16 handwritten pages: 0.0 to 0.6 % of characters wrong in English, Russian and Hebrew with both services (Claude Opus: 1.2 to 2.6 % in Hebrew). On 30 test sentences the translators scored about the same as Claude (chrF 85.7 OpenAI, 85.0 Gemini, 85.7 to 88.5 Claude); the reference translations were written by Claude, so read it as "the three are close". The README has the tables, the prices and the conditions.
- **Gemini has conditions**, which the app repeats where you choose it: professional or business use only and 18 or older; with a free key Google may use what you send and people may review it (in the EEA, Switzerland and the UK use a paid key); the app cannot tell which kind of key you have.
- **The Result screen and Home name where each step went** ("Written down online by OpenAI: the audio was sent there."), as they do for Claude.
- **A picture of nearly one colour is no longer sent** to any online reader: you get "No text was found in the image". A solid black image made the OpenAI model invent text in every try.
- Fixed: a long line of text is cut at sentence ends before it goes to the online translator.
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key; it installs over 0.7.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Online reading: for a picture with no text but some texture, Claude can answer with a sentence ("I can't read any text in this image ..."), which is shown as the text and translated (#154). OpenAI and Gemini say "No text was found". A dark photo with more in it than plain noise is still sent, and a model may make up text for it.
- Online speech: Gemini refused a one-hour file with a free key (cause unknown; OpenAI took 2 minutes). The services were not measured on a conversation, several speakers, music with speech or a poor microphone, and OpenAI read one noisy Hebrew recording wrong.
- Online speech with Gemini: the service is sometimes too busy to answer, and once left out part of a recording in our test. A free key allows 300 requests a day.
- Nothing online was measured on a phone. Prices are list prices counted from the tokens used, not from a bill.
- A page with short lines (such as opening hours) can lose its lines in translation, with every model.
- Online reading with Haiku: handwritten Hebrew is read badly, and about 4 in 10 of its Hebrew words were not on the page. The note in Settings says so.
- Online reading with Sonnet: weaker than Opus on handwritten Hebrew and on corrections. Printed pages were not measured with Sonnet or Haiku.
- Online translation with Sonnet or Opus is slower and costs much more than with Haiku, with little gain; a long text can take half a minute.
- Online translation needs the network and your own API key. A translation you cancel may still finish on the server and be billed.
- Online translation: an instruction written in the text is translated, not obeyed. This held in the tests, but it is not a guarantee.
- Hebrew read on your device: numbers can lose digits (30 read as 0) and parts of lines can be lost (#125). Some single Latin letters are still read wrong. Check against the page.
- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: check the photo before "Use photo".
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio on your device: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio on your device: noise or music without speech can give made-up words (#93).
- Audio on your device: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself, or use online speech recognition.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use an online reader for these, or check against "Original". The app does not offer it for every poor reading (not for Russian cursive).
- The "This text looks wrong" card does not mention handwriting.
- Translation on your device: a handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation on your device can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds (online: about 3 seconds).
- Translation on your device makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- Translation on your device: a page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept; the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.7.0 (choice of the Claude model)

You can now choose which Claude model reads your images online and, separately, which one translates your text online. Nothing changes unless you choose: reading stays with Opus 5.5 and translating with Haiku 5.5, and both stay off until you turn them on.

- **Model for reading and model for translating.** In Settings, "Model that reads" under "Reading" and "Model that translates" under "Translation" offer Haiku 5.5, Sonnet 5.5 and Opus 5.5, each with a short note. The two choices are separate and are kept. Changing the model does not ask for your consent again, because what you send goes to the same company with the same key.
- **The Result screen names the model that did each step**, the one that answered, not only the one you chose.
- **Measured on handwriting** (16 photographed pages, characters read wrongly): Opus 0.0 % English, up to 0.2 % Russian, 1.2 to 2.6 % Hebrew; Sonnet 0.1 to 0.5 %, 0.2 to 0.4 %, 5.2 to 5.6 %; Haiku 0.1 %, 2.7 %, **25.1 %**. Do not use Haiku for handwritten Hebrew. Sonnet corrects fewer of a writer's mistakes than Opus (3 of 6 against 6).
- **Measured on translation** (30 test sentences): Opus was no better than Sonnet, and both were a few points ahead of Haiku in some directions (English to German 93 to 98 against 93, English to Japanese 71 to 77 against 66); into English the three were about the same. The reference translations were written by Claude, so read it as a rough guide.
- **Cost.** A token costs 20 times (Sonnet) and 40 times (Opus) what it does with Haiku. A page of handwriting costs about 1.1 US cents to read with Opus, 0.5 with Sonnet and 0.05 with Haiku; 1,500 words into Hebrew cost 5.8 cents with Sonnet and 11.4 with Opus (28 and 37 seconds), against about 0.3 cents with Haiku. These are list prices of 2026-12-11, counted from the tokens used. The README has the tables.
- **Another Claude model may answer.** If Anthropic declines a request to Opus or Sonnet, another Claude model may answer it, and the Result screen then names that one. Haiku has no such fallback, so its request fails with a message. The data-use text of online translation says so.
- Fixed: the online reader's correction mark written without spaces is accepted.
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key; it installs over 0.6.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Online reading with Haiku: handwritten Hebrew is read badly, and about 4 in 10 of its Hebrew words were not on the page. The note in Settings says so.
- Online reading with Sonnet: weaker than Opus on handwritten Hebrew and on corrections. Printed pages were not measured with Sonnet or Haiku.
- Online translation with Sonnet or Opus is slower and costs much more than with Haiku, with little gain; a long text can take half a minute.
- The paid tests that call the real API have not been run with the final requests; the hand test of 2026-12-11 made real calls with all three models through them.
- Online translation needs the network and your own API key. A translation you cancel may still finish on the server and be billed.
- Online translation: an instruction written in the text is translated, not obeyed. This held in the tests, but it is not a guarantee.
- Hebrew read on your device: numbers can lose digits (30 read as 0) and parts of lines can be lost (#125). Some single Latin letters are still read wrong. Check against the page.
- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: check the photo before "Use photo".
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio: noise or music without speech can give made-up words (#93).
- Audio: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use the online reader for these, or check against "Original". The app does not offer it for every poor reading (not for Russian cursive).
- The "This text looks wrong" card does not mention handwriting.
- Translation on your device: a handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation on your device can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds (online: about 3 seconds).
- Translation on your device makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- Translation on your device: a page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept; the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.6.0 (online translation)

Translation can now be done online by Claude, if you want it: better text, every pair of the eight languages, nothing to download. It is off by default, and translation on your device works as before.

- **Online translation** (off by default). Turn it on in Settings, "Translation", "Online translation: Claude (Anthropic)". It uses your own API key, the same one as for the online reader, and Anthropic bills your account. The app asks for your consent before the first text is sent, apart from the consent for images. While it is chosen, Home and Settings say that the text leaves your device, and the Result screen says which step went where (#114).
- **Every language into every other** of the eight, also those the device cannot do (into Japanese, English into Hebrew) and Hebrew into Russian in one step. No models are downloaded for it.
- **Quality, time and cost.** On 30 test sentences it scored higher than the on-device models in all 16 pairs the device can do (for example English to German 93 against 82 on the chrF scale, Russian to English 89 against 73). The reference translations were written by Claude, which favours Claude: read it as "clearly better, not perfect". A page of 300 words took 1 to 5 seconds from a computer and costs about 0.05 US cents at the list prices of 2026-12-09.
- **Your audio, and the text read from it, are never sent.** That text is translated on your device even while online translation is chosen.
- **No fallback.** A failed online translation is reported, not redone on your device, and a text with a part missing is never shown.
- Fixed: Latin letters and words inside printed Hebrew came out as other symbols when read on your device. Most are read right now. The app asks you to download the Hebrew model again (about 5 MB).
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key; it installs over 0.5.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Online translation needs the network and your own API key. A translation you cancel may still finish on the server and be billed.
- Online translation: an instruction written in the text is translated, not obeyed. This held in the tests, but it is not a guarantee.
- Hebrew read on your device: numbers can lose digits (30 read as 0) and parts of lines can be lost (#125). Some single Latin letters are still read wrong. Check against the page.
- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: check the photo before "Use photo".
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio: noise or music without speech can give made-up words (#93).
- Audio: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use the online reader for these, or check against "Original". The app does not offer it for every poor reading (not for Russian cursive).
- The "This text looks wrong" card does not mention handwriting.
- Translation on your device: a handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation on your device can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds (online: about 3 seconds).
- Translation on your device makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- Translation on your device: a page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept; the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.5.0 (camera)

The Android app can now photograph the text for you: take a photo, get what is written, and translate it if you want.

- **Camera on Android.** "Take photo" on the Home screen opens the camera inside the app: tap to focus, pinch to zoom, use "Light" in a dim room, then "Use photo" or "Retake". A used photo is read like a chosen picture, with the same languages, translation, online reader, copy and save. If the app doubts what it read, it offers "Retake photo". It asks for the camera the first time you use it, not before, does not save the photo and does not add it to your gallery. Windows and Linux do not use a webcam.
- **What to expect from a photo**, measured on photos of test pages taken with one phone's own camera app: print reads almost as well as a scan (about 0.2 % of characters wrong in plain light), handwriting much worse in poor light. The README has the figures.
- **Speech models** can be chosen and removed: when both are installed, Settings, "Language models", switches between them, and "Remove" deletes one to free its space (#100).
- Fixed: a Hebrew page tilted by about 10 degrees or more gave no text at all (#108).
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key; it installs over 0.4.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Camera: the photo is turned the way the screen is turned. With the phone held flat over a page and sideways it comes out on its side, and a page on its side is not read well: check the photo before "Use photo".
- Camera: a bright reflection over the text loses some of it, and handwriting needs good light.
- Camera: there is no live reading of the camera picture.
- Audio: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio: noise or music without speech can give made-up words (#93).
- Audio: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open and the screen on. On a real phone the work paused with the screen off, and a phone with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use the online reader for these, or check against "Original". The app does not offer it for every poor reading (not for Russian cursive).
- A handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translation can be slow on a phone: a book page from Hebrew into Russian took about 45 seconds.
- The "This text looks wrong" card does not mention handwriting.
- Machine translation makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- A page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept; the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator and one phone (Redmi Note 11, Android 13).

## 0.4.0 (audio)

The app now takes audio files too: get what is said as text, and translate it if you want. The camera is still to come.

- **Audio to text.** Choose "Audio" on the Home screen and pick a file. Recognition runs on your device and **your audio never leaves it**: there is no online speech service. The same eight languages as for images, detected if you do not choose one. Translation, copy and save work as for an image. Progress is shown and "Cancel" stops it.
- **Formats.** Windows and Linux: WAV, and MP3 at 32, 44.1 or 48 kHz. Android: WAV, MP3, M4A, Ogg and FLAC.
- **Speech models**, downloaded on first use after the app has asked. Windows and Linux offer "Speech (more accurate)" (about 239 MB, up to about 3 GB of memory while it works), Android "Speech (smaller)" (about 74 MB, about 1.2 GB). The other can be downloaded in Settings; when both are installed, the more accurate one is used. The models are Whisper by OpenAI (see Credits).
- **Quality** with the more accurate model, as the share of words read wrongly on the test clips: English 5 % and Russian 4 % (recordings of one person), Hebrew 35 % (**poor**). German, French, Spanish, Chinese and Japanese were measured on AI-voiced clips only (0 to 11 %), so they count as experimental. The smaller model is clearly worse: English 11 %, Russian 22 %, Hebrew 62 %. The README has the table.
- **A page that looks wrong** now offers one reading with the online reader, "Read with Claude (Anthropic)", without changing your settings. It asks for the same consent and your own API key as before.
- With auto-detect, a page that looks wrong because reading models are missing offers to install them and read it again (#51).
- Fixed: the dashes of a list are no longer missed (#54), and a line that ends with a comma or a semicolon is translated together with the next one.
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key; it installs over 0.3.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Audio: **sentences can be missing** without any sign in the text, mainly with the smaller model. Use the more accurate one where every sentence matters.
- Audio: noise or music without speech can give made-up words (#93).
- Audio: auto-detect often fails for Hebrew; your Hebrew may come out as nonsense in another language. Choose "Hebrew" yourself.
- Audio: where Japanese or Chinese text has a long stretch without a full stop, its translation can drop parts of it.
- Audio: files only (no recording from a microphone), no timestamps; the text appears only at the end.
- Audio: a cut-off WAV or MP3 file gives the text of the part that is there, without a warning.
- Audio on Android: keep the app open if you can. A phone may stop the work in the background, and one with little free memory may close the app, above all with the more accurate model.
- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use the online reader for these, or check against "Original". The app does not offer it for every poor reading (not for Russian cursive).
- A handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translating a badly read Hebrew page can take 30 to 46 seconds on the Android emulator.
- The "This text looks wrong" card does not mention handwriting.
- Machine translation makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- A page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Columns of tables are not restored.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept; the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator only, not on a real device.

## 0.3.0 (handwriting)

The app now reads handwriting too, on your device and, if you choose, online. Audio and the camera are still to come.

- New reading models (PP-OCRv6) for English, German, French, Spanish, Chinese and Japanese, and a better order of lines on a page that is photographed at a slant. After an update the app asks to download the new models (about 31 MB for the six languages, 18 MB for Russian) and removes the old ones.
- **Handwriting on your device** is good in English (2.8 % of characters wrong on the test pages), experimental in Russian (19.7 %), German, French, Spanish, Chinese and Japanese, and poor in Hebrew (64.1 %). The five languages after Russian were measured on pages drawn by an AI model only, so they count as experimental. Fifteen of the sixteen photographed pages are by one writer: your handwriting can do much worse. Settings says the same under "Reading", and the README has the table. Auto-detect now finds handwritten Russian; handwritten Hebrew is not detected, choose "Hebrew" yourself.
- **Online reader** (off by default). Settings, "Reading", "Online: Claude (Anthropic)", with your own API key; each page costs you about 1.1 US cents. Before the first upload the app asks for your consent, and the Home screen says while it is on that the image leaves the device. On the test pages it read English and Russian without a mistake and Hebrew with 1.2 % wrong. Only the picture (upright, at most 2048 pixels, no metadata) and your key are sent; translation stays on your device. The key is encrypted on Android; on Windows and Linux it is kept in a file readable by your user account only. "Remove key" asks first.
- **Correct the writer's mistakes** (online reader only, off by default): one reading returns the text as written and corrected, and the Result screen switches between "As written" and "Corrected". Translation, copy and save use the one you see. A correction can be wrong, so check what matters.
- A sentence in capitals is translated as if it were in normal letters, because the translation models handled capitals badly (a Russian page in capitals came out as nonsense); its translation comes out in normal letters.
- Photos from a camera or phone are read upright on the desktop too (the EXIF turn is applied; Android already did this).
- Fixed: on the desktop, selecting Hebrew text with the mouse copied other letters than the selected ones.
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key; it installs over 0.2.0.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Handwriting read on your device: Russian cursive is read with many mistakes, and handwritten Hebrew is mostly nonsense; mistakes carry into the translation. Use the online reader for these, or check against "Original".
- A handwritten sentence over two lines can be translated in two halves and lose its sense.
- Translating a badly read Hebrew page can take 30 to 46 seconds on the Android emulator.
- The "This text looks wrong" card does not mention handwriting.
- Machine translation makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents). Translation into Hebrew can lose text, such as a phone number.
- A page in two languages is translated as if it were in one; crop the image to one language if that matters.
- The reader can miss the dashes of a list; the translation may then join items into one paragraph (#54). Columns of tables are not restored.
- Auto-detect finds Russian, Chinese, Japanese or Hebrew only after the reading model for it is installed (#51). Choose the language yourself and the app offers the download.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept; the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator only, not on a real device.

## 0.2.0 (translation)

The app now translates what it reads: give it an image and choose a language, get the text in that language. Handwriting, audio and the camera are still to come.

- Translates into English, German, French, Spanish, Russian, Chinese or Hebrew, from any of the eight reading languages. Japanese is a source only: no usable model translates into it. Choose "Translate into" on the Home screen, or translate from the Result screen afterwards; a default target can be set in Settings.
- Switch between the translation and the original; copy and save use the text you see.
- A pair without a model of its own is translated through English (into Hebrew through Russian), one model after the other. The language picker says so ("via English", "download needed") and marks the weaker directions "experimental".
- The recognized text now has an empty line between blocks, and the translation keeps the lines of the page: a wrapped paragraph comes out as one line, while headings, list items and gaps stay. E-mail addresses and web links (beginning with `http://`, `https://` or `www.`) are kept as they are.
- Everything still runs on your device. Translation models are downloaded once, one per direction (about 115 to 150 MB each; Hebrew to English 370 MB), after the app has asked; each file is checked against its SHA-256. Afterwards translation works offline. The models are OPUS-MT by Helsinki-NLP (see Credits in the README or in Settings).
- Fixed: on Android "Choose image" opens the system file browser, which keeps its folder (#28). After Cancel the progress disappears at once and the screen is free (#29).
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key; it installs over 0.1.0. The `v0.0.1` APK was signed with a debug key: uninstall it before installing this one.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Machine translation makes mistakes; check what matters. It is good between English and German, French, Spanish and Russian, and weaker for Chinese as a target and for everything with Hebrew (not for sensitive documents).
- A page in two languages is translated as if it were in one; crop the image to one language if that matters.
- Translation into Hebrew can lose text, such as a phone number, and write an unrelated word in its place.
- The reader can miss the dashes of a list; the translation may then join items into one paragraph (#54).
- Line breaks are judged from where the lines are, so an unusual layout can come out wrong. Columns of tables are not restored.
- Translating takes noticeably longer than reading, more so over two or three models. On the Android emulator it needed about 700 MB of memory while a model was loaded.
- Auto-detect finds Russian, Chinese, Japanese or Hebrew only after the reading model for it is installed (#51). Choose the language yourself and the app offers the download.
- Printed text only; photos with strong skew or noise may read badly.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the sort order of the open-file dialog is not kept; the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator only, not on a real device.

## 0.1.0 (text from an image)

The first real release: give it an image, get the text in it. Translation, handwriting, audio and the camera are still to come.

- Reads printed text from an image (PNG, JPEG and other common formats) on Windows, Linux and Android. Languages: English, German, French, Spanish, Russian, Chinese, Japanese and Hebrew.
- If you do not choose a language, the app works it out from the image. A card on the Result screen warns when a reading looks wrong, for example when the language models are missing or another language was chosen.
- Copy the text or save it as a `.txt` file. Hebrew is shown right to left.
- Everything runs on your device. The only network use is a one-time download of the language models (about 1 to 22 MB per pack) the first time a language needs one; the app asks first. Afterwards it works offline. No account, no analytics.
- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, signed with the project's own key, so later releases install over this one. The `v0.0.1` APK was signed with a debug key: uninstall it before installing this one.

**Not signed (Windows and Linux).** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Verify downloads with `SHA256SUMS.txt`. Privacy details: see the README.

Known limitations:

- Printed text only; photos with strong skew or noise may read badly, and the layout (spacing, columns) is not kept.
- A wrong language choice is not corrected: the card warns, but the text stays as read.
- Android: the open-file dialog does not remember its folder (#28); the progress indicator stays about half a second after Cancel (#29); the app state is lost when the system kills the background process (only rotation is handled).
- Linux: the window shows a generic icon in its corner (#30).
- Android is tested on an emulator only, not on a real device.

## 0.0.1 (walking skeleton)

Pre-release that only proves the build and release path. It has no OCR yet.

- Windows (x64): zip, unpack and run `GlyphDraft.exe`.
- Linux (x64): tar.gz, unpack and run `bin/GlyphDraft`.
- Android: APK, sideload it.

**Not signed.** Windows SmartScreen shows "Windows protected your PC": choose "More info", then "Run anyway". Android asks to allow installs from this source. Verify downloads with `SHA256SUMS.txt`.

Known limitations: no features yet.
