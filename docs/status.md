# GlyphDraft: status

Updated: 2027-01-02. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M13 are done; the latest release is `v0.12.0` (batch: many files in one run, on the computer). Hand tests: `docs/manual/m3.md` to `m13.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**In 0.12.0:** batch (decisions 0070 to 0075, `docs/history/plan-M13.md`), API keys on Windows encrypted with DPAPI (0069), a fixed mark for a picture without text (0073). The owner's hand test passed 2026-12-28.

## Next

**M14 (live text from the microphone, `docs/plan.md`), task 7, end to end:** 30 minutes in the packaged app went well (0080, at its end), the smoke test checks that a recording left behind is deleted, the README has recording and its privacy. Now the owner's hand test (`docs/manual/m14.md`), then `/release 0.13.0`.

Done: task 2, the spike (0076); task 3, the mock-up (0077); task 4, recording (0078); task 5, the live recognizer (0079); task 6, the studio screen (0080): Record in the source "Audio", live text as a draft, the second reading and the translation after Stop, "Save recording", the question on closing. Tried with the real models and a clip in place of the microphone; the owner tried the real one 2027-01-02, it works (`docs/manual/m14.md`). **Not tried yet:** a microphone that is unplugged or blocked, Linux with a microphone; the Russian and Hebrew texts are to be read by the owner. The second reading took 7 minutes for 30 and was no more exact than the draft; the screen no longer promises that.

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
