# 0072: Files and result folder of the batch

Date: 2026-12-26. Status: proposed (M13 task 4; accepted by merging its pull request). The rules the user sees are in decision 0070, those of the queue in 0071; this file holds how the desktop app takes the files and writes the results.

## Decision

1. **Files** come from one dialog for images and audio, or from a drop (`DesktopBatchFiles`). What is neither, and every folder, is left out and named (`ChosenFiles.leftOut`). A file is known by its path as the disk writes it, so the same file is not taken twice, whatever the capitals.
2. **The dialog for the result folder** starts in the folder chosen before, else in that of the last opened file. The result folder is not remembered as "last folder", and not across a restart.
3. **The place comes with each save** (`ResultPlace`: the folder, and a name when the results are joined), because it may be changed during a pause. The writer keeps no state: which files are the batch's own is in the list (`BatchEntry.saved`, now a `SavedFiles` with its folder). So "Do all again" starts new files by itself.
4. **After a change of the folder a result is written there complete,** the text again with its translation. What is in the old folder stays.
5. **A new file is made only where there is none** (the system decides, so capitals count as they do on that disk). The name of a translation that is still to come has to be free, too. If somebody takes it meanwhile, the result gets a new pair, and the first text stays where it is.
6. **Both joined files are made at the first save,** the translation empty at first, so that nobody takes its name. A rewrite goes into a temporary file beside the old one, which it then replaces: a full disk does not cost what was saved before.
7. **A file that is to be tried again keeps its line** in the joined file until its turn. One that had no turn yet is not mentioned.
8. **Names:** characters that Windows forbids become "_" on Linux, too (the folder may be on a Windows disk); `con`, `nul` and the like get a "_" in front; a long name is cut to 180 bytes; a name of which nothing is left is `texts`.
9. **A folder that is gone or locked has a message of its own** (`FileProblem.FolderNotWritable`), and is not made again: it may be on a disk that is not there. Like every failed save it pauses the run.

## For the next tasks

- Task 6 connects `BatchFilePicker`, `FileDropHost.batchFiles` and `DesktopBatchResults` with the screen; until then several dropped files are refused as before. "Open the folder" is not made yet.

## Checked

- 2026-12-26, a temporary program with the real dialogs, driven by key presses and messages: Windows 10 (on a desktop of its own) and Ubuntu 24.04 in WSL (GTK portal, virtual display). Several files with Cyrillic letters, spaces and "%" in their names, the folder, cancel in both dialogs, separate and joined results, a taken name. Not tried: a real drag from the file manager, and Linux without the portal.
