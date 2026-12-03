# GlyphDraft: status

Updated: 2026-12-03. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M4 are done. `v0.3.0` (handwriting, the online reader) was published on 2026-12-02 as a pre-release, after `v0.2.0` (on-device translation, decisions 0012 to 0021) and `v0.1.0` (text from an image); the Releases page shows what is published. Hand tests: `docs/manual/m3.md`, `m4.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

## Next

**Next step:** M5 task 5, the Android half (`MediaExtractor`). M5 (audio, `docs/plan.md`): tasks 1 to 4 (#81 to #84) are merged; decision 0032: Whisper base plus optional small (own voice base/small: en 11/5 %, ru 21/5, he 61/35). The French clips were made again (Gemini voice; base 14.5 %, small 1.9 %); the owner's listening check is not recorded yet.

Task 5, desktop half (decision 0034): `AudioDecoder` in `engine`, not wired into the apps yet. The desktop reads MPEG-1 MP3 only (lower rates are refused; kept for `v0.4.0`).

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
