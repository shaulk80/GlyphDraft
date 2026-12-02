---
description: Prepare and verify a GlyphDraft release (version, notes, pull request, dry run, tag, draft, downloads)
argument-hint: <version, for example 0.1.2>
---

Release version `$ARGUMENTS` of GlyphDraft. Read `CLAUDE.md` (Git and CI) first. Work one step at a time, report each result, and stop where a step is marked **owner**. Never push a tag, publish a release, merge, commit or push without the owner's explicit word for that step.

1. **Check the start.** `git status` is clean, `main` is up to date, and `$ARGUMENTS` is higher than the latest tag (`git tag -l 'v*'`). The latest CI run on `main` is green.
2. **Branch** `release-$ARGUMENTS` and change:
   - `gradle.properties`: `appVersion` to `$ARGUMENTS`. The Android `versionCode` follows from it (major * 10000 + minor * 100 + patch, `androidApp/build.gradle.kts`); nothing to raise by hand.
   - `RELEASE_NOTES.md`: a new section at the top, headed `## $ARGUMENTS (<short description>)`. The release workflow takes the notes from the section that starts with `## $ARGUMENTS ` (with the space), so the heading must match. Base it on `git log <last-tag>..HEAD` and the merged pull requests. Keep the "Not signed" and known-limitations parts correct.
   - `README.md` where it names versions or packages, and `docs/status.md` only if Now, Next or Open changed. The status file has no release table; the Releases page and `RELEASE_NOTES.md` are the record.
3. **Check locally:** `.\scripts\build.ps1` (desktop target of this host; Linux and Android are covered by CI), exit code 0.
4. **Commit, push and open the pull request.** Wait for all checks. **Owner** says when they passed. Merge with a regular merge commit (**owner**).
5. **Dry run:** `gh workflow run release.yml --ref main`, watch it, download the `release-preview` artifact, and check that it holds `GlyphDraft-$ARGUMENTS-windows-x64.zip`, `GlyphDraft-$ARGUMENTS-linux-x64.tar.gz`, `GlyphDraft-$ARGUMENTS-android.apk` and one `SHA256SUMS.txt` (`sha256sum -c` OK), that Linux executables keep their executable bit, and that `notes.md` is the new section. No release is created by a dry run.
6. **Owner pushes the tag** from a clean, up to date `main`: `git tag v$ARGUMENTS && git push origin v$ARGUMENTS`. Give those exact commands; do not run them. If a job fails, look for a real error first; a flaky step is re-run with `gh run rerun <id> --failed`.
7. **Check the draft:** `gh release view v$ARGUMENTS` shows a draft with 4 assets and the notes. **Owner** reviews it on the releases page and presses Publish.
8. **Verify the public release:** download the assets into a new empty folder, `sha256sum -c SHA256SUMS.txt`, check executable bits, start each package on its OS. On Windows and Linux confirm that the `logs` folder appears in the data folder. The APK (on a device or emulator) is not debuggable and `adb root` is refused, so its data folder cannot be listed: install it, and check that `adb shell dumpsys package com.glyphdraft.app` shows the expected `versionCode` and `versionName`, that the process stays alive without a crash, and that `adb logcat -d -s GlyphDraft:I` shows `engine self-test: ok` and `tesseract self-test: ok`, as `scripts/smoke-android.sh` does. Put a `timeout` on every `adb` call. Delete the temporary folder.
9. **Close out:** do not open a record-only pull request. If the check in step 8 found a problem, open an issue for it. Hashes live in `SHA256SUMS.txt` on the release page.
