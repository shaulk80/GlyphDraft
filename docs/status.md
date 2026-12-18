# GlyphDraft: status

Updated: 2026-12-18. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M10 are done; the latest release is `v0.8.0` (2026-12-16: online speech, OpenAI and Gemini). Hand tests: `docs/manual/m3.md` to `m10.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M11 (studio UI for PC and phone, `docs/plan.md`) is in progress.** Task 1, the clickable mock-up (`docs/mockups/m11/index.html`), was approved 2026-12-18. Task 2, the work session: `WorkSession` holds the files, the text with its edits and the translation; the steps on it moved from `AppController` to `WorkFlow`. Choosing another file no longer drops the text, and Home has "Back to the text of ...".

## Next

**M11 task 3: separate actions** (recognize, translate or both; edited and typed text; the "outdated" mark; the new consent; a decision record). `SessionText.edited` is there, but no screen calls it yet. Choosing another target still drops the translation, also from Home. The mock-up is the reference for every screen, its words and its shortcuts; what it adds is under "Agreed" in the plan.

Found in the code while planning:
- Only `runningText` is translated; `text` (the page's lines) is what the screen shows today.
- Consent to a service can be given but not withdrawn. The desktop window opens at Compose's default size.
- The desktop audio decoder only reads forward (`AudioSamples.read`), so seeking is the open question of the player (task 8).

## Known limits and accepted findings

- M10: one page loses its lines in translation with every model (accepted); Claude answers a picture without text by a sentence, which is translated (#154). Real cost (about 10 US cents estimated): read the usage pages later.
- M9: Gemini refused the 1-hour file on a free key (cause unknown); OpenAI reads one noisy Hebrew recording wrong.
- M8: the paid real-API tests have not run with its final requests; the hand test made real calls through them.
- Audio (decisions 0035 to 0038): Hebrew speech is poor (#101); noise can give a made-up sentence (#93); the desktop refuses MP3 below 32 kHz.
- Handwriting on the device (decision 0023): English good, Russian experimental, Hebrew poor. `heb` misreads numbers and loses parts of lines (#125).
- Camera (decision 0043): a flat, sideways phone gives a sideways photo.
- Android: state is lost when the OS kills the background process (M11 task 10 keeps the text). Tried on one phone only.
- #30 (Linux window icon) is parked. #69: decoding an image on the desktop writes a temp copy. CI flakes: #122, #127 (decision 0048).

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
