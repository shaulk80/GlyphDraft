# GlyphDraft: status

Updated: 2026-12-11. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M7 are done; the latest release is `v0.6.0` (online translation), the Releases page lists the rest. Hand tests: `docs/manual/m3.md` to `m7.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

M6 (camera): no live reading (decision 0043). Hand test on the phone 2026-12-08: nothing to fix; accepted: a flat, sideways phone gives a sideways photo, and CameraX's temporary file.

## Next

M8 (Claude model choice, `plan.md`) tasks 1 to 5 done except the release. Hand test 2026-12-11 (`docs/manual/m8.md`): all 25 rows OK, no findings, about 10 cents; Sonnet and Opus take about 2 s. Settings offers Haiku, Sonnet and Opus for online reading and, apart from it, for online translation, with a note each; the Result screen names the model that answered. Decision 0049 is in: Sonnet reads at effort `medium`, translating with Sonnet or Opus asks for a fallback. Measured: `docs/spikes/m8-model-choice.md`. The paid real-API tests have not run with these requests, but the hand test made real calls through them (C1 to D4).

**Next step:** `/release 0.7.0` (M8 task 5). Unscheduled: #125 (on the device `heb` misreads some numbers, 30 as 0, and loses parts of lines), #101 (Hebrew speech).

M7 (decisions 0045 to 0047): online translation by Claude Haiku 5.5, off by default; text from audio is never sent. Hand test 2026-12-10: one finding (Latin letters inside printed Hebrew), fixed and ok on the computer and the phone.

## Other work and known limits

- #129 (decision 0048): builds ask Google's mirror of Maven Central first, and the retry logs with `--info`. If the flake returns, the log of the retry names the server.
- `v0.4.0` on the owner's phone 2026-12-06: all ok (`android-device.md`).
- #100 (decision 0042, closed): choose and remove a speech model in Settings; ok on the phone 2026-12-08.
- Audio (decisions 0035 to 0038): own voice base/small: en 11/5 %, ru 22/4, he 62/35. Hebrew speech: #101. #93: noise without speech can give a made-up sentence. The desktop refuses MP3 below 32 kHz. Accepted: M5 findings 2, 3, MP3, #93.
- Handwriting on the device (decision 0023): English good (2.8 % CER), Russian experimental (19.7), Hebrew poor (64.1); the online reader (decisions 0024 to 0026) is off by default. `de-03` stays a known issue (decision 0030).
- #30 (Linux window icon) is parked until seen on a native Linux desktop. #69: decoding an image on the desktop writes a temp copy.

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
- Android on a real device: one phone only. Linux hand-tested 2026-11-22 and 2026-11-25.
- Android: state is lost when the OS kills the background process (only rotation is handled).
