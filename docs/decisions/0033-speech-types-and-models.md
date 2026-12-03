# 0033: Speech types and models in the app

Date: 2026-12-03. Status: in the pull request of M5 task 4. Builds on decision 0032.

## Types in `core`

- `AudioInput`: name, size (null when the platform does not tell) and a way to open the file. No bytes: an hour of WAV is 600 MB.
- `AudioContent` (what opening gives) is read **by position**, not as a forward stream, because Android's `MediaExtractor` jumps in a file (`MediaDataSource`); a WAV or MP3 reader passes the positions in order. Failures are `Outcome` values.
- `SpeechRecognizer`: suspending, cancellable, an optional language hint, progress as audio done of total (`SpeechProgress`, total null while unknown); the result is a `RecognitionResult`, so the Result screen, translation, copy and save need no second type.
- `AudioPicker` is the twin of `ImagePicker`. `StubSpeechRecognizer` stands in until task 6.

## Packs

- `ModelPack.kind` is `Reading`, `Translation` or `Speech`. A speech pack names the languages it hears; everything that asks "what can be read" looks at reading packs only (`List<ModelPack>.reading()`).
- `ModelPack.memoryBytes`: shown for the speech models, in the model list and in the download dialog (decision 0032: small is offered on Android too, with its memory need).
- `SpeechManifest` (`engine/models`): `speech-base` (74 MB as the app counts, 1.2 GB of memory) and `speech-small` (238 MB, 2.6 GB), five pinned files each under `<models>/speech/`. They are listed in Settings from now on, before the app can use them (task 7).
- `speech-base` carries the "Experimental" mark (decision 0032: no language better than experimental on it), `speech-small` does not. The mark per language, with Hebrew poor on both, is not on the screen yet.

## Left open

- Which installed model the recognizer takes when both are there (task 6; small is the natural choice).
- Quality per language in the app and the README, and the model credit (tasks 7 and 9).
