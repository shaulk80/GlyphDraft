# 0075: The batch works file by file

Date: 2026-12-27. Status: proposed (M13 task 7; accepted by merging its pull request).

## Context

Whisper is loaded anew for each audio file, and a translation in two steps (Russian to German goes through English) swaps two models for each file. The plan of M13 left open whether all files should be read first and translated afterwards, "only if loading takes a large share".

## Measured

2026-12-27, the owner's computer (12 threads, 32 GB), `RealBatchTest` over 50 files: 38 images (print, photos, handwriting, a 12 MB scan, one without text, one empty) and 12 audio files (3 minutes of speech in all, one damaged), 8 languages in the order of the names, translated into German on the device, Whisper small.

| | Seconds | Share |
|---|---|---|
| The whole run | 248 | |
| Reading (38 files) | 44 | 18 % |
| Writing down (12 files) | 60 | 24 % |
| Translating (40 texts) | 144 | 58 % |
| **Loading models, contained in the above** | **53** | **21 %** |
| of it: translation, 50 times | 37 | |
| of it: Whisper, 11 times | 15 | |

- **Memory:** about 1.4 GB after every step from the second file to the last, so nothing piles up; 4.6 GB at most, while Whisper small works beside the translation model that is still open. The Java heap used 0.4 GB.
- 47 texts were saved, 40 of them with a translation; the other 7 were German already. The 3 files that failed were the ones that had to: no text, empty, damaged.
- A second run of the same took 244 s, with the same memory.

## Decision

The batch stays as it is: each file is read and translated before the next one begins.

- The mix is close to the worst case: short files, eight languages in turn, half of the texts through English. Reading first and translating by language afterwards would save about 30 s of the 248, keeping Whisper open about another 13 s. Pages of one language, or longer recordings, gain less for each minute of work.
- It would cost what the owner agreed to in the plan: each result complete and saved at once, and a run that can be stopped at any file with nothing half done.

## Consequences

- A computer with 8 GB of memory gets tight with Whisper small; the smaller speech model can be chosen in Settings. This is the same for a single audio file.
- `RealBatchTest` keeps the measurement repeatable (`GLYPHDRAFT_BATCH_FOLDER`), and runs a small mixed batch on CI, on Windows and on Linux.
- The smoke test of the desktop package does not press a button of the batch: the screen, the queue, the engines and the files run in `RealBatchTest`, and only the dialogs of the system are left out there. Those were tried in task 4 (decision 0072).

## Found on the way: closing the window during a run

Closing the window released the models while an engine was still working with them. That crashed the process in ONNX Runtime (3 of 3 tries in the real window, during a translation) and left a `hs_err_pid*.log` in the current folder in 2 of them. It was so before M13, for a single file, too; a run of many files makes it likely.

Now `AppExit` hides the window, stops the work (`AppController.stopWork`: the engine leaves its native step, a result that is being written is finished), and only then releases the models. After 15 seconds the app ends without releasing them. In two tries of the same kind the process then ended by itself in 0.14 s, with exit code 0. The window still closes without a question, also during a run: what is saved stays, the list is lost. Whether it should ask is a question to the owner (`docs/manual/m13.md`).

Android releases its models in the same way when the system ends the screen for good; that was not looked into.

## Also checked

- "Open the folder" on Linux (Ubuntu 24.04 in WSL, a temporary program in the runtime of the package): the folder, with Cyrillic letters, spaces and "%" in its name, reaches the file manager; without a file manager the message is "Cannot open the folder". A stand-in took the place of a real file manager.
- Not tried by Claude: "Open the folder" and a drag from the file manager on Windows, and an online service with a real key. They are in the owner's hand test (`docs/manual/m13.md`).
