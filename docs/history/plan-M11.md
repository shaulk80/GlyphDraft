# GlyphDraft: plan of M11 (closed 2026-12-23)

## M11 - Studio UI for PC and phone

Goal: the existing features become easy to use: see the source, correct the text, translate again, never lose work.

DoD: source, text and translation stay available together on both platforms; each step runs alone or with the next; Settings are grouped; runs on a real device; the owner has tried it (`docs/manual/m11.md`).

Agreed with the owner 2026-12-18 (drafts of the PC screens: `MainScreen.png`, `Settings.png` in `C:\Vibe\z_tmp\GlyphDraftTests`, outside the repository):
- **The joined text (`runningText`) is edited**, which is what gets translated; the page's line breaks stay as a read-only view.
- **After an edit the old translation stays**, marked "outdated". Recognizing again asks before it overwrites edits.
- **"Translate" also takes typed or pasted text**, with its own consent for each online service (since decision 0060 one consent for each service covers all data).
- **PC window:** maximized on first start; its state, size and position are saved on exit and restored.
- **PC layout:** action bar (Recognize, Translate, Recognize + translate; Cancel while running), left source with preview and below it short options (languages, device or service, correction), right the editable text and below it the translation; draggable dividers. The main buttons look alike (pale teal, thin grey border, slightly round corners) and have icons, on the phone too. A menu bar (File, Edit, Action, About) repeats the screen's functions and shows their key shortcuts.
- **Phone layout:** tabs Source, Text, Translation; the main buttons of each tab at the bottom ("Recognize" and "Recognize + translate"; "Translate"); a language line on top unfolds the options in place (folded at first): the tabs move below them and the middle scrolls, while the action buttons stay fixed at the bottom. Starting a step folds them again.
- **As in the mock-up:** colours from the app icon; "Turn" also turns the image that is recognized; the service chosen on the main screen is the saved setting; "Clear" starts a text of the user's own.
- **Android:** the text, edits included, survives the system closing the app in the background; the image or audio does not.

Part 1, shared base and PC, released as `v0.9.0` (one pull request per task, `docs/status.md` updated in each):
1. **Mockups:** clickable PC and phone layouts, Settings included (`docs/mockups/m11/index.html`). Approved by the owner 2026-12-18.
2. **Work session:** source, text, edits and translation in one state, split out of `AppController`. The current phone screens get a way back to the result.
3. **Separate actions:** recognize, translate, or both; edited and typed text; the "outdated" mark; the new consent (decision 0054).
4. **Settings, both platforms:** General, Reading, Speech, Translation, API keys, About. Models sit in their step's group; consent can be withdrawn. Tabs on the PC, list and pages on the phone (decision 0055).
5. **PC studio screen:** the four panes, the action bar and the menu bar; progress in the pane being filled.
6. **PC window:** the saved state is in the data folder; a position on a monitor that is gone falls back to the main one. Drag and drop, the shortcuts of the mock-up's menu (also with a Hebrew or Russian keyboard layout).
7. **Image preview:** zoom, pan, correct rotation; shared with the phone.
8. **Audio player:** first a short trial of seeking in a one-hour MP3 on the PC, then play, pause and seek on both platforms.
9. **Docs and hand test on the PC,** plus a phone check of tasks 2, 4, 7 and 8; then `/release 0.9.0`.

Part 2, phone, released as `v0.10.0`:
10. **Phone workspace:** the three tabs, the language line with its unfolding options, the text kept when Android closes the app.
11. **Checking while editing:** collapsible image strip or small player above the text, usable with the keyboard open. Landscape keeps the phone layout.
12. **Emulator smoke script, docs and hand test on the phone;** then `/release 0.10.0`.

Not in M11: linking a text line to its place in the image or audio (the engines return no positions to the UI).
