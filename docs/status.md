# GlyphDraft: status

Updated: 2026-12-10. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M6 are done; the latest release is `v0.5.0` (camera), the Releases page lists the rest. Hand tests: `docs/manual/m3.md` to `m6.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

M6 (camera): no live reading (decision 0043). Hand test on the phone 2026-12-08: nothing to fix; accepted: a flat, sideways phone gives a sideways photo, and CameraX's temporary file.

## Next

**Next step:** M7, online translation (#114), plan in `docs/plan.md`. Done: spike (go with Haiku 5.5 at effort low, numbered lines; decision 0045), shared `ClaudeClient` (PR #119), the seam in `core` (#120), `AnthropicTranslator` (#121), the UI (decision 0046, #123). Task 6 (end to end and docs, PR #124). Task 7: hand test run 2026-12-10, all ok but Latin letters inside printed Hebrew, fixed by reading the doubtful words again with `eng` (decision 0047; the Hebrew pack is now 5 MB and is offered again after the update). Next: after the merge, try the owner's Hebrew book page on the phone with "On this device", then `/release 0.6.0`. Seen on that page, not fixed: `heb` misreads some numbers (30 as 0) and loses parts of lines (#125). Other candidate: #101 (Hebrew speech).

## Other work and known limits

- `v0.4.0` on the owner's phone 2026-12-06: all ok (`android-device.md`).
- #100 (decision 0042, closed): choose and remove a speech model in Settings; ok on the phone 2026-12-08.
- #114: online translation, now M7 (tried by hand with a real key 2026-12-10).
- Audio (decisions 0035 to 0038): own voice base/small: en 11/5 %, ru 22/4, he 62/35. Hebrew speech: #101. #93: noise without speech can give a made-up sentence. The desktop refuses MP3 below 32 kHz. Accepted: M5 findings 2, 3, MP3, #93.
- Handwriting on the device (decision 0023): English good (2.8 % CER), Russian experimental (19.7), Hebrew poor (64.1); the online reader (decisions 0024 to 0026) is off by default. `de-03` stays a known issue (decision 0030).
- #30 (Linux window icon) is parked until seen on a native Linux desktop. #69: decoding an image on the desktop writes a temp copy.

## Open

- Trademark search 2026-12-02: no conflict (decision 0029); repeat before a store listing.
- `stacks/kotlin-multiplatform.md` for the newproject skill is not written (owner's call).
- Android on a real device: one phone only. Linux hand-tested 2026-11-22 and 2026-11-25.
- Android: state is lost when the OS kills the background process (only rotation is handled).
