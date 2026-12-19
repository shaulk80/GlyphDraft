# GlyphDraft: status

Updated: 2026-12-19. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M10 are done; the latest release is `v0.8.0` (2026-12-16: online speech, OpenAI and Gemini). Hand tests: `docs/manual/m3.md` to `m10.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M11 (studio UI for PC and phone, `docs/plan.md`) is in progress.** Task 1, the clickable mock-up (`docs/mockups/m11/index.html`), was approved 2026-12-18. Tasks 2 and 3: one `WorkSession` for files, text and translation; recognize and translate apart, editing and typing, "Outdated" (decision 0054). Task 4: Settings in pages, consents can be withdrawn (0055). Task 5: the PC studio screen, Undo and Redo across texts, the look of the mock-up on both platforms (0056). Task 6, the PC window (0057): it opens as it was left, files can be dropped on it, the shortcuts of the menu work, also with a Russian or Hebrew layout, and "Key shortcuts" lists them. Task 7, the image preview (0058): zoom, pan and a turn that also turns what is read, on both platforms; the desktop writes no temporary copy of an image any more (#69). Task 8, the audio player (0059): play, pause, 10 seconds back and forward and a slider on both platforms, Ctrl+P on the PC; an MP3 jumps to the exact place. Nobody has listened to it yet (hand test).

## Next

**M11 task 9: docs and hand test on the PC** (`docs/manual/m11.md`), plus a phone check of tasks 2 and 4; then `/release 0.9.0`. By hand, because only tests tried them: a file dragged from the Explorer, two monitors, the preview in the real window, the sound of the player (also while a recognition runs, and on Linux), on the phone a call or pulled-out headphones while it plays.

## Known limits and accepted findings

- M10: one page loses its lines in translation with every model (accepted); Claude answers a picture without text by a sentence, which is translated (#154). Real cost (about 10 US cents estimated): read the usage pages later.
- M9: Gemini refused the 1-hour file on a free key (cause unknown); OpenAI reads one noisy Hebrew recording wrong.
- M8: the paid real-API tests have not run with its final requests; the hand test made real calls through them.
- Audio (decisions 0035 to 0038): Hebrew speech is poor (#101); noise can give a made-up sentence (#93); the desktop refuses MP3 below 32 kHz.
- Handwriting on the device (decision 0023): English good, Russian experimental, Hebrew poor. `heb` misreads numbers and loses parts of lines (#125).
- Camera (decision 0043): a flat, sideways phone gives a sideways photo; "Turn" puts it right.
- Android: state is lost when the OS kills the background process (M11 task 10 keeps the text). Tried on one phone only.
- #30 (Linux window icon) is parked. CI flakes: #122, #127 (decision 0048).

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
