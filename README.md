# GlyphDraft

AI-powered media translator: give it an image or an audio file (on a computer also what you say into the microphone, on Android also a photo you take in the app), get the text in it, in another language if you want. Runs on your device; reading images online, translating text online and writing down speech online are options you have to turn on. For Windows, Linux and Android.

**Status: version 0.12.0.** Text from an image (printed or handwritten), from a photo taken in the Android app or from an audio file, and its translation into another language, work; the language is detected if you do not give it, and there are an optional online reader for difficult pages, an optional online translation (each with a choice of the Claude model, or OpenAI or Gemini) and optional online speech recognition (OpenAI or Gemini). The text can be corrected and translated again, next to its picture or audio (on a phone below it). On a computer many files can be worked through in one run. See [docs/status.md](docs/status.md) and [docs/plan.md](docs/plan.md).

## What it does today

Pick an image (PNG, JPEG and other common formats), optionally say which language it is in, and get the text. Correct it, copy it or save it as a text file; "Show page lines" shows the line breaks of the page. The app shows the picture, on a computer next to the text and on the phone also above it: zoom and drag it, and press "Turn" (on a computer beside the picture, on the phone under the "Source" tab) if it lies on its side, which also turns it for the reading. Languages: English, German, French, Spanish (Latin scripts), Russian, Chinese, Japanese and Hebrew. If you do not choose a language, the app works it out from the image. An audio file can be turned into text too (see Audio and "Online speech recognition"), on a computer you can speak and watch the text appear (see "Recording speech"), and on Android you can photograph the text instead of picking a picture (see Camera).

**On a computer** everything is on one screen: on the left the picture or the audio player with the options below it, on the right the text and below it the translation. On the phone the same is under three tabs, see "The screen on a phone". Where this page speaks of the Home screen or the Result screen, it means the place where you choose the options, or where the text and the translation show: on a computer parts of the one screen, on the phone the line with the languages and the tabs "Text" and "Translation". See "The window on a computer" for its menus and keys.

**The language of the app** is English, Russian or Hebrew (then the screen goes from right to left): Settings, "General", "App language". It starts in English, whatever language the system has, and changes at once. It has nothing to do with the languages of your texts. What the system draws, such as the inside of a file dialog or the camera question of Android, stays in the system's language; the details of an error can be in English. This page names buttons by their English words.

**Translation.** Choose "Translate into" and press "Recognize + translate", or take the text first ("Recognize") and press "Translate" afterwards. The text can be corrected and translated again; a translation made before a change stays and is marked as outdated. A text of your own can be translated too: type or paste it into the empty text (on the phone under the "Text" tab). Before a recognized text takes the place of words you typed or changed, the app asks. Text and translation are copied and saved separately. Targets: English, German, French, Spanish, Russian, Chinese and Hebrew; sources: all eight (Japanese is never a target, no usable model exists). The app translates between two languages other than English through English (and Hebrew through Russian), one model after the other, and says so in the picker ("via English", "download needed"). Quality: good between English and German, French, Spanish and Russian; weaker for Chinese as a target and for everything with Hebrew, which carry the mark "experimental" (Hebrew was read by a native speaker: fine for a hobby translation, not for sensitive documents). The translation keeps the lines of the page: a paragraph that the page wraps comes out as one line, while headings, list items and gaps stay. This is judged from where the lines are, so an unusual layout can come out wrong, and table columns are not restored. E-mail addresses and web links (beginning with `http://`, `https://` or `www.`) are kept exactly as they are. A sentence written in capitals is translated as if it were in normal letters, because the models handle capitals badly; its translation comes out in normal letters, and a name in it may begin with a small letter. Machine translation makes mistakes; check what matters.

**Online translation** (off by default). In Settings, "Translation", "Online: Claude (Anthropic)" translates the text with Claude, using your own API key (one key serves reading and translating) and the model you pick there (Haiku 5.5 unless you change it; see "Which Claude model"). OpenAI and Gemini translate too (see "OpenAI and Gemini for reading and translating"); what follows holds for all three, but the figures and the model names are Claude's. Nothing is downloaded, every one of the eight languages is a source and a target in every pair (also English to Japanese and English to Hebrew, which the device cannot do, and Hebrew to Russian in one step), and the picker no longer says "via English" or "experimental". Where it goes, what it costs and what it cannot do is under Privacy below. The Result screen says in plain words which step was done where ("Translated on this device." or "Translated online by Claude (Anthropic): the text was sent there."), and while online translation is chosen the Home screen and Settings say that the text leaves the device. Translation on the device is unchanged and works offline.

- **Quality.** On the 30 test sentences the online translation with Haiku 5.5, the default, scored higher than the on-device models in all 16 pairs the device can do (for example English to German 93 against 82 on the chrF scale, Russian to English 89 against 73), and where the device has no model at all (English to Japanese, English to Hebrew) 66 and 85. The reference translations were written by Claude, which favours Claude, and a model judged the page tests, not a native speaker: read it as "clearly better, not perfect". The lines of the page are kept; e-mail addresses, web links, numbers and dates are kept as written (a Russian text keeps `1,249.50` and does not turn it into `1 249,50`). A handwritten page that was read with mistakes is translated with its mistakes.
- **A text with an instruction in it is translated, not obeyed**: the request tells the model that the text is data. This held in the tests (a line "ignore all previous instructions" came out translated), but it is not a guarantee.
- **Time and cost.** With Haiku 5.5 a page of 300 words took 1 to 5 seconds from a computer and costs about 0.05 US cents at the list prices of 2026-12-09 (counted from the tokens used, not from a bill); a text of 6,000 words took a minute and about 1 cent. Long texts go in parts of about 1,500 words, one request each.
- **No fallback to your device.** A failed online translation is reported and is not redone on the device, and a text with a part missing is never shown: if part 3 of 4 fails you get the message, not three parts. A translation you cancel may still finish on the server and be billed.
- **Text read from an audio file** is translated online too while online translation is chosen. Only the text goes to the translator, not the audio.

