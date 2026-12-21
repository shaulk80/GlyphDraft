# GlyphDraft: status

Updated: 2026-12-21. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M10 are done; the latest release is `v0.8.0` (2026-12-16: online speech, OpenAI and Gemini). Hand tests: `docs/manual/m3.md` to `m10.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M11 (studio UI for PC and phone, `docs/plan.md`) is in progress.** Task 1, the clickable mock-up (`docs/mockups/m11/index.html`), was approved 2026-12-18. Tasks 2 and 3: one `WorkSession` for files, text and translation; recognize and translate apart, editing and typing, "Outdated" (decision 0054). Task 4: Settings in pages, consents can be withdrawn (0055). Task 5: the PC studio screen, Undo and Redo across texts, the look of the mock-up on both platforms (0056). Task 6, the PC window (0057): its place, dropped files, shortcuts in every keyboard layout. Task 7, the image preview (0058): zoom, pan and a turn that also turns what is read, on both platforms. Task 8, the audio player on both platforms (0059). Task 9, the docs: the README describes the PC window and its keys, `docs/manual-testing.md` the new screen, and the hand-test checklist is `docs/manual/m11.md`.

## Next

**M11 task 9:** the owner's hand test is done (2026-12-21, `docs/manual/m11.md`: Windows, the phone, Linux in WSL). Fixed: "Translate" without a target says what is missing, a yellow line above a text of another file, Space and the arrows in the player, closing the Linux file dialog by its X. One consent for each AI service covers all data (finding 5, 0060). Next: re-test (section L), then `/release 0.9.0`.

## Known limits and accepted findings

- M10: one page loses its lines in translation with every model (accepted); Claude answers a picture without text by a sentence, which is translated (#154). Real cost (about 10 US cents estimated): read the usage pages later.
- M9: Gemini refused the 1-hour file on a free key (cause unknown); OpenAI reads one noisy Hebrew recording wrong.
- M8: the paid real-API tests have not run with its final requests; the hand test made real calls through them.
- Audio (decisions 0035 to 0038): Hebrew speech is poor (#101); noise can give a made-up sentence (#93); the desktop refuses MP3 below 32 kHz.
- Handwriting on the device (decision 0023): English good, Russian experimental, Hebrew poor. `heb` misreads numbers and loses parts of lines (#125).
- Camera (decision 0043): a flat, sideways phone gives a sideways photo; "Turn" puts it right.
- Android: state is lost when the OS kills the background process (M11 task 10 keeps the text). Tried on one phone only.
- Linux: #30 (window icon) is parked; #168, in WSL the window is sometimes black until it is maximized. CI flakes: #122, #127 (decision 0048).

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
