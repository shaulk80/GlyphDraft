# 0046: Online translation in the apps

Date: 2026-12-09. Status: proposed (M7 task 5; accepted by merging its pull request). Follows 0045 (the model and the prompt) and 0025 (online reading in the apps). The consent for text alone is replaced by 0060.

- **Consent per translator, asked at the first translation**, apart from the consent for images: agreeing to send an image is not agreeing to send text. It is kept in the settings (`translationConsents`) and survives going back to the device. The question stands next to the text that is about to be sent.
- **One gate.** `AppController.runTranslation` asks immediately before it calls the translator; the paths through the model offer, the Translate button and the end of a download all end there. A "no" sends nothing and says so; the next translation asks again.
- **The choice comes from the screen state**, as for reading: `AppController` builds `SelectableTranslator` itself and gives it `AppState.nextTranslator`.
- **Audio text stays on the device** (replaced by 0051). `nextTranslator` is null while the input is audio, so the text of speech is translated by the on-device models even when an online translator is chosen. Home, Settings and the consent dialog say so.
- **No model offer, every language a target.** An online translator needs no models, and a service is not bound to the directions of the models, so the target pickers list every language the app knows (en to ja, en to he) and a pair has no "via" and no "experimental" note.
- **Marks.** The Result screen says in plain words which step went where: "Read on this device." or "Read online by ...: the image was sent there.", "Heard on this device; the audio was not sent.", "Translated on this device." or "Translated online by ...: the text was sent there." Settings and Home show a card whenever the next translation goes online.
- **One key.** The translator has the id of the reader of the same service, so the key typed under Reading serves both; Settings points to it instead of a second field.
- **No key check at the choice.** A translation without a key fails with the engine's message, as reading does (decision 0025).

## Checked

- Controller tests (consent, the gate, no models, audio, targets, `readBy`) and a desktop click-through with a fake translator. Not run: a real call through the app's screens (task 6).
