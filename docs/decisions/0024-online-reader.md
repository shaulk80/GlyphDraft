# 0024: The online reader

Date: 2026-11-29. Status: proposed (M4 task 8; the provider and the plain HTTP client were chosen by the owner, the rest is accepted by merging the two pull requests of the task). Follows 0022 (handwriting engine) and 0021 (line breaks).

## Provider

- **`claude-opus-5-5` at low effort** (owner, 2026-11-29), in place of `claude-sonnet-5-5`, which failed the paid-API check of 0022. Figures: `docs/spikes/m4-handwriting.md`, task 8. About 1.1 US cents per page; Sonnet was about half that.
- The provider list is `OnlineReaderList` (`engine`): one `OnlineReader` (`core`: id, name, model, terms, what happens to the data) per service, each with an `OcrEngine` of its own and its own key. `SelectableOcrEngine` (`core`) reads on the device or with the reader named in `Settings.onlineReader`, with no fallback in either direction. The apps wire it in task 9, with the consent; until then nothing in the app sends an image anywhere.

## Request

- **Plain HTTP, no SDK** (owner, 2026-11-29). The Anthropic Java SDK (3.14.0) would have added about 54 MB of libraries to the desktop app and about 11 MB to the 120 MB APK. The price: the request, retries and errors are our code (`engine/.../online`).
- The image is decoded, turned upright, brought to at most 2048 pixels on the longer side and saved as a JPEG of quality 85, the form of the measured fixtures. It carries no metadata.
- The prompt asks for all text, handwritten **or printed**, because the app has no "Handwritten" switch. The spikes asked for the handwritten text only; an empty answer now means "no text".
- `max_tokens` 16000, API version `2026-10-21`.
- **`fallbacks: "default"`** (beta `server-side-fallback-2026-07-01`): a request that the model's classifiers decline is read by the Claude model Anthropic names for the case, which may also be billed and was not measured. The data-use text says that another model may read the image.
- Only an answer that ends with `end_turn` and holds text is a reading. A refusal, a cut answer, any other stop reason and an empty answer are failures with a message.
- A status of 429, 500, 502, 503, 504 or 529 is retried twice, unless the server asks for more than 30 seconds or says not to. A request without an answer is not sent again (it may have been billed). Redirects are not followed, so the key goes to one address. A cancelled reading releases the caller at once; the request may still finish and be billed.

## Text

- The answer has the lines but not their places. `UnplacedLayout` makes the running text from the characters: a break is kept before a list item, between dash lines, after a colon and a sentence end; lines are joined when the next starts in lower case, the line ends with a comma, or the line is long and, with the next word, would reach three quarters of the longest line (20 characters at least, 12 in Chinese or Japanese). The last rule is rough: it was set on the fixtures.
- The language is the one the user chose, else the local detector's, else English. The text is never marked low quality.

## Key storage

- `ApiKeyStore` (`core`), `FileApiKeyStore` (`engine`): `keys.properties` in the data folder, apart from the settings, one line per reader. Keys are never logged and never in a failure message.
- **Desktop** (Windows amended by 0069: encrypted with DPAPI)**:** the key is **not encrypted**; the file is readable by its owner only (`rw-------`; on Windows an access list of the owner and the user). Any program that runs as the user can read it; the README must say so (task 9). Rejected: the OS credential stores, which need a native library or a program call per system; encryption with a key that lies in the app, which protects nothing.
- **Android:** AES-GCM with a secret in the Android Keystore, the file in the app's private folder (`allowBackup` is off).

## Checked

- Fake-server tests of the request, the answers, the errors, retries and cancelling.
- `RealAnthropicReadTest` (paid, only when asked) with the real API on 2026-11-29: `en-01` 0.0 % CER, `ru-05` 0.9, `he-school` 12.1, the printed `de-clean` 0.0, a blank image "no text". The other real pages were not read with this prompt and image preparation.
- On `he-school` the running text joined 6 wrapped lines, left 3 apart and joined none wrongly.
- Android emulator (API 37), with a key that is not one: the key was stored, not in the clear, and read again after a restart of the app; the JPEG came back as written; the API refused the key and the engine said so. A successful reading was not run on Android.
