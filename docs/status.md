# GlyphDraft: status

Updated: 2026-12-06. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M5 are done. `v0.4.0` (audio) follows `v0.3.0` (handwriting, the online reader), `v0.2.0` (on-device translation, decisions 0012 to 0021) and `v0.1.0` (text from an image); the Releases page shows what is published. Hand tests: `docs/manual/m3.md`, `m4.md`, `m5.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

## Next

**Next step:** M6 (camera, unplanned). `v0.4.0` on the owner's phone 2026-12-06 (Redmi Note 11, 6 GB; `docs/manual/android-device.md`): OCR, translation, download, audio ok. 5 min of English: smaller 1:19, accurate 3:33, no crash. Audio pauses with the screen off (accepted, README); choosing/removing a speech model: #100; Hebrew model spike: #101. Accepted: M5 findings 2, 3, MP3 refusal, #93.

#92 fixed (decision 0038; not run on Android). #96: Whisper is asked for punctuation (decision 0040); 1 of 13 overlong Chinese windows stayed.

Audio (decisions 0035 to 0038): own voice base/small: en 11/5 %, ru 22/4, he 62/35; es on 10 min: 7/0. #93: noise without speech can give a made-up sentence. The desktop refuses MP3 below 32 kHz (kept for `v0.4.0`).

## M4 and issues

- M4, handwriting: tasks in `docs/plan.md`; the gate (reader per language, provider list) is in decision 0022.
- Tasks 1 to 11 are done (6 and 7 were dropped). Quality on the device (decision 0023, README): English good (2.8 % CER), Russian experimental (19.7), Hebrew poor (64.1); de, fr, es, zh, ja under 2 on AI-drawn pages only, so experimental.
- Tasks 8 to 10 (decisions 0024 to 0026): the online reader (Claude Opus 5.5), off by default; checked on the real API 2026-12-01 (CER: English 0.0 %, Russian 0.0 to 0.2, Hebrew 1.2 to 2.8).
- Task 12: hand test 2026-12-01, 7 findings. Fixed and re-tested ok 2026-12-02: translating capitals (decision 0028), mouse selection of Hebrew on the desktop, confirmation before key removal, the Settings note. The rest are known issues (README).
- Decision 0030 (PR #78): #54 (list dashes) fixed with `MarkRoom` (found on the Linux font); a comma at the end of a line continues the sentence; #51: the "looks wrong" card offers the missing reading models (hand-tested on desktop and emulator 2026-12-02, `docs/manual/m4.md` I). Finding 4 (`de-03`) stays a known issue: layout cannot tell it from a list.
- Issues from the hand tests: #30 (Linux window icon) is parked until seen on a native Linux desktop. #69: decoding an image on the desktop writes a temp copy.

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
- Android on a real device: one phone, summary only (see Next); other devices and long audio not verified. Linux was hand-tested on 2026-11-22 (package in WSL) and 2026-11-25 (M3).
- Android: state is lost when the OS kills the background process (only rotation is handled).
