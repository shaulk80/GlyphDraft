# GlyphDraft: status

Updated: 2027-01-01. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M13 are done; the latest release is `v0.12.0` (batch: many files in one run, on the computer). Hand tests: `docs/manual/m3.md` to `m13.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**In 0.12.0:** batch (decisions 0070 to 0075, `docs/history/plan-M13.md`), API keys on Windows encrypted with DPAPI (0069), a fixed mark for a picture without text (0073). The owner's hand test passed 2026-12-28.

## Next

**M14 (live text from the microphone, `docs/plan.md`), task 5: the live recognizer** (the rule of decision 0076, Silero VAD, base where small is too slow).

Task 4, recording, is in code (decision 0078): the default microphone into a temporary WAV file, clean-up at the start, messages in the three languages. Nothing in the app starts it before the screen of task 6. Tried with the owner's microphone for 20 s; not tried: a microphone unplugged or blocked, Linux.

Task 3, the mock-up of the studio while recording, is approved (2027-01-01; decision 0077, `docs/mockups/m14/`): everything is asked before recording; after Stop the text is written down again and translated.

Task 2, the spike, is done: **go** (owner, 2027-01-01; decision 0076, `docs/spikes/m14-live-text.md`). Whisper small keeps up for 30 minutes on the owner's computer, also with a translation beside it; the text comes about 3 s after a phrase. A computer half as fast needs base. The second reading after Stop stays.

After M14: the Hebrew speech spike (#101), then translation while speaking (M15, proposed).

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