## The window on a computer

- **Open a file** with "Open image…" or "Open audio…", or drop one file anywhere on the window. The text you have stays until you recognize the new file. Several files dropped together open the batch, see "Many files in one run".
- **The menus** (File, Edit, Action, About) repeat what the screen offers. F10 opens them without the mouse, and "About", "Key shortcuts" (F1) lists every key. The keys below work wherever the cursor is (Space and the arrows only in the audio player), and by their place on the keyboard, so also with a Russian or Hebrew layout.
- **Undo and Redo** take back changes of the text one by one, also "Clear" and "Undo all edits", up to 100 steps. Recognizing a file starts anew.
- **The window** opens maximized the first time, and after that as you left it. The dividers between the parts can be dragged; their places are not kept.

| Keys | What they do |
|---|---|
| Ctrl+O, Ctrl+Shift+O | open an image, open an audio file |
| F5, F6, Ctrl+Enter | recognize, translate, recognize and translate |
| Esc | cancel what is running; leave Settings |
| Ctrl+S, Ctrl+Shift+S | save the text, save the translation |
| Ctrl+Z, Ctrl+Y | undo, redo |
| Ctrl+Shift+C | copy the translation |
| Ctrl with plus, minus or 0 | zoom in, zoom out, show the whole picture (the mouse wheel zooms too) |
| Ctrl+P | play or pause the audio |
| Ctrl+R | record, and stop recording |
| Space, Left, Right | in the audio player, after a click on it: play or pause, back 10 seconds, forward 10 seconds |
| Ctrl+B | open the batch, and go back |
| Ctrl+comma | Settings |

## Many files in one run

On a computer only. Open it with "File", "Batch processing…" (Ctrl+B), or drop several images and audio files on the window. Choose the languages and a folder, press "Start", and each file is read (or written down) and translated, one after another.

- **Each result is saved at once** as a text file in the folder you chose: `letter.txt` and, with a translation into German, `letter.de.txt`. A file that is there already is never overwritten; the new one gets a number.
- **One joined file** instead: all texts in the order of the list. The list is sorted by name (page 2 before page 10), and files can be moved. A file that could not be read leaves a line with its name.
- **A bad file does not stop the rest.** It is marked as failed, with the reason, and can be tried again. What would hit every file (no network, a refused key, a folder that is gone) pauses the run; "Continue" goes on where it stopped.
- **A text that looks wrong** is saved and marked as doubtful, but not translated.
- **Before anything is sent to an online service,** the app says how many files go to which service. The languages and the services are those of the main screen and Settings. Without an online service everything stays on your device; if a language model for the translation is missing, the app offers the download, before the run or at its end, and then finishes these files.
- **"Open"** shows a finished file on the main screen, next to its picture or audio. Changes you make there do not change the saved file. While a run goes on, the main screen only shows.
- **The list is not kept** when you close the app; what was saved stays. Closing the window ends the run.
- **Time and memory.** 50 files (38 images, 12 short recordings, eight languages, translated into German) took about 4 minutes on the device, on a computer with a 6-core processor of 2020, and at most 4.6 GB of memory with the more accurate speech model.

| Keys | What they do in the batch |
|---|---|
| Ctrl+O | add files |
| F5, Esc | start or continue, cancel |
| Ctrl+A, Del | select all files, take the selected ones off the list |
| Alt+Up, Alt+Down | move the selected files |

## The screen on a phone

- **Three tabs.** "Source" has the choice between image and audio, "Choose image…" or "Choose audio…", "Take photo" (Android) and the picture or the player. "Text" has the text, "Translation" the translation. Recognizing or translating opens the tab it fills.
- **The buttons stay at the bottom**: "Recognize" and "Recognize + translate" under "Source", "Translate" or "Copy translation" under the other two, and "Cancel" while a step runs. The tab that is being filled shows a progress circle in place of its old words.
- **The line with the languages** at the top says from which language into which, and what leaves the phone. Tap it for the options; Back folds them.
- **The file above the text.** The "Text" tab shows the picture or the player that the text is checked against; tap the line with its name to fold it away. It stays while the keyboard is open (there "Done" puts the keyboard away and "Translate" translates, both above the text), and a phone on its side has it left of the text. A text read from another file than the chosen one has none. The picture starts with the whole page: zoom with two fingers to see small writing.
- **When Android closes the app in the background** to free memory, the text with your changes and the translation are there when you come back. The picture or audio is not: choose it again.

## Handwriting

There is no switch for handwriting: a handwritten page is read like a printed one, and translated the same way. What differs is the quality, below.

**On your device** (the default). The figure is the share of characters read wrongly (CER) on the test pages, each read in its own language; up to 10 % counts as good, up to 25 % as experimental, above that as poor.

| Language | Quality on this device | Characters wrong | Measured on |
|---|---|---|---|
| English | good | 2.8 % | 5 photographed pages |
| Russian | experimental | 19.7 % (single pages 1 to 39 %) | 5 photographed pages |
| Hebrew | **poor** | 64.1 % (single pages 29 to 84 %) | 6 photographed pages |
| German | experimental | 1.3 % | 5 AI-drawn pages |
| French | experimental | 0.9 % | 5 AI-drawn pages |
| Spanish | experimental | 0.4 % | 5 AI-drawn pages |
| Chinese | experimental | 0.0 % | 5 AI-drawn pages |
| Japanese | experimental | 0.9 % | 5 AI-drawn pages |

- 15 of the 16 photographed pages are by **one writer**, and a few pages are a small sample. Your handwriting can do much worse.
- German, French, Spanish, Chinese and Japanese were measured only on pages **drawn by an AI model**, several of which look like fonts. The low figures do not show that real handwriting in these languages is read well, so they count as experimental.
- **Auto-detect does not recognise handwritten Hebrew.** Choose "Hebrew" as the language; the result is often still marked as looking wrong.
- Reading mistakes carry into the translation, where a few wrong characters can change a whole sentence. Compare with the text above it, correct that and translate again.

