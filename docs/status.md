# GlyphDraft: status

Updated: 2026-12-16. Keep under 3 KB; history belongs in git, pull requests and Releases.

## Now

M0 to M10 are done; the latest release is `v0.7.0` (choice of the Claude model), see Releases for the rest. Hand tests: `docs/manual/m3.md` to `m10.md`. CI builds, tests, packages and smoke-tests on Windows, Linux and Android; `main` and release tags are protected.

M6 (camera): no live reading (decision 0043). Hand test on the phone 2026-12-08: nothing to fix; accepted: a flat, sideways phone gives a sideways photo, and CameraX's temporary file.

## Next

M7 (online translation) and M8 (Claude model choice) are released, hand tests passed. The paid real-API tests have not run with M8's final requests; the hand test made real calls through them.

M9 (online speech, decisions 0050, 0051) is done, not released. Hand test 2026-12-13 on the phone and the computer (`docs/manual/m9.md`): 30 of 31 rows OK, nothing to fix. Accepted: Gemini refused the 1-hour file on a free key (cause unknown; OpenAI took 2 min); OpenAI reads one noisy Hebrew recording wrong.

M10 (OpenAI and Gemini for reading and translating, decision 0052) is done, not released. Hand test 2026-12-16 on the phone and the computer (`docs/manual/m10.md`): all 33 rows OK, no clear winner of the three services. Two findings to decide: one page loses its lines in translation with every model (minor); for a picture with no text Claude answers a sentence, which is translated (the others say "No text was found"). Real cost (about 10 US cents estimated): read the usage pages later. **Next: `/release 0.8.0`** (M9 and M10 together). Unscheduled: #125 (`heb` misreads numbers, loses parts of lines), #101 (Hebrew speech).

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
