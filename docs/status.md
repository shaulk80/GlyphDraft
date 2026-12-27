# GlyphDraft: status

Updated: 2026-12-27. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M12 are done and closed in `docs/plan.md`; the latest release is `v0.11.0` (the app in English, Russian and Hebrew), the first that is not a pre-release. Hand tests: `docs/manual/m3.md` to `m12.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M12 (the app in English, Russian and Hebrew, `docs/history/plan-M12.md`):** decisions 0064 to 0068, released in 0.11.0. Hand test and wording review passed 2026-12-25 (`docs/manual/m12.md`).

**API keys on Windows are encrypted with DPAPI (#190, decision 0069),** not released yet. Keys stored in the clear by 0.11.0 are encrypted at the next start. The notes of the next release must say: after going back to an older version the keys have to be entered again. The owner checked the changed note on the page of the API keys (Russian and Hebrew) 2026-12-25.

## Next

M13 (batch: many files in one run, PC only) is planned in `docs/plan.md`, agreed 2026-12-26. Task 1: the mock-up (`docs/mockups/m13/index.html`), approved. Task 2: the steps are in `WorkSteps`, apart from the screen. Task 3: the queue (`BatchFlow` in `ui/batch`, decision 0071). Task 4: files, folder and results on the disk (decision 0072), the dialogs tried on Windows and in WSL. Task 5, #154: the online readers answer a fixed mark when there is no text (decision 0073); the paid check passed with all five models 2026-12-26. Task 6: the batch screen in the three languages (decision 0074), tried with real models and files in a hidden window; the owner has not seen it or its Russian and Hebrew wording yet. Next: task 7, end to end (50 files, smoke tests, docs, hand test).

## Known limits and accepted findings

- M10: one page loses its lines in translation with every model (accepted). Real cost (about 10 US cents estimated): read the usage pages later.
- M9: Gemini refused the 1-hour file on a free key (cause unknown); OpenAI reads one noisy Hebrew recording wrong.
- M8: the paid real-API tests have not run with its final requests; the hand test made real calls through them.
- Audio (decisions 0035 to 0038): Hebrew speech is poor (#101); noise can give a made-up sentence (#93); the desktop refuses MP3 below 32 kHz.
- Handwriting on the device (decision 0023): English good, Russian experimental, Hebrew poor. `heb` misreads numbers and loses parts of lines (#125).
- Camera (decision 0043): a flat, sideways phone gives a sideways photo; "Turn" puts it right.
- Android: when the system closes the app in the background, the image or audio has to be chosen again (0061). Tried on one phone only.
- Linux: #30 (window icon) is parked; #168, in WSL the window is sometimes black until it is maximized. CI flakes: #122, #127 (decision 0048).

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
