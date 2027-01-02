# GlyphDraft: status

Updated: 2027-01-02. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M13 are done; the latest release is `v0.12.0` (batch: many files in one run, on the computer). Hand tests: `docs/manual/m3.md` to `m13.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

**In 0.12.0:** batch (decisions 0070 to 0075, `docs/history/plan-M13.md`), API keys on Windows encrypted with DPAPI (0069), a fixed mark for a picture without text (0073). The owner's hand test passed 2026-12-28.

## Next

**M14 (live text from the microphone, `docs/plan.md`), task 6, the studio screen while recording,** by the mock-up (0077): it joins the recorder (0078) and the live recognizer (0079), asks for the voice detector with the speech model, and brings "Save recording" and closing while recording. A real microphone with live text is tried there for the first time.

Done: task 2, the spike (0076); task 3, the mock-up (0077); task 4, recording (0078; a microphone unplugged or blocked, and Linux, not tried); task 5, the live recognizer (0079: Whisper small keeps up for 30 minutes, text about 4 s after it is spoken; base takes over on a slower computer). Of task 6 the work behind the screen is there (`RecordingController`: questions, draft, second reading, unsaved recording); nothing in the app starts a recording before its screen, the second part.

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
