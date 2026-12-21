# 0060: One consent for each online service

Date: 2026-12-21. Status: proposed (accepted by merging its pull request). Follows the owner's decision of 2026-12-21 after the M11 hand test (`docs/manual/m11.md`, finding 5). Replaces the separate consents of 0025, 0046, 0050, 0051 (point 2), 0054 (point 6) and 0055 (point 4).

## Decision

1. **The user agrees once for each service** (Anthropic, OpenAI, Google), before the first data goes there. The answer covers everything the service can get in the app: images, audio, and text, whether it comes from images or audio or is typed or pasted. Before, up to five questions came for one service.
2. **The question says so.** It names all of it, then says for each step what is sent, what the service does with it, its cost and its conditions, beginning with the step that waits. What is the same in every step is said once. Gemini's conditions are still seen before the first upload (0050, point 3).
3. **Choosing is still apart.** A service gets something only in a step that the user gave to it, and the screen says what leaves the device. An answer for one service says nothing about another.
4. **It is withdrawn in one place,** Settings, "API keys", beside the key of the service, for all its steps. The page of a step says whether the user agreed.
5. **Earlier answers do not count.** They were given to narrower questions, so the app asks once more. The settings have a new line, `serviceConsents`; the old ones are ignored and go with the next save.

## Accepted

- Who agreed because of a scanned page has also agreed for private text typed later (the owner: "that's what I wanted"). The line "Leaves this device: …" and the choice of the service are what is left to notice it by.
- A step that a service gets in a later version is not covered by the answers given now. Its release has to ask again, for example with a new settings line. Today this concerns speech with Claude, which the app does not have.

## Checked

- Controller tests (one answer covers an image, its text, audio and typed text; another service is asked for; a "no" sends nothing; withdrawing), the settings file with the old lines, and desktop click-throughs with fake services. The question and the page of the keys were looked at in pictures drawn by a test.
- The Android smoke script checks the line on the page of each step.
- Not run: a real call to a service. The requests did not change.
