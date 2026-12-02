# GlyphDraft: status

Updated: 2026-12-02. Keep this file under 3 KB. History belongs in git, pull requests and the Releases page, not here.

## Now

M0 to M3 are done. `v0.2.0` adds on-device translation (OPUS-MT int8 on ONNX Runtime with an own Kotlin tokenizer, English and Russian as hubs, decisions 0012 to 0021) to text from an image (`v0.1.0`); the Releases page shows what is published. Hand test: `docs/manual/m3.md` (8 findings, all fixed or accepted for 0.2.0). CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

## Next

**Next step:** the owner merges PR #75 (re-test, section H of `docs/manual/m4.md`, passed 2026-12-02), then #57 (fix on `fix/release-version-code`: the Android `versionCode` is derived from `appVersion`, so 0.3.0 is 300; the release command's Android check is rewritten) and `/release 0.3.0`. After that: fixes for the sentence and list splits (finding 4, #54) with #51, then M5.

## M4 and issues

- M4, handwriting: tasks in `docs/plan.md`; the gate (reader per language, provider list) is in decision 0022.
- Tasks 1 to 11 are done (6 and 7 were dropped). Quality on the device (decision 0023, README): English good (2.8 % CER), Russian experimental (19.7), Hebrew poor (64.1); de, fr, es, zh, ja under 2 on AI-drawn pages only, so experimental.
- Tasks 8 to 10 (decisions 0024 to 0026): both apps offer the online reader (Claude Opus 5.5), off by default, with key, consent and optional correction. Checked by hand and on the real API on 2026-12-01 (CER: English 0.0 %, Russian 0.0 to 0.2, Hebrew 1.2 to 2.8).
- Task 12: hand test 2026-12-01, 7 findings. Fixed and re-tested ok 2026-12-02: translating capitals (decision 0028), mouse selection of Hebrew on the desktop, confirmation before key removal, the Settings note. The rest are known issues (README).
- Not tried with a camera photo: EXIF orientation on the desktop (task 4). Handwritten Hebrew is not auto-detected (README; #64 closed).
- CI flakes fixed (#8, #12, #15), clean on CI in PR #58; reopen #12 if `Attempt 1 of 3 failed` returns to the `build-windows` log.
- Issues from the hand tests: #54 (list dashes are not read) and #51 (auto-detect offers no missing reading model) are open; #30 (Linux window icon) is parked until seen on a native Linux desktop. #69: decoding an image on the desktop writes a temp copy.

## Open

- Trademark search done 2026-12-02 (USPTO, TMview, WIPO, Israel): no conflict, decision 0029. Repeat it before a Play Store listing or a paid launch.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
- Not verified: Android on a real device (emulator API 37 only). Linux was hand-tested on 2026-11-22 (package in WSL) and 2026-11-25 (M3).
- Android: state is lost when the OS kills the background process (only rotation is handled).
- Hand-test how-to and results: `docs/manual-testing.md` and `docs/manual/` (one file per milestone).
