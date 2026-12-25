# 0069: API keys on Windows are encrypted with DPAPI

Date: 2026-12-25. Status: proposed (accepted by merging its pull request). Issue #190. It amends the key storage of decision 0024, which kept the keys in the clear on the desktop; Linux and Android stay as they are.

## Decision

1. **On Windows each key is encrypted with DPAPI (`CryptProtectData`, scope of the current user) before it is written** to `keys.properties`. The file keeps its access list of the owner and the user.
2. **A stored value carries a mark, `dpapi:`.** One without it is a key in the clear from a version up to 0.11: it is still read, and the desktop app encrypts all of them together at its next start, without a question. When that fails, the log says so, the keys stay as they were and work, and the next start tries again.
3. **A key that cannot be decrypted** (another computer or account, a Windows password reset by an administrator, a damaged value) is reported as "cannot be read, enter it again". The value stays in the file until the user enters a key or removes it.
4. **A new key that cannot be encrypted is not saved;** it is never written in the clear instead.
5. **DPAPI is called through `jna-platform`,** which FileKit already brings into the desktop app; `engine` now names it itself, in the same version. This answers the reason for which 0024 rejected the stores of the systems.
6. **JNA unpacks its library into `<data>/native/jna`** (`jna.tmpdir`). Until now a file dialog left it in the system temp folder.

## What it does and does not protect

- A copied file, a backup or a synced folder no longer gives the keys away.
- A program that runs as the user can still ask DPAPI to decrypt them. The README says so.
- Backups made before the update still hold the keys in the clear. Who worries about one has to replace the key at the service.

## Consequences

- An older version of the app takes the encrypted value for the key, and the service refuses it: after going back the keys have to be entered again. Accepted; the notes of the next release say it.
- The Windows smoke test starts the package with a key in the clear and expects it encrypted.

## Considered

- The Secret Service on Linux (GNOME Keyring, KWallet): not there on every system; left out.
- The Windows Credential Manager: it uses DPAPI as well, and would be a second place for what the data folder holds.
- Extra entropy for DPAPI: it would lie in the app, so it would protect nothing.
