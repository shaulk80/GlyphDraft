# 0077: Recording in the studio

Date: 2027-01-01. Status: proposed (M14 task 3; accepted by merging its pull request). The owner approved the mock-up (`docs/mockups/m14/index.html`) the same day, with the changes in points 3 and 4. This file holds what the mock-up adds to the agreement in `docs/plan.md` and to 0076.

## Decision

1. **Record is part of the source "Audio":** beside "Open audio…", as a round button in the empty pane, and as "Record or stop recording" (Ctrl+R) in the Action menu. While recording the pane shows the time, the loudness and the name of the microphone; Stop is there and where "Cancel" is otherwise. Esc does not stop a recording.
2. **While recording the rest of the studio is locked,** but for the language spoken and "Copy". Another language counts from the open window on (the last 15 s at most); what is finished before it is put right after Stop.
3. **Everything is asked before recording,** so that nothing interrupts after Stop: an unsaved recording, the user's own words, the consent for the services (once for each, 0060), and one question for all missing models. Cancel in any of them means no recording. Without the models the user can also record only, without live text or without translating; then nothing of it is asked after Stop either.
4. **After Stop the recording is written down again and then translated,** if a language to translate into is chosen. For files the actions stay apart (0054). Cancel keeps the draft and translates nothing.
5. **The draft is marked "Draft"** until the new text takes its place. It stays visible meanwhile. After Cancel, or when the second pass fails, it is edited, translated and saved like any text, with "Write it down again" under it.
6. **A detected language is a question:** "Are you speaking Russian?", with "Yes" or another language. It stays until it is answered. Before recording the empty pane advises choosing the language.
7. **The live text follows the newest words.** When the user scrolls up it stays, and "Newest words" leads back.
8. **A hint stands over the live text** when no sound comes (after 5 s), when live text has failed, when the smaller model took over, or when the text is well behind. The recording goes on in all four. A full disk ends it: what there is is kept and worked through as after Stop.
9. **When no speech was heard,** the text that was there before comes back.
10. **An unsaved recording is asked about** before a new recording, before another audio file is opened, and on closing. Closing while recording offers to go on, to save the recording, or to close without it.

## Accepted

- One question can still come after Stop: a missing translation model, when the language was detected or changed while recording, for only then is the pair known.
- There is no switch for live text. Who does not want it can ignore it; the recording is the same.
- The mock-up loads the scripts of the M11 one, so its Settings, and its wording of the consent, are those of M11; 0060 counts. It is in English only: the mirrored Hebrew screen is checked in task 6.
- The numbers in point 8 (5 s without sound, how far is "well behind") are first guesses; tasks 4 and 5 settle them.
- The pull request is over 800 lines; it holds no code of the app.

## Checked

- The mock-up in headless Chrome: 39 steps through recording, stopping, cancelling, changing the language, scrolling, the questions before recording, missing models, services and closing. Each of its 20 states was opened at 1440 x 900 without a script error, and the main ones looked at in light and dark and near the smallest window. The owner tried it by hand before points 3 and 4 were changed.
