# GlyphDraft: status

Updated: 2026-12-19. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M10 are done; the latest release is `v0.8.0` (2026-12-16: online speech, OpenAI and Gemini). Hand tests: `docs/manual/m3.md` to `m10.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M11 (studio UI for PC and phone, `docs/plan.md`) is in progress.** Task 1, the clickable mock-up (`docs/mockups/m11/index.html`), was approved 2026-12-18. Tasks 2 and 3: one `WorkSession` for files, text and translation; recognize and translate apart, editing and typing, "Outdated" (decision 0054). Task 4: Settings in pages, consents can be withdrawn (0055). Task 5: the PC studio screen, Undo and Redo across texts, the look of the mock-up on both platforms (0056). Task 6, the PC window (0057): it opens as it was left, files can be dropped on it, the shortcuts of the menu work, also with a Russian or Hebrew layout, and "Key shortcuts" lists them.

## Next

**M11 task 7: the image preview** (zoom, pan, rotation that also turns the image that is recognized; their menu items and shortcuts; shared with the phone). The mock-up is the reference for every screen; what it adds is under "Agreed" in the plan.

Found in the code while planning:
- `ChosenFile` (`SourcePanes.kt`) shows the name of the file only; a shortcut is one `Shortcut` on its `MenuItem` (`StudioMenus.kt`).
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
