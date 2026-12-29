# GlyphDraft: plan of M13 (closed 2026-12-29)

## M13 - Batch: many files in one run

Goal: on the computer, choose many images and audio files, start once, and get their texts (and translations) in a folder. One bad file does not stop the rest. Released as `v0.12.0`, together with the encrypted API keys (#190, merged).

DoD: a mixed batch runs on Windows and Linux; the phone app works as before; the owner has tried it (`docs/manual/m13.md`).

Agreed with the owner 2026-12-26:
- **PC only,** no batch on the phone.
- **A screen of its own,** opened from the menu or by dropping several files: each file with its state (waiting, running, done, doubtful, failed with the reason). "Open" shows a finished file in the studio, which stays as it is.
- **Asked before the start:** languages, result folder, separate or joined results, missing models, API keys, consent. The start says how many files go to which service.
- **One file at a time,** also online. Each result is saved at once (`scan.txt`, `scan.de.txt`); a file that was there before is never overwritten, the new one gets a number.
- **One text file for each input by default; one joined file as an option,** in place of the separate ones (`book.txt`, `book.de.txt`). It follows the order of the list (by name, page 2 before page 10; files can be moved) and is written again after each file. A failed file leaves a line with its name, which "Try again" replaces by the text.
- **Errors:** a fault of one file is noted and the run goes on; one that would hit every file (key refused, no credit, no network, folder not writable) pauses it, with "Continue". "Cancel" keeps what is done; "Try again" repeats the failed files.
- **Doubtful readings** are saved and marked, not translated (0054).
- **Auto-detect with translation on the device:** files whose translation model is missing stay "not translated"; one question at the end offers the download and finishes them.

What the approved mock-up adds (selecting and moving files, when the start asks, the joined file) is in decision 0070.

Tasks, one pull request each:
1. **Mock-up** of the batch screen (`docs/mockups/m13/`). Approved 2026-12-26.
2. **Steps apart from the screen:** reading, listening and translating in `WorkFlow` return a result instead of writing into the state of the studio, so that both use them. Nothing visible changes.
3. **Queue** (`BatchFlow`, outside `AppController`): states, order, pause, cancel, try again. A file is opened only at its turn, because an image is held whole in memory. Tests with fake engines.
4. **Files and folder:** choose or drop several files, choose a folder, safe names, separate or joined results. The Linux dialogs are tried in WSL.
5. **#154:** a fixed marker for "no text", so that no sentence of Claude is saved as a result. One paid check for each model, when the owner asks.
6. **Batch screen,** in the three languages.
7. **End to end:** 50 mixed files with real models (time, memory), smoke tests, docs, hand test (with the two untried checks of #190: the page of the API keys in the packaged app, an online call with an encrypted key, and the photo of #154 read again with Sonnet); then `/release 0.12.0`.

Risk: Whisper is loaded anew for each audio file, and a translation in two steps swaps models for each file. Task 7 measures it; only if loading takes a large share are all files read first and translated afterwards.

Not in M13: folders with subfolders, several files at the same time, a list that survives a restart, subtitles, PDF.