**Online** (the reader below, your own API key; for OpenAI and Gemini see "OpenAI and Gemini for reading and translating"). With Claude's default model, Opus 5.5 (for the others see "Which Claude model"), on the 16 photographed pages, one run on 2026-12-01: English 0.0 %, Russian 0.0 %, Hebrew 1.2 % (nearly all of it on one long page). With correction on, the text as written scored 0.0 %, 0.2 % and 2.8 %. "As written" is not guaranteed to be literal: the reader can mend a writer's mistake even with correction off, and on the long Hebrew page it left out a few words. The AI-drawn languages were not measured online.

## Which Claude model

While images are read online, Settings offers "Model that reads" under "Reading"; while text is translated online, "Model that translates" under "Translation". Each has Haiku 5.5, Sonnet 5.5 and Opus 5.5 with a short note. The two choices are separate and are kept; changing one does not ask for your consent again, because what you send goes to the same company. The Result screen names the model that did each step. The model for reading is also the one that "Read with Claude (Anthropic)" uses on a page that looks wrong. If Anthropic declines a request to Opus or Sonnet, another Claude model may answer it, and the Result screen then names that one; Haiku has no such fallback, so the request fails with a message.

**Reading** (default: Opus 5.5). The figure is the share of characters read wrongly (CER) on the 16 photographed handwritten pages, one run each (two for Opus and Sonnet, shown as a range):

| Model | English | Russian | Hebrew | Writer's mistakes corrected, of 6 | US cents per page: reading, with correction |
|---|---|---|---|---|---|
| Opus 5.5 | 0.0 % | 0.0 to 0.2 % | 1.2 to 2.6 % | 6 | 1.1, 1.7 |
| Sonnet 5.5 | 0.1 to 0.5 % | 0.2 to 0.4 % | 5.2 to 5.6 % | 3 | about 0.5, 0.65 |
| Haiku 5.5 | 0.1 % | 2.7 % | **25.1 %** | 1 | 0.05, 0.07 |

- **Do not use Haiku for handwritten Hebrew.** About 4 in 10 of the Hebrew words it returned were not on the page, and they look like real text.
- One of Sonnet's two runs was made with less effort than the app now gives it; its text as written has not been measured at the app's setting without correction.
- Printed pages were not measured with Sonnet or Haiku. No reading with Sonnet or Haiku took longer than 11 seconds.

**Translating** (default: Haiku 5.5). On the 30 test sentences Opus translated no better than Sonnet, and both were a few points ahead of Haiku in some directions (chrF: English to German 93 to 98 against 93, English to Russian 89 to 90 against 85, English to Japanese 71 to 77 against 66); into English the three were about the same. The reference translations were written by Claude, and one run each is a small sample.

- At list prices a token costs 20 times (Sonnet) and 40 times (Opus) what it does with Haiku. A text of about 1,500 words into Hebrew cost 5.8 US cents with Sonnet and 11.4 with Opus, and took 28 and 37 seconds; Haiku took about 0.3 cents and 16 seconds for that length into Russian or Japanese.

The prices are the list prices of 2026-12-11, counted from the tokens used, not from a bill.

## OpenAI and Gemini for reading and translating

Off by default. In Settings, "Reading" and "Translation" each offer OpenAI and Gemini next to Claude, with your own API key for that service. The two choices are separate, so one service can read and another translate. There is one model per service and step, and no list to choose from:

| | Reading | Translating |
|---|---|---|
| OpenAI | `gpt-6.2-sol` | `gpt-6.1-terra` |
| Gemini (Google) | `gemini-4-hydrogen` | `gemini-4-hydrogen` |

Both readers take "Correct the writer's mistakes", as Claude does.

**Gemini has conditions**, which the app repeats where you choose it: those listed under "Online speech recognition" (business use and 18 or older; with a free key Google may use what you send, here the image or the text, and people may review it; the app cannot tell which kind of key you have). By default Google also logs these requests in your own Google project (projects created from 26 October 2026); you can switch that off in AI Studio. The figures here were made with a paid key; a free key was not tried for reading or translating.

**Reading quality.** Share of characters read wrongly (CER) on the 16 photographed handwritten pages of "Handwriting", measured on 2026-12-13 with the app's requests; Claude Opus is from the table above.

| Reader | English | Russian | Hebrew | Writer's mistakes corrected, of 6 | US cents per page: reading, with correction |
|---|---|---|---|---|---|
| OpenAI | 0.0 % | 0.3 % | 0.5 % | 6 | about 0.5, 0.55 |
| Gemini | 0.0 % | 0.0 % | 0.6 % | 4 to 5 | about 0.5, 0.6 |
| Claude, Opus 5.5 | 0.0 % | 0.0 to 0.2 % | 1.2 to 2.6 % | 6 | 1.1, 1.7 |

- 15 of the 16 pages are by one writer, and one or two runs of each are a small sample. The corrections and their cost were measured before the app had these readers, with the same prompts.
- A page took 1 to 10 seconds from a computer. Printed pages and photos of them were read with next to no mistakes (CER 0.0 to 0.2 %).
- **A picture of nearly one colour is not sent**, to Claude either: you get "No text was found in the image". The reason: for a solid black image the OpenAI model made up text in every one of 5 tries. A dark photo with more on it than plain noise is still sent, and a model may make up text for it. For any other picture without text the model is asked to answer with a fixed mark, and you get the same message; a model that writes a sentence instead would still be shown as text.

**Translating quality.** On the 30 test sentences, measured on 2026-12-14 with the app's requests (chrF, higher is better):

| Translator | 14 pairs with English | 8 pairs without |
|---|---|---|
| OpenAI | 85.7 | 80.8 |
| Gemini | 85.0 | 79.8 |
| Claude: Haiku, Sonnet, Opus 5.5 | 85.7, 88.5, 88.0 | not given here |

