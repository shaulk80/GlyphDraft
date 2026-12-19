# 0057: The PC window: its place, dropped files, key shortcuts

Date: 2026-12-19. Status: proposed (M11 task 6; accepted by merging its pull request). Follows the owner's agreement of 2026-12-18 in `docs/plan.md` and the mock-up (`docs/mockups/m11/`). Completes 0056.

## Decision

1. **The window opens as it was left,** maximized on the first start. `<data>/window.properties` holds whether it was maximized, and its place and size when it is not, also while it is maximized or minimized. It is written on a normal exit only.
2. **A place that cannot be seen is not used:** when no monitor shows enough of the title bar to drag it, the window opens in the middle of the main monitor. It is never larger than its monitor.
3. **A file can be dropped anywhere on the window,** not only on the source pane, which shows a frame while the file is over the window. It is opened as with "Open": the kind of input follows the file name, the text stays, nothing is recognized yet. One file at a time, until M12. In Settings, while a step runs and under a question nothing is taken.
4. **The menu items carry their shortcuts,** so the menu, the list under "Key shortcuts" (F1) and what the keys do cannot differ. They work wherever the focus is. The keys of an item that is off do nothing, except Ctrl+Z, Ctrl+Y and Esc, which then go on to the part with the focus. The fields keep their own Ctrl+X, C, V and A.
5. **Letters go by their place on the keyboard.** Windows gives the same code for a letter key in every layout, but none for the comma key in Russian and Hebrew; `Shortcuts.jvm.kt` finds it by the letter it types. Measured on Windows with both layouts.
6. **Esc leaves Settings,** as in the mock-up, and the three steps show their keys under the mouse.

## Accepted

- The shortcuts for zoom and for the player come with them (tasks 7 and 8).
- The dividers are still not kept.
- A picture dragged out of a browser is taken only when the browser hands over a file.

## Checked

- Tests of the place (monitors gone, smaller, damaged file), of what can be dropped, and desktop click-throughs with the keys alone, with a question open and in Settings.
- The app on Windows: maximized, moved, closed maximized and minimized, started again; a stored place on a monitor that is gone.
- The real window with made-up system events: files, text, an unknown file and two files dragged and dropped; the comma key as Russian and Hebrew report it; Esc in the list of shortcuts.
- Not run: a drag with the mouse from the Explorer, two real monitors, shortcuts on Linux with a Russian or Hebrew layout. The first two are for the hand test (task 9).
