# 0061: The phone has one screen with three tabs, and keeps the text when the system closes the app

Date: 2026-12-22. Status: proposed (accepted by merging its pull request). M11 task 10; layout from the approved mock-up (`docs/mockups/m11/`). Replaces the Home and Result screens of the phone.

## Decision

1. **Tabs Source, Text and Translation** take the place of the two screens. They are built from the panes of the computer (0056), so a hint or a button exists once. A step opens the tab that it fills, after its questions are answered; until then nothing moves.
2. **The buttons of the open tab stay at the bottom.** Source has "Recognize" and, with a language to translate into, "Recognize + translate". Text and Translation have "Translate", or "Choose a language" when there is none, which unfolds the options; a translation that is up to date has "Copy translation" there. While a step runs, its progress and "Cancel" are there in every tab.
3. **The language line** says from which language into which and what is sent to whom, for the steps as they are chosen now. It unfolds the options in place; a step folds them.
4. **Back** folds the options, then goes to Source, then leaves the app.
5. **While the keyboard is open** only the title, the tabs and the text with its Copy, Save and Clear show. The app draws edge to edge on every Android version, because older ones do not tell it about the keyboard otherwise. A phone on its side has tabs, language line and Settings in one row, which gives way to the keyboard too.
6. **The text survives when Android closes the app in the background,** with its edits, its origin, the translation, the chosen languages and the open tab. It is handed to the system as saved state, compressed: in memory of the system, not in a file of the app, and gone when the user closes the app. The image or audio is not kept, and a notice names the file to choose again. Undo steps and a running step are lost too.

## Considered

- A file in the data folder instead of saved state: no limit in size, but private text would stay on the disk, and it would need rules for when to delete it.

## Accepted

- Saved state may hold about 1 MB for the whole app. The app gives at most 256 KB compressed, which is several hours of speech; a longer text is not kept, and only the log says so.
- On its side the phone shows a small picture. The strip or player above the text is task 11.