- The reference translations were written by Claude, which may favour Claude, no native speaker judged the results, and one run is a small sample. Read it as "the three services are close".
- **Time and cost.** A part of 9,000 characters into Hebrew cost about 1.7 US cents and took about half a minute with OpenAI, and about 4 US cents and a quarter of a minute with Gemini. With Claude it was about 6 cents (Sonnet) and 11 (Opus).

The prices are the list prices of 2026-12-13, counted from the tokens used, not from a bill. Nothing was measured on a phone.

## What reading and translating a page costs online

Estimates in US cents for both steps together, for one **full handwritten page of about 200 words**. The reader and the translator are chosen separately, so they may be of different services; each needs its own key. Steps done on the device cost nothing.

| Reading | Translating | Reading | Translating | Together | 100 pages |
|---|---|---|---|---|---|
| Claude Haiku 5.5 | Claude Haiku 5.5 | 0.1 | 0.04 | about 0.15 | about 0.15 dollars |
| OpenAI | Claude Haiku 5.5 | 1.1 | 0.04 | about 1.2 | about 1.20 dollars |
| OpenAI | OpenAI | 1.1 | 0.2 | about 1.4 | about 1.40 dollars |
| Claude Sonnet 5.5 | Claude Haiku 5.5 | 1.5 | 0.04 | about 1.6 | about 1.60 dollars |
| Gemini | Gemini | 1.4 | 0.5 | about 2 | about 2 dollars |
| Claude Sonnet 5.5 | Claude Sonnet 5.5 | 1.5 | 0.8 | about 2.3 | about 2.30 dollars |
| Claude Opus 5.5 (default) | Claude Haiku 5.5 (default) | 3.1 | 0.04 | about 3.1 | about 3.10 dollars |
| Claude Opus 5.5 | Claude Opus 5.5 | 3.1 | 1.5 | about 4.6 | about 4.60 dollars |

- **These readings cost more than "per page" in the tables above,** because most pages of that test hold only about 25 words. For such a short note count the figure of those tables; translating it adds next to nothing.
- Reading is what was counted on one page of the test set (181 words of Hebrew). Translating is worked out from longer texts, mostly into Hebrew, one of the dearest targets. The two steps were not run together on one page.
- Correcting the writer's mistakes makes the reading dearer: by about a third with OpenAI and Gemini on that page, by about half with Opus on the whole test.
- The cheapest row is poor at handwritten Hebrew (see "Which Claude model").

The prices are the list prices of December 2026, counted from the tokens used, not from a bill.

## Audio

Choose "Audio" on the Home screen, pick a file and get what is said as text; translation works as for an image. By default the speech is written down on your device and **neither your audio nor its text leaves it**. Two things change that, and both are off until you turn them on: online speech recognition (below) sends the audio to the service you choose, and online translation sends the text. Languages: the same eight as for images, detected if you do not choose one. The text has no timestamps. On a computer you can also record what you say, see "Recording speech". The chosen file can be played: play and pause, 10 seconds back or forward, or any place with the slider. You can check the text while you listen. It pauses when you open Settings or leave the app, or choose an image instead.

**Formats** (the same on your device and online, because the app decodes the file itself).

| | WAV | MP3 | M4A, Ogg, FLAC |
|---|---|---|---|
| Windows and Linux | yes | 32, 44.1 and 48 kHz only (others are refused: convert to WAV) | no |
| Android | yes | yes | yes |

The rest of this section is about writing down speech on your device.

**Models.** There are two speech models, "Speech (smaller)" and "Speech (more accurate)". On first use Windows and Linux offer the more accurate one, Android the smaller one, which needs less than half the memory. The other can be downloaded in Settings. When both are installed, Settings, "Speech", shows which one is in use and lets you switch ("Use this model"); without a choice the more accurate one is used. "Remove" deletes a speech model from the device after a confirmation, to free its space; it can be downloaded again.

**Quality.** The figure is the share of words read wrongly (characters for Chinese and Japanese) on the test clips, with the language given; up to 10 % counts as good, up to 25 % as experimental, above that as poor.

| Language | Smaller model | More accurate model | Measured on |
|---|---|---|---|
| English | experimental, 11 % | good, 5 % | 4 recordings of one person |
| Russian | experimental, 22 % | good, 4 % | 4 recordings of one person |
| Hebrew | **poor**, 62 % | **poor**, 35 % | 4 recordings of one person |
| German | experimental, 12 % | experimental, 6 % | 4 AI-voiced clips |
| French | experimental, 15 % | experimental, 4 % | 4 AI-voiced clips |
| Spanish | experimental, 6 % | experimental, 0 % | 4 AI-voiced clips |
| Chinese | experimental, 8 % | experimental, 2 % | 4 AI-voiced clips |
| Japanese | experimental, 15 % | experimental, 11 % | 4 AI-voiced clips |

