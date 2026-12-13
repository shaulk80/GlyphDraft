# GlyphDraft: status

Updated: 2026-12-13. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M8 are done; the latest release is `v0.7.0` (choice of the Claude model), the Releases page lists the rest. Hand tests: `docs/manual/m3.md` to `m8.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

M6 (camera): no live reading (decision 0043). Hand test on the phone 2026-12-08: nothing to fix; accepted: a flat, sideways phone gives a sideways photo, and CameraX's temporary file.

## Next

M8 (Claude model choice) is released as `v0.7.0`. Hand test 2026-12-11 (`docs/manual/m8.md`): all 25 rows OK, no findings, about 10 cents. Settings offers Haiku, Sonnet and Opus for online reading and, apart from it, for online translation; the Result screen names the model that answered. Decision 0049; measured: `docs/spikes/m8-model-choice.md`. The paid real-API tests have not run with the final requests, but the hand test made real calls through them.

**Next step:** M9 (online speech) task 6, end to end and docs (`plan.md`; the README still says audio never leaves the device). Done: spike (decision 0050), audio text to the online translator (decision 0051; no real transcript sent yet), recognizers (real calls ok) and UI (click-through with fakes; no real key in a running app yet). Released with M10 as `v0.8.0`. Unscheduled: #125 (`heb` misreads numbers, loses parts of lines), #101 (Hebrew speech).

M7 (decisions 0045 to 0047): online translation by Claude Haiku 5.5, off by default. Hand test 2026-12-10: one finding (Latin letters inside printed Hebrew), fixed and ok on the computer and the phone.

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
