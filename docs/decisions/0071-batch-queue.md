# 0071: The queue of the batch

Date: 2026-12-26. Status: proposed (M13 task 3; accepted by merging its pull request). The rules the user sees are in decision 0070; this file holds how the queue (`ui/batch`) keeps them.

## Decision

1. **`BatchFlow` stands beside `AppController`,** with a state of its own (`BatchState`). Both use `WorkSteps`, so the consent gates are the same. It asks nothing: a missing consent pauses the run, a missing translation model leaves the file "not translated". The questions before the start belong to the screen (task 6).
2. **A file is held only at its turn.** The list keeps the text of a finished file, not its image; "Open" will open the file again.
3. **Which faults pause the run** (`FaultReach`):
   - At once: no answer from the network, key missing or refused, no credit, billing, too many requests, the limit of a day, a missing consent, and a result that cannot be saved.
   - After three files in a row: a request that was rejected or broke off, and a busy server (each was already asked three times). One file does not tell whether the next would fail too: Claude answers a reached spend limit with HTTP 400, like a picture it cannot take. These files are "failed" and can be tried again.
   - Never: anything else, also a fault of a model on the device. Going on costs nothing there.
4. **What was made is not made twice.** The text is saved as soon as it is there and again with its translation. When the run stops in between, the file waits with its text, and "Continue" only translates it.
5. **"Cancel" waits for the engine.** The list stays locked ("Stopping") until the engine leaves its native step, unlike the studio, which is free at once. A result that is being written is finished first, so that the list knows every file in the folder.
6. **"Try again" makes the chosen files wait** and runs only these; if it is stopped, "Continue" takes the rest. A file that was not translated keeps the language it was asked for, even if another one is chosen now.
7. **Audio without speech is a failed file** (`AudioProblem.NoSpeech`), like an image without text.
8. **Names are sorted by their numbers** ("page 2" before "page 10") without regard to capitals, by character code otherwise: "ä" and "ё" come after the other letters of their alphabet.

## For the next tasks

- Task 4 implements `BatchResults` (names, numbers, the joined file) and makes the `BatchFile`s. `save` is called up to twice for a file, and gets back the names that it gave the first time.
- Task 6 has to keep the engines of the studio and of the batch from running side by side, also while the batch is "Stopping".
