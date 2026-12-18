# 0056: Studio screen on the PC, and Undo across texts

Date: 2026-12-18. Status: proposed (M11 task 5; accepted by merging its pull request). Follows the owner's agreement of 2026-12-18 in `docs/plan.md` and the mock-up (`docs/mockups/m11/`). Completes 0054 (Undo across texts) and 0055 (the look of Settings).

## Decision

1. **One screen on a computer:** source and options on the left, text and translation on the right, with draggable dividers; above them the three steps, "Cancel" while one runs, and Settings. There is no Result screen there. The host's `AppLayout` decides, as for Settings. The phone keeps its screens until M11 task 10.
2. **The menu bar is drawn by the app,** not by the system: it follows the light and dark theme, opens under the mouse as a menu bar does, and can be tested. It takes no focus, so a text keeps its selection while the Edit menu is open. F10 opens it; arrows, Enter and Esc work in it.
3. **Undo and Redo belong to the text of the session,** not to the text field. They reach across "Clear" and "Undo all edits", and bring back a text with its origin, and so with the consent that counts for it. Ctrl+Z and Ctrl+Y in the field do the same. Typing without a pause (0.7 s) is one step; 100 steps are kept. A text taken from a file starts a new history: the user was asked before it replaced their words.
4. **A translation stays through Undo,** except that undoing "Clear" brings back the one it took away.
5. **The service chosen on the main screen is the saved setting,** and one line says what leaves the device.
6. **Confirmations lie over the panes** and go after 4 seconds (8 with "Undo"); an error stays until it is dismissed.
7. **Colours come from the app icon, icons from the mock-up,** for both platforms and for Settings. The icons are drawn in the code (`AppIcons`); no icon library is added.

## Accepted

- The source pane shows the name and size of the file. The picture comes with task 7, the player with task 8, and their menu items with them.
- The menu shows only the keys that work now (Edit, Alt+F4). The other shortcuts of the mock-up, "Key shortcuts", and drag and drop are task 6.
- The window opens maximized and cannot be made smaller than 940 x 600. Keeping its place and size is task 6; the dividers are not kept after the app closes.
- The notes on how well speech is recognized stay in the options and under the text, though the mock-up does not show them.

## Checked

- Tests of the history (steps, origin, translation), and desktop click-throughs with fake engines: all steps, typing, the doubted reading, progress and cancel of speech, choosing a service, every menu with mouse and keys, cut and paste, the dividers.
- The packaged Windows app was started, looked at and closed. The screens were looked at in light and dark, at 1440 x 900 and 940 x 600.
- The Android smoke script passed on the emulator with the new look.
- Not run: a reading with real models through the new screen; Linux (CI only).
