# 0074: The batch screen in the app

Date: 2026-12-27. Status: proposed (M13 task 6; accepted by merging its pull request). What the screen does is in decision 0070, the queue in 0071, files and folder in 0072; this file holds how they are joined to the app, and where the screen differs from the mock-up.

## Decision

1. **`BatchController` is the batch as the screen sees it:** the list and the run (`BatchFlow`), what is chosen on the screen (`BatchView`: selection, filter, folder, kind of result, the open question), the changes of the list (`BatchEdits`) and what has to be settled before a run (`BatchStart`). `AppController.batch` is null when the app gives no `BatchHost`, as on Android: then nothing of it shows.
2. **One flag keeps the engines apart:** `AppState.batchRuns` makes the studio busy, so that it starts no step, opens no file and no Settings, and edits nothing. Only saving and copying a text go on. The other way round, a run does not start while the studio is busy, and waits for the engine of a step that was cancelled.
3. **The questions are asked one after another by a coroutine** (`BatchQuestions.ask`) that locks the list: folder, then for each service its key and its consent, then the start with the counts and the models to download. A missing key opens the page of the API keys; Back leads to the list again.
4. **Languages, services and the correction are those of the studio** and of Settings, not a second set. A joined file that was begun keeps its language, also when another one is chosen in the studio meanwhile.
5. **The offer to download missing models comes at the end of a run only if the list shows.** Otherwise the line above the list keeps it.
6. **Ctrl+A and Del belong to a text field while it has the focus** (`KeyOwner.OutsideFields`), here the name of the joined file. Alt+Up and Alt+Down are the first keys of the window with Alt.
7. **Several files dropped on the studio open the batch,** one file is opened as before.

## Different from the mock-up

- "Main screen" instead of "studio" in the texts: the app has never called it a studio, and Settings say "main screen" already.
- The start says "Translation into German: ..." without counting the texts, and the summary is made of short sentences: both can be worded in Russian and Hebrew without case endings.
- "Try again" is also offered for a file that was not translated because of a fault, not only for failed ones.
- Removing is "Убрать" in Russian, not "Удалить", because the files stay on the disk.
- The length of an audio file is not shown before its turn: that would open every file.

## After the hand test (2026-12-28)

- "Do all again" (decision 0070) is called "Reset batch": it starts nothing, it only makes all files wait again. A tooltip says so, and that the saved texts stay.
- "Sort by name" also shows while files are selected; it sorts the whole list and keeps the selection.

## Checked

- 2026-12-27, a temporary test with the whole screen in a window outside the desktop, real models and real files, German as the target: three images (German, English, Russian), a speech clip, a picture without text, a damaged MP3 and a file of another kind. Separate and joined results, a name that was taken, "Do all again", a result opened in the studio.
- The screen as pictures in English, Russian (dark, 940 x 600) and Hebrew.
- The owner read the Russian and Hebrew wording 2026-12-27: no findings.
- Not tried: "Open the folder" with the real file manager, a drag from it, Linux, an online service with a real key. They are for task 7.
