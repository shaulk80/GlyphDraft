# 0024: The online reader

Date: 2026-11-29. Status: proposed (M4 task 8; the provider was chosen by the owner, the rest is accepted by merging the pull request). Follows 0022 (handwriting engine).

## Provider

- **`claude-opus-5-5` at low effort** (owner, 2026-11-29), in place of `claude-sonnet-5-5`, which failed the paid-API check of 0022. Figures: `docs/spikes/m4-handwriting.md`, task 8. About 1.1 US cents per page; Sonnet was about half that.

## Key storage

- `ApiKeyStore` (`core`), `FileApiKeyStore` (`engine`): `keys.properties` in the data folder, apart from the settings, one line per reader. Keys are never logged and never in a failure message.
- **Desktop:** the key is **not encrypted**; the file is readable by its owner only (`rw-------`; on Windows an access list of the owner and the user). Any program that runs as the user can read it; the README must say so (task 9). Rejected: the OS credential stores, which need a native library or a program call per system; encryption with a key that lies in the app, which protects nothing.
- **Android:** AES-GCM with a secret in the Android Keystore, the file in the app's private folder (`allowBackup` is off).

## Checked

- Android emulator (API 37), with a key that is not one: the key was stored, not in the clear, and read again after a restart of the app.
