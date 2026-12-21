# 0025: Online reading in the apps

Date: 2026-11-29. Status: proposed (M4 task 9; accepted by merging its pull request). Follows 0024 (the online reader). The consent for images alone is replaced by 0060.

- **Consent per reader, asked at the first reading**, not when the reader is picked in Settings: the question then stands next to the image that is about to be sent, and it also covers a settings file that names a reader without a consent. It is kept in the settings (`onlineConsents`) and survives going back to reading on the device. Nothing withdraws it; choosing "On this device" stops the uploads.
- **One gate.** `AppController` asks immediately before it calls the engine, so no path reaches an online engine around the question.
- **The choice comes from the screen state, not from the file.** `AppController` builds `SelectableOcrEngine` itself and gives it the state's setting. Read from the settings file, a switch back to the device whose save failed would still send the next image. This is the one engine object made outside the composition roots; they still make every engine that reads.
- **The key goes one way.** It is typed into a field, stored, and never read back into the screen state; Settings shows only whether a key is stored or cannot be read.
- **No consent or key check when a reader is picked.** Reading without a key fails with the engine's message, which says to enter one.
- **Terms as text.** The address is shown and can be selected; the app does not open a browser.
- **Handwriting note** next to the setting: "Handwriting read on this device is experimental in Russian and poor in Hebrew" (`docs/plan.md`, task 9). The full figures per language belong in the README (task 11).
- **Keyboard.** The key field is the app's first text field. On Android the activity uses `adjustResize` and the content takes the keyboard's inset; before that the title bar slid under the status bar and the field was half hidden (seen on the emulator; no test can show it here).

## Checked

- Controller tests and a desktop click-through with a fake reader. The packaged desktop app passed its smoke test; its new screens were not clicked by hand.
- Android emulator (API 37), network off, a key that is not one: choose the reader, save the key (not in the clear in `keys.properties`), consent with Cancel (nothing stored or read) and Send (consent stored, "did not answer"), no second question after a restart, "Remove key", back to the device (a printed page was read). The key was in neither logcat nor the app's log.
- Not run: a successful online reading through the app's screens.
