# 0063: After the phone hand test: busy panes, the way out of typing, zoom of a taken photo

Date: 2026-12-23. Status: proposed (accepted by merging its pull request). M11 task 12, findings of `docs/manual/m11.md` part 2. Changes 0061, point 5.

## Decision

1. **A pane that a step fills shows only a progress circle** and what is being done. The old text or translation read as the new one. It comes back if the step is cancelled or fails. The computer keeps its bar above the old words.
2. **While the keyboard is open the head of the text has "Done" and "Translate"** instead of Copy, Save and Clear. "Done" puts the keyboard away; "Translate" does that and translates. Without a language to translate into there is "Done" only.
3. **A taken photo is shown like the chosen image,** so two fingers zoom it before "Use photo". `CameraHost` draws the preview only.

## Considered

- Keeping the buttons at the bottom above the keyboard: they are where the user knows them, but they take 64 dp of the little height left, and a phone on its side has none to give.
