# GlyphDraft: status

Updated: 2026-12-23. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M10 and part 1 of M11 are done; the latest release is `v0.9.0` (one screen on the computer, correcting the text). Hand tests: `docs/manual/m3.md` to `m11.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M11 (studio UI for PC and phone, `docs/plan.md`):** part 1 (tasks 1 to 9: the shared base and the PC, decisions 0054 to 0060) is released in 0.9.0. The owner's hand test and the re-test of its fixes passed 2026-12-21 (`docs/manual/m11.md`: Windows, phone, Linux in WSL). Since then one consent for each AI service covers all data (0060). The mock-up for both platforms is `docs/mockups/m11/index.html`.

## Next

**M11 part 2, the phone (`v0.10.0`):** task 10 is merged (PR #174, decision 0061). Task 11, the image strip or small player above the text, is merged (PR #175, decision 0062). Task 12: the smoke script checks the strip, the README describes the new phone, the checklist is part 2 of `docs/manual/m11.md`. The owner's phone test passed 2026-12-23 with three findings, fixed by decision 0063. Next: re-test section S of `docs/manual/m11.md`, then `/release 0.10.0`.

## Known limits and accepted findings

- M10: one page loses its lines in translation with every model (accepted); Claude answers a picture without text by a sentence, which is translated (#154). Real cost (about 10 US cents estimated): read the usage pages later.
- M9: Gemini refused the 1-hour file on a free key (cause unknown); OpenAI reads one noisy Hebrew recording wrong.
- M8: the paid real-API tests have not run with its final requests; the hand test made real calls through them.
- Audio (decisions 0035 to 0038): Hebrew speech is poor (#101); noise can give a made-up sentence (#93); the desktop refuses MP3 below 32 kHz.
- Handwriting on the device (decision 0023): English good, Russian experimental, Hebrew poor. `heb` misreads numbers and loses parts of lines (#125).
- Camera (decision 0043): a flat, sideways phone gives a sideways photo; "Turn" puts it right.
- Android: when the system closes the app in the background, the image or audio has to be chosen again (0061). Tried on one phone only.
- Linux: #30 (window icon) is parked; #168, in WSL the window is sometimes black until it is maximized. CI flakes: #122, #127 (decision 0048), #171.

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
