# GlyphDraft: status

Updated: 2026-12-24. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M11 are done (M11 closed in `docs/plan.md`); the latest release is `v0.10.0` (the new screen on the phone). Hand tests: `docs/manual/m3.md` to `m11.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M11 (studio UI for PC and phone, `docs/plan.md`):** part 1 (decisions 0054 to 0060) is released in 0.9.0, part 2, the phone (PRs #174 to #177, decisions 0061 to 0063), in 0.10.0. The owner's hand tests and the re-tests of their fixes passed (`docs/manual/m11.md`). The mock-up for both platforms is `docs/mockups/m11/index.html`.

## Next

**M12: the app in English, Russian and Hebrew (`v0.11.0`, `docs/plan.md`),** agreed with the owner 2026-12-23. English on first start; the other two are chosen in Settings. Task 1 (decision 0064): string resources and the language setting; only the titles of Settings and its General page are translated so far. Task 2: every text of the screens on PC and phone, Settings, the dialogs and the camera is a resource, still in English only. Task 3 (decision 0065): failures are `Problem`s and notices `Message`s, which the screens word, those of `engine` too; technical details of a model stay in English. Task 4 (decision 0066): so are the names of languages and models and the notes and terms of the services. Next: task 5, the Russian and Hebrew files and the completeness test. The titles of the desktop's file dialogs are task 6. Batch is now M13.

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