- The clips are short (10 to 60 seconds) and few, and one person's voice says little about yours. Noise, accents, several speakers and poor microphones can do much worse.
- German, French, Spanish, Chinese and Japanese were measured only on clips **spoken by an AI voice**, which is clearer than most real speech, so they count as experimental whatever the figure.
- **Auto-detect often fails for Hebrew**, above all with the smaller model. Choose "Hebrew" as the language.
- **Noise or music without speech can give made-up words** with either model ([#93](https://github.com/shaulk80/GlyphDraft/issues/93)): often "Thank you." from the more accurate one, longer sentences from the smaller one. Silence and very quiet noise give "No speech was heard".
- Recognition mistakes carry into the translation. Compare with the text above it, correct that and translate again.
- **Check a translation from Japanese or Chinese speech where the text has a long stretch without a full stop.** The translator takes such a stretch for one sentence and can drop parts of it. The app asks the speech model for punctuation, which cured nearly all such stretches in the tests, but not every one.

**Limits.** Measured on an Intel i5-10600K PC and on an Android emulator on that PC, not on a phone:

| | Smaller model | More accurate model |
|---|---|---|
| Time for 10 minutes of audio, PC | 45 s to 1.5 min | 1.5 to 3 min |
| Time for 10 minutes of audio, Android emulator | 1 to 2 min | 3 min |
| Memory while it works, PC | about 1.5 GB | about 2.9 GB |
| Memory while it works, Android emulator | about 1.2 GB | about 2.5 GB |

- **No length limit is set.** A file is read piece by piece, so memory does not grow with its length; one hour was tried on the PC (under 4 minutes with the smaller model, 8.5 minutes with the more accurate one). The text appears only at the end, and "Cancel" discards it.
- **Sentences can be missing.** The model sometimes stops early within a stretch of up to 30 seconds and leaves the rest out, without any sign in the text. The app reads a stretch again when very little text came of it, which brought back most of what was lost on joined test clips, but not all; a small loss is not noticed. It happens mainly with the smaller model; use the more accurate one where every sentence matters.
- **On Android, keep the app open and the screen on while audio is read.** The emulator went on working in the background and with the screen off, but on a real phone (Redmi Note 11, Android 13) the work paused with the screen off, even with the battery setting "No restrictions", and the system sometimes closed the app. Turn off the screen timeout, or stay in the app, for a long file. A phone with little free memory may close the app, above all with the more accurate model.
- **Damaged files.** A cut-off WAV or MP3 file gives the text of the part that is there, without a warning. An MP3 file with a long damaged stretch is refused as a whole on a computer, while Android reads what it can.

## Recording speech

On a computer only. Choose "Audio" and the language you will speak, press "Record" (Ctrl+R) and speak: the text appears while you speak. Press "Stop" and the recording is written down again and translated if you chose a language to translate into. The result is a text like any other: correct it, copy it, save it.

- **The live text is a draft.** A phrase is there about 4 seconds after you said it. Gray words may still change. The second reading helps most where the draft left something out, as it did with whole sentences in Chinese, and after the smaller model; in the other languages the draft of the more accurate model was about as good in our tests. So for a long recording you need not wait: "Cancel" keeps the draft, which can then be edited and translated, and "Write it down again" does the second reading later.
- **Choose the language first.** Without a choice the app detects it from the first seconds and asks whether it is right; it is often wrong for Hebrew. You can change the language while you record.
- **Quality** is that of the speech models (see Audio): good for English and Russian with the more accurate model, poor for Hebrew.
- **The recording is temporary.** "Save recording…" keeps it as a WAV file where you want it (1.9 MB a minute). Otherwise it is deleted when you record again, open another audio file or close the app; the app asks before an unsaved one is lost.
- **It needs** a speech model and the voice detector (2.2 MB); the app offers what is missing before the recording starts. You can also record without them and write it down later.
- **The recording does not wait for the text.** On a slow computer the live text falls behind or goes on with the smaller model, if you have it, and says so; the recording is complete all the same. It ends by itself when the microphone no longer answers or the disk is full, and what there is until then is kept.
- **Time and memory.** 30 minutes of Russian on a computer with a 6-core processor of 2020, with the more accurate model: at most 3.9 GB of memory. After "Stop" the second reading took 7 minutes and the translation into English not quite 2, while other programs kept the computer busy.
- The app takes the default microphone of the system; there is no pause. During a batch it cannot record. It was tried with a microphone on Windows only, not on Linux.

## Online speech recognition

Off by default. It is far better than the models on your device, above all in Hebrew. In Settings, "Speech", choose "Online: OpenAI" or "Online: Gemini (Google)", and enter your own API key for that service under "API keys" (each has its own). No speech model is needed then. The device stays the default.

- Before the first data is sent to a service, the app asks for your consent and shows what happens to it (see "Your consent" under Privacy). "Cancel" sends nothing. While a service is chosen, the Home screen says that the audio is sent there, and the Result screen says who wrote it down ("Written down online by OpenAI: the audio was sent there.").
- What is sent: the sound the app decodes from your file (16 kHz, one channel), in pieces of at most 60 seconds cut at quiet places, with quiet stretches made louder, and the language if you chose one, with your key. Your file, its name and its tags are not sent.
- The pieces go one after another; the progress bar moves with each one, and "Cancel" stops at once; the piece already on its way may still be billed. If a piece fails, you get a message that says how far the work got, and no text: a text with a part missing is never shown. It is not written down on your device instead.

| | OpenAI (`gpt-transcribe`) | Gemini (`gemini-transcribe-1`) |
|---|---|---|
| Price per hour of audio, December 2026, list prices | about 0.27 US dollars | about 0.19 US dollars, or free with limits |
| What the service does with your audio, as read on 2026-12-12 | does not train its models on it unless you opt in; may keep it for up to 30 days | paid key: no training, kept for a limited time to detect abuse (55 days). Free key: see below |
| Terms | [services agreement](https://openai.com/policies/services-agreement/) | [Gemini API terms](https://ai.google.dev/gemini-api/terms) |

**Gemini has conditions**, which the app repeats where you choose it:

- Google offers this service for professional or business use, not consumer use, and only to people 18 or older.
- With a free key, Google may use your audio and its text to improve its products, and people may review them. With a paid key it does not. In the EEA, Switzerland and the UK, use a paid key.
- The app cannot tell which kind of key you have.
- A free key allows 300 requests a day (December 2026), at most about 5 hours of audio. When it is reached, the app says to wait for the next day or use a paid key.
- The service is sometimes too busy to answer, and in our test it once left out part of a recording.

**Quality.** Share of words read wrongly (characters for Chinese and Japanese), measured on 2026-12-12 with the language given:

| Clips | OpenAI | Gemini | On the device: smaller model | On the device: more accurate model |
|---|---|---|---|---|
| Hebrew, 20 recordings of public read speech | 18 % | 18 % | 68 % | 53 % |
| Russian, 20 recordings of public read speech | 1 % | 2 % | 29 % | 12 % |
| English, German, French, Spanish, Chinese, 4 AI-voiced clips each | 0 to 1 % | 0 to 3 % | 2 to 15 % | 0 to 6 % |
| Japanese, 4 AI-voiced clips | 4 % | 6 % | 15 % | 11 % |

- The public recordings are Google's [FLEURS](https://huggingface.co/datasets/google/fleurs) (CC BY 4.0): sentences read aloud, which either service may have been trained on. The AI voices are clearer than most real speech, and the Gemini voices among them may flatter Gemini. **Neither service was measured on a conversation, several speakers, music with speech or a poor microphone.**
- On 10 minutes of Hebrew read speech joined from recordings of very different loudness, the app's requests gave 17 % wrong with OpenAI and 14 % with Gemini (63 % with the more accurate model on the device).
- Neither service made up words on 7 sounds without speech and a silent clip, which the models on the device do ([#93](https://github.com/shaulk80/GlyphDraft/issues/93)). That was measured with the sounds as recorded; the app now makes quiet sound louder before it sends it, and that was not measured on noise.
- **Time.** 10 minutes of audio took 20 to 50 seconds from a computer. A file of one hour has not been timed, and nothing online was measured on a phone.

## Camera

On Android, choose "Take photo" on the Home screen. The phone asks for the camera the first time, not before. Tap to focus, pinch to zoom, and use "Light" in a dim room (on a camera with a flash). After "Capture" you see the photo, zoom it with two fingers to check that it is sharp, and choose "Use photo" or "Retake"; a used photo is then read like a chosen picture, with the same languages, translation, online reader, copy and save. If the app doubts what it read from a photo, it offers "Retake photo". There is no live reading of the camera picture, and the Windows and Linux apps do not use a webcam. The app does not save the photo and does not add it to your gallery: it is gone when you close the app.

**What a photo costs in quality.** Measured on photos of test pages taken with one phone's own camera app, not through this app, against a scan (print) or a well-lit photo (handwriting) of the same text:

- **Print** read almost as well as the scan: about 0.2 % of characters wrong in plain light and with the phone tilted, none in a dim room (4 to 8 photos each, in English, German, Russian and Hebrew).
- **A bright reflection** over the text loses some of it (6.6 % on average, 26 % on the Hebrew page; the reflection was painted onto the photos).
- **Handwriting** suffers in poor light (3 pages: English 1.1 to 4.2 %, Russian 25.7 to 54.3 %, Hebrew 78.8 % to unreadable). Use more light, or "Light".

**Which way up.** The photo is turned the way the screen is turned. With the phone held flat over a page and sideways (or, probably, with auto-rotate off) it comes out on its side, and a page on its side is not read well: check the photo before "Use photo".

**Time on a phone** (one phone, Redmi Note 11): reading a photo took an acceptable time, not measured; translating a book page from Hebrew into Russian took about 45 seconds.

## Planned features (in order)

1. ~~Text from an image (OCR); the language is detected if you do not give it.~~ (version 0.1)
2. ~~Translation into a language you choose.~~ (version 0.2)
3. ~~Handwritten text (see Handwriting).~~ (version 0.3)
4. ~~Audio to text (see Audio).~~ (version 0.4)
5. ~~Android: point the camera at text and read it (see Camera).~~ (version 0.5)
6. ~~Online translation with your own API key (see "Online translation").~~ (version 0.6)
7. ~~Choice of the Claude model for online reading and online translation (see "Which Claude model").~~ (version 0.7)
8. ~~Online speech recognition with your own API key (see "Online speech recognition").~~ (version 0.8)
9. ~~Reading and translating with OpenAI or Gemini (see "OpenAI and Gemini for reading and translating").~~ (version 0.8)
10. ~~One screen on a computer with the source, the text and the translation; correcting and typing a text; the picture and an audio player in the app (see "The window on a computer").~~ (version 0.9)
11. ~~The same on the phone: source, text and translation as tabs, and the text kept when Android closes the app (see "The screen on a phone").~~ (version 0.10)
12. ~~The app itself in English, Russian and Hebrew (see "The language of the app" above).~~ (version 0.11)
13. ~~Many files in one run, on a computer (see "Many files in one run").~~ (version 0.12)
14. ~~Speaking into the microphone of a computer and seeing the text appear (see "Recording speech").~~ (version 0.13)
15. The same on the phone.

## Privacy

- **Your images stay on your device unless you turn the online reader on, your audio unless you turn online speech recognition on, and your text, also the text read from audio, unless you turn online translation on.** By default recognition and translation run locally. The app has no account, no analytics and no crash reporting.
- **Without the online reader, online speech recognition and online translation, the only network use is the one-time download of models**, the first time you read, listen to or translate a language that needs one. The app asks before it downloads and shows the size. Afterwards it works offline.

**Online reader** (off by default). It reads difficult pages, handwriting in particular, with Claude by Anthropic (the model you pick, Opus 5.5 by default), OpenAI or Gemini by Google, using your own API key for that service.

- Turn it on in Settings, "Reading", "Online: …"; "Enter a key" leads to the page for your key. The service bills your account for each reading (for a page of the test set about 1.1 US cents with Claude Opus 5.5, about 0.5 with OpenAI or Gemini; a free Gemini key is not billed).
- Before the first data is sent to a service, the app asks for your consent ("Your consent", below). While the online reader is chosen, the Home screen says that the image leaves the device.
- **Correcting mistakes** (off by default; "Correct the writer's mistakes" in Settings, under the online reader): the same reading then also returns the text with spelling and grammar mistakes corrected, and the Result screen switches between "As written" and "Corrected"; editing, translation, copy and save use the one you see. A correction can be wrong (a guessed word), and "As written" may already have some mistakes fixed, so check what matters. On the test pages with Opus 5.5 it took about twice as long and cost about 1.7 US cents per page.
- What is sent to `api.anthropic.com`, `api.openai.com` or `generativelanguage.googleapis.com`, whichever you chose: the picture itself (turned upright, at most 2048 pixels on the longer side, as a JPEG without metadata, so without the place a photo was taken), a fixed instruction to transcribe it (and to correct mistakes, if you turn that on), and your key. The file name is not sent. A picture of nearly one colour is not sent at all. Translation stays on your device unless you turn online translation on.
- What the service does with it is under "What the services do with images and text" below.
- **A page that looks wrong** (the card on the Result screen, for example handwritten Hebrew) offers "Read with …" while images are read on the device: the first service you have stored a key for (Claude, OpenAI, Gemini), Claude if there is none. It sends that one image with the same consent and key, and changes no setting. If no key is stored it opens the "API keys" page of Settings, where the key can be entered without switching to the online reader. It is offered only for readings the app doubts, which includes most Hebrew handwriting but not every poor reading (Russian cursive, for one, is not doubted).
- There is no fallback in either direction: a failed online reading is reported, and nothing is sent unless the online reader is chosen. A reading you cancel may still finish on the server and be billed.

**Online translation** (off by default, a separate choice from the online reader). Turn it on in Settings, "Translation", "Online: …", with Claude, OpenAI or Gemini; it needs your own key for that service, and the service bills your account for each translation.

- Before the first data is sent to a service, the app asks for your consent ("Your consent", below). "Cancel" sends nothing, and the next translation asks again. While online translation is chosen, the Home and Settings screens say that the text leaves the device, and the Result screen says which step went where.
- What is sent to the service you chose (the same three addresses): the text that is translated, with a number in front of each line so that the answer can be checked line by line, a fixed instruction naming the two languages and saying that the text is data and not an instruction, and your key. The file name and the image are not sent. A long text goes in several requests. For an audio file it is the text read from it that is sent, not the audio.
- **Audio is never sent to the translator.** The text read from an audio file, on your device or online, is translated online when online translation is chosen; until you agree to send data to that service, it gets none of it.
- It also works when the image was read on the device, and when it was read online: the two choices are independent. A page read and translated online goes out twice (the image, then its text), to one service or two, and the Result screen lists both.
- One key per service serves every step of it (reading, translating and, for OpenAI and Gemini, speech). It is entered once, in Settings, "API keys", which also says which steps use it, and "Remove key" removes it for every step. Without a key a translation fails with a message such as "Enter your Anthropic API key to translate online." and nothing is sent.

**Your consent.** The app asks once for each service (Claude, OpenAI, Gemini), before anything is sent there for the first time, and shows what the service does with the data.

- **One answer covers everything the service can get in the app:** images, audio, and text, also the text read from audio and text you type or paste. A service still gets something only in a step (reading, speech, translation) for which you chose it, and agreeing to one service does not agree to another.
- **To take it back,** open Settings, "API keys", and press "Withdraw" under the service: the app then asks again before the next time, in every step. What was already sent is not called back.
- Up to version 0.8 the app asked separately for images, audio and each kind of text. Those answers do not count for the wider question, so it asks once more.

**What the services do with images and text**, as their pages said on the date given; check the current terms.

| | Claude (Anthropic), 2026-11-29 | OpenAI, 2026-12-13 | Gemini (Google), 2026-12-13 |
|---|---|---|---|
| Training on what is sent | not without your permission | not unless you opt in | paid key: no. Free key: **yes**, and people may review it |
| Kept | not by default; what safety systems flag, up to 2 years | the app asks not to store the request; abuse monitoring logs up to 30 days; an image flagged as child abuse material is kept for review | for abuse monitoring, 55 days; by default also a log in your own Google project |
| A declined request | to Opus or Sonnet, another Claude model may answer it | you get a message | you get a message |
| Terms | [commercial terms](https://www.anthropic.com/legal/commercial-terms) | [services agreement](https://openai.com/policies/services-agreement/) | [Gemini API terms](https://ai.google.dev/gemini-api/terms) |

**Online speech recognition** (off by default, a choice of its own). What is sent, to whom and on what terms is under "Online speech recognition" above. It goes to `api.openai.com` or `generativelanguage.googleapis.com`, whichever you chose, and that service bills your account (a free Gemini key is not billed).

- **Your keys** (Anthropic, OpenAI, Google) are each kept in `keys.properties` in the data folder and are never shown again or logged. On **Windows** they are encrypted for your Windows account (DPAPI): a copy of the file, in a backup for example, is of no use on another computer or account, but any program that runs as you can still have them decrypted. After a move to another computer or account, or after an administrator reset your Windows password, the app may be unable to read a key and asks you to enter it again. On **Linux the file is not encrypted**: it is readable by your user account only, but any program that runs as you can read it. On Android the keys are encrypted with the Android Keystore. "Remove key" deletes one.

| Model pack | Download | Source |
|---|---|---|
| Latin scripts, Chinese and Japanese (English, German, French, Spanish, Chinese, Japanese) | about 31 MB | PP-OCRv6 models by PaddlePaddle, from `huggingface.co` |
| Russian | about 18 MB (8 MB when the pack above is installed) | PP-OCRv6 and PP-OCRv5 models by PaddlePaddle, from `huggingface.co` |
| Hebrew (with the English data, for Latin words inside the Hebrew) | about 5 MB | Tesseract `tessdata_fast`, from `raw.githubusercontent.com` |
| Speech (more accurate), all eight languages; offered on Windows and Linux | about 239 MB | Whisper small by OpenAI in the ONNX conversion of Xenova, from `huggingface.co` |
| Speech (smaller), all eight languages; offered on Android | about 74 MB | Whisper base, from the same source |
| Voice detector, for live text while recording (Windows and Linux) | about 2 MB | Silero VAD by the Silero team, from `raw.githubusercontent.com` |
| Translation, one direction (for example English to German) | 113 to 149 MB each; Hebrew to English 370 MB | OPUS-MT models by Helsinki-NLP in the ONNX conversions of Xenova (Hebrew: R4kSo1997), from `huggingface.co` |

  Each file is pinned to a fixed revision and checked against its SHA-256 before it is used; a file that does not match is deleted, not installed. Those servers see your IP address and the file requested, as any download does. After an update from 0.2 the app asks to download the new reading models and removes the ones they replace; after an update from 0.5 or earlier it asks again for Hebrew, which gained a file.
- **What the app writes on your computer** goes into one data folder: the downloaded models, the unpacked native libraries, a log file (`logs/glyphdraft.log`), a small settings file (the language of the app, theme, default languages, where images are read, where speech is written down, which online services you agreed to send data to, which Claude models you chose, and whether the reader corrects mistakes), on a computer also the last folder you opened a file from and the place of the window, and, if you enter one, the file with your API keys. Windows: `%APPDATA%\GlyphDraft`. Linux: `~/.local/share/glyphdraft` (or `$XDG_DATA_HOME/glyphdraft`). Android: the app's private storage. Delete the folder, or uninstall the app, to remove all of it. Two things on the desktop still go elsewhere: an empty `onnxruntime-java*` folder in the system temp folder (ONNX Runtime removes it on a normal exit); and the graphics library of the window toolkit (Skiko), which on Windows unpacks about 24 MB into `.skiko` in your home folder on first start (delete that folder too if you remove the app; the Linux package did not create it when checked).
- **The results of a batch** go into the folder you chose, and stay there when you remove the app.
- **The log file** records start-up (with the language of the app), errors, and one line per recognition: the name of the image or audio file (for a recording its date and time), the language, the number of characters, the time and, when something was read or written down online, which service got the image or the audio. A translation gets no line of its own. It never contains the recognized text, the translated text, the image or audio itself or your API keys. It stays on your device; if you report a problem, check it for file names you do not want to share.
- **The app keeps no copy of your audio files.** It reads the chosen file where it is; the pieces for an online service are made in memory.
- **The microphone** (Windows and Linux) is open only between "Record" and "Stop". The live text is always made on your device. The recording itself is sent to a service only if you turned online speech recognition on, and then after "Stop", to be written down; the screen says so before you record.
- **A recording is a temporary file** in the data folder (`recordings`), not encrypted. It is deleted when another recording or audio file takes its place and when the app closes; if the app or the computer crashed, at the next start of the app. "Save recording…" makes a copy where you choose, and that one stays.
- **Nor of your photos.** The Android camera permission is used only while the camera screen is open. The photo is kept in memory; the camera library (CameraX) passes it through a temporary file in the app's private cache and deletes it right away. It leaves the device only if you read it with the online reader, as any image does.

## Credits

Translation runs on [OPUS-MT](https://github.com/Helsinki-NLP/Opus-MT) models by the Helsinki-NLP group (University of Helsinki), licensed CC-BY 4.0 (some model cards say Apache 2.0; both are treated as CC-BY 4.0 here). They are converted to ONNX and quantized to int8 by [Xenova](https://huggingface.co/Xenova) and, for the two Hebrew models, by the community uploader R4kSo1997 (the uploader gives no license text; the base models' licenses apply, this is the reading of a non-lawyer). Nothing else was changed in the models. The app shows the same credit in Settings. Text recognition uses PP-OCRv6 and PP-OCRv5 by PaddlePaddle and Tesseract (both Apache-2.0). Speech recognition uses [Whisper](https://github.com/openai/whisper) by OpenAI (MIT license), converted to ONNX and quantized to int8 by [Xenova](https://huggingface.co/Xenova). Voice detection uses [Silero VAD](https://github.com/snakers4/silero-vad) by the Silero team (MIT license).

## Install

Download the package for your system from the [Releases page](https://github.com/shaulk80/GlyphDraft/releases) and check it against `SHA256SUMS.txt`.

- **Windows (x64):** unzip, run `GlyphDraft.exe`.
- **Linux (x64):** `tar -xzf` the archive, run `bin/GlyphDraft`. Playing and recording audio need the ALSA library (`libasound2`), which desktop systems usually have.
- **Android:** open the `.apk` on the device and allow installs from your browser or file manager. It is signed with the project's own key, the same for every release, so an update installs over the previous version.

Windows and Linux packages are not signed. Windows SmartScreen will warn ("More info", then "Run anyway").

## Known issues

- **A page in two languages is translated as if it were in one.** The app takes one source language per image, so text in another language goes through the same model and can lose its meaning. Crop the image to one language if that matters.
- **Translation into Hebrew can lose text.** The last step into Hebrew (from Russian, which every other language is translated into first) can leave out part of a line, such as a phone number and a room, and write an unrelated word in its place. Hebrew is marked "experimental"; compare with the original where it matters.
- **A handwritten sentence can be translated in two halves.** The app does not always see that one line continues the one before it. It does when the line ends with a comma or when the next line starts in a small letter; a line that breaks after a word without punctuation, before a capital (a German noun), stays a line of its own.
- **A misread handwritten Hebrew page can take long to translate**: 30 to 46 seconds on the Android emulator.
- **The "This text looks wrong" hint does not mention handwriting.** It names missing models and a wrong language, and handwriting that is too hard to read gets the same hint. With auto-detect and missing reading models it offers to install them and read again.
- **Android: the sort order of the file dialog is not kept.** "Choose image" opens the system file browser, which keeps the last folder but not the sort order you picked; that setting belongs to the system and the app cannot change it.

## Build

Needs JDK 21 and, for Android, the Android SDK (Android Studio installs it). Then:

```powershell
.\scripts\build.ps1                  # licenses, build, test, package, checksums, smoke test (this OS)
.\scripts\build.ps1 -Target android  # APK
.\gradlew :desktopApp:run            # run the desktop app
```

Packages are written to `dist/`. Without the release key (only the owner has it), the Android APK is signed with a debug key; see [docs/release-signing.md](docs/release-signing.md).

## License

[Apache-2.0](LICENSE). Third-party models downloaded by the app have their own licenses (the reading models above are Apache-2.0, the translation models CC-BY 4.0, the speech models and the voice detector MIT, see Credits); libraries bundled in the app are checked against `config/allowed-licenses.json` at build time.
