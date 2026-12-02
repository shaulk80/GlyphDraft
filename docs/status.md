# GlyphDraft: status

Updated: 2026-12-02. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M4 are done. `v0.3.0` (handwriting, the online reader) was published on 2026-12-02 as a pre-release, after `v0.2.0` (on-device translation, decisions 0012 to 0021) and `v0.1.0` (text from an image); the Releases page shows what is published. Hand tests: `docs/manual/m3.md`, `m4.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

## Next

**Next step:** M5 (audio, `docs/plan.md`, 10 tasks). Task 1 (the hint "Read with Claude (Anthropic)", decision 0031) is merged (#81). Task 2, speech fixtures: texts, preparation script, checks and the 20 synthetic clips (de, fr, es, zh, ja; Qwen3-TTS) done (listened to by the owner, ok). The owner's 12 clips (en, he, ru) are recorded and checked but stay out of the repository: private folder, `GLYPHDRAFT_PRIVATE_SPEECH_DIR`; CI has synthetic en, ru and he (`en-s01`..; ru, he from Gemini). The error-rate report needs a recognizer: task 6. Then the speech spike and its gate (decision 0032). Plan defaults (the owner may change them): audio files only, text only, on-device only.

## M4 and issues

- M4, handwriting: tasks in `docs/plan.md`; the gate (reader per language, provider list) is in decision 0022.
- Tasks 1 to 11 are done (6 and 7 were dropped). Quality on the device (decision 0023, README): English good (2.8 % CER), Russian experimental (19.7), Hebrew poor (64.1); de, fr, es, zh, ja under 2 on AI-drawn pages only, so experimental.
- Tasks 8 to 10 (decisions 0024 to 0026): both apps offer the online reader (Claude Opus 5.5), off by default, with key, consent and optional correction. Checked by hand and on the real API on 2026-12-01 (CER: English 0.0 %, Russian 0.0 to 0.2, Hebrew 1.2 to 2.8).
- Task 12: hand test 2026-12-01, 7 findings. Fixed and re-tested ok 2026-12-02: translating capitals (decision 0028), mouse selection of Hebrew on the desktop, confirmation before key removal, the Settings note. The rest are known issues (README).
- CI flakes fixed (#8, #12, #15); reopen #12 if `Attempt 1 of 3 failed` returns to the `build-windows` log.
- Decision 0030 (PR #78): #54 (list dashes) fixed with `MarkRoom` (found on the Linux font); a comma at the end of a line continues the sentence; #51: the "looks wrong" card offers the missing reading models (hand-tested on desktop and emulator 2026-12-02, `docs/manual/m4.md` I). Finding 4 (`de-03`) stays a known issue: layout cannot tell it from a list.
- Issues from the hand tests: #30 (Linux window icon) is parked until seen on a native Linux desktop. #69: decoding an image on the desktop writes a temp copy.

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
- Not verified: Android on a real device (emulator API 37 only). Linux was hand-tested on 2026-11-22 (package in WSL) and 2026-11-25 (M3).
- Android: state is lost when the OS kills the background process (only rotation is handled).
- Hand-test how-to and results: `docs/manual-testing.md` and `docs/manual/` (one file per milestone).
