# 0068: Right to left, and the room for longer texts

Date: 2026-12-25. Status: proposed (accepted by merging its pull request). M12 task 6. It ends the left-to-right layout in Hebrew that decisions 0064 and 0067 left open.

## Decision

1. **The app's language gives the direction, not the system.** `AppLocale` sets it from the script of the language's own name (`language_name`), so a new language still needs nothing but its file.
2. **Mirrored:** panes, menus, dialogs, lists, the "Back" arrow, and what follows the mouse or the arrow keys: the divider between source and text, and the arrow keys in the menu bar.
3. **Not mirrored:** the picture, the zoom buttons, the audio player with its timeline and its keys, API keys, shortcuts such as `Ctrl++`. `LeftToRight` keeps a part of the screen so. Recognized and translated text follows its own first letter, as before.
4. **What comes from elsewhere is set apart in a right-to-left sentence** (`isolated`): the name of a file, the words of a service. Without the two invisible marks `1_scan.png` shows as `scan.png_1`. In English and Russian nothing is added.
5. **The menu of a text field (right click) has the app's words.** Compose has its own, but keeps those of the language that the process had first.
6. **The titles of the desktop's file dialogs are in the app's language;** the rest of a dialog is the system's, as are the camera question and the file browser of Android.
7. **Room for longer texts:** the button of a list grows with a second line, wrapped rows have a gap, and on a phone on its side the languages take one line. Two Russian texts are shorter: `Автоопределение` and `Выбрать` (use this model).

## Consequences

- A new text that shows a file name or a message from outside goes through `textOf` or `isolated`.
- The address of the terms shows without a "/" at its end, which would jump to its start in Hebrew; the site leads on from there.
- In Russian the head of the text pane takes two lines in the smallest window once the language is known. Accepted.

## Considered

- Per-app language of Android 13: the system's own screens still would not follow it, and it would be a second place for the setting.
- A list of right-to-left languages by code: one more thing to remember for a new language.
