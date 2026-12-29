# GlyphDraft: status

Updated: 2026-12-29. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M13 are done; the latest release is `v0.12.0` (batch: many files in one run, on the computer). Hand tests: `docs/manual/m3.md` to `m13.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**M13 (batch, `docs/history/plan-M13.md`):** decisions 0070 to 0075, released in 0.12.0. The batch works file by file: 50 mixed files took 4 minutes and at most 4.6 GB (0075). `RealBatchTest` runs a small batch with real models on CI. The owner's hand test passed 2026-12-28 (`docs/manual/m13.md`); its two small findings are fixed.

**Also in 0.12.0:** API keys on Windows are encrypted with DPAPI (#190, decision 0069); a fixed mark for a picture without text (#154, decision 0073); closing the window during work no longer crashes the app (0075).

## Next

M14, live text from the microphone (`docs/plan.md`, agreed 2026-12-29): PC first, then the phone. Next is task 2, the spike with the owner's go or no-go. After M14: the Hebrew speech spike (#101), then translation while speaking (M15, proposed).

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
