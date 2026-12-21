# 0054: Separate actions, edited and typed text

Date: 2026-12-18. Status: proposed (M11 task 3; accepted by merging its pull request). Follows the owner's agreement of 2026-12-18 in `docs/plan.md` and the mock-up (`docs/mockups/m11/`). Changes 0018 and 0019 (the target chosen on Home no longer translates by itself, and there is no switch between translation and original), 0026 (a change of text no longer drops the translation) and adds a third consent to 0051. Point 6 is replaced by 0060.

## Decision

1. **Three actions.** "Recognize" takes the text and translates nothing, also with a target chosen. "Recognize + translate" does both; it needs a target other than the chosen language. "Translate" works on the text there is, as often as the user wants, for example after a change of service. A reading that looks wrong is still not translated by itself. What was asked for holds through the questions on the way (download, consent, replacing) and when a doubted reading is repeated from its hint.
2. **The running text is edited, translated, copied and saved.** The lines as on the page are a read-only view ("Show page lines"), offered where they differ from the running text. Before, copy and save gave the page's lines; they can still be selected and copied from that view.
3. **The old translation stays until a new one is made**, marked "Outdated" when the text is no longer the one it was made of: after an edit, a switch between "As written" and "Corrected", or a new recognition. Going back to that text takes the mark away. With another target chosen, the screen says which language the translation is in. A failed or cancelled translation leaves the old one. It is saved under the name of the file it was made of.
4. **Recognizing asks before it overwrites the user's words**: edits, or a text of their own. This holds for every way to take a text, the hints of a doubted reading included. A text that arrives after "Cancel" is dropped, since the user may be typing by then.
5. **A typed or pasted text is translated like any other.** Its language is the chosen one, else it is detected on the device each time it is translated; when that is not clear (a word or two), the app asks for the language instead of guessing. It is saved as `text.txt`.
6. **A consent of its own for each translator** (`typedTranslationConsents`), next to those for the text of images and of audio; no answer counts for another. Typed text is often more private than a page someone chose to scan.
7. **An emptied text is a new start:** what is written next is the user's own. Until then an edited text keeps the origin, and so the consent, of the file it came from.
8. **"Clear" and "Undo all edits" can be undone** from their message, until the text is changed again or something else starts.

## Accepted

- Pasting over the whole text of an image without emptying it first counts as an edit, so it goes out under the consent for text from images (as in the mock-up). The text field does not tell a paste from typing.
- Ctrl+Z in the text field ends at the text it was opened with: each text that is read gets a field of its own, so that words of an earlier text cannot come back under the consent of a new one. Undo across texts is task 5 (the Edit menu).

## Checked

- Controller, session and settings tests, and desktop click-throughs with fake engines: editing and translating again, replacing, typing, clearing, undoing, page lines, the consent. The Android smoke script types a text on the Result screen.
- Not run: a real call to a service. The requests did not change.
