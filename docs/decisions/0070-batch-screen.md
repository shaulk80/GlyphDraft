# 0070: Batch screen

Date: 2026-12-26. Status: proposed (M13 task 1; accepted by merging its pull request). Follows the owner's agreement of 2026-12-26 in `docs/plan.md`; this file holds what the mock-up (`docs/mockups/m13/index.html`), approved the same day, adds to it.

## Decision

1. **The name is "Batch processing".** It opens from the File menu (Ctrl+B), by dropping several files, and from a link in the empty studio.
2. **Several files can be selected** (boxes, click, Ctrl, Shift, Ctrl+A) and moved together by dragging, with the arrows of a row, with "Up" and "Down" over the list, or with Alt+Up and Alt+Down. This holds for separate and joined results alike. "Sort by name" restores the order. Nothing is moved during a run or while a filter hides files.
3. **"Empty the list" asks first,** and so does removing several files; removing one does not. Files and saved texts stay on the disk.
4. **The start asks only when something is sent or downloaded,** and then says how many files go where. A run that stays on the device starts at once; without a result folder it asks for the folder first. "Continue" asks again only after a change of the services or the target language, or when a model is missing.
5. **A pause is a stop with a reason.** The options can be changed then, for example to another service or folder, and "Continue" goes on with the files still to do. The same button goes on after "Cancel".
6. **During a run the studio only shows:** a finished file can be opened, copied and saved, but not edited, and its steps are off. Edits made in the studio later do not change the file that the batch saved.
7. **The joined file** has an empty line between the texts and no file names. Only a gap is a line: `[page 3.jpg: not recognized]`, or `[page 3.jpg: not translated]` in the translation. A text that is already in the target language goes into the translation as it is. The kind of result and the target language are fixed once a joined file is begun; "Do all again" starts a new one.
8. **What is saved:** the corrected text when correction is on. A text and its translation get the same number when a name is taken (`letter (2).txt`, `letter (2).de.txt`). An image without text counts as failed.
9. **After a run** the list can be filtered by state (done, doubtful, not translated, failed), and "Do all again" repeats everything.

## Accepted

- The mock-up loads the scripts of the M11 one for the studio, the menus and Settings, so `docs/mockups/m11/` has to stay. Its Settings and studio are those of M11, not of the app today.
- The pull request is over 800 lines; it holds no code of the app.

## Checked

- The mock-up in headless Chrome: each sample state, the questions before the start, cancel, pause and continue, trying again, separate and joined results, selecting and moving with mouse and keys, the menus, light and dark, 1440 x 900 and 940 x 600. The owner tried it by hand.
