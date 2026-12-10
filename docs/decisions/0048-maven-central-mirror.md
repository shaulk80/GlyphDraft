# 0048: Builds ask Google's mirror of Maven Central first

Date: 2026-12-10. Status: proposed (#129; the owner accepts by merging the pull request). Follows #15.

- **Problem.** `build-android` on `main` could not resolve the Kotlin plugin, and the retry 30 s later failed the same way. #15 was the same kind of failure, with `429 Too Many Requests` from Maven Central.
- **How Gradle behaves** (checked with a local fake repository). A repository that answers 429 is asked six times (about 31 s, the time of the failed retry), and then the resolution ends: the next repository is not asked. Only "not found" moves on. For a plugin Gradle prints `could not resolve plugin artifact`, and the server's answer only with `--info`.

## Decision

1. `https://maven-central.storage-download.googleapis.com/maven2/` (Google's copy of Maven Central) comes before `mavenCentral()`, for plugins and for dependencies. Maven Central is asked only for what the mirror answers "not found" to. The address is in `gradle.properties`.
2. For plugins the plugin portal comes before `mavenCentral()`, so a plugin that only the portal has does not depend on Maven Central.
3. The one retry of `Invoke-Gradle` runs with `--info`, so a second failure names the server and its answer.

## Not covered

- The CI log does not say which server failed on 2026-12-10. If it was not Maven Central, this change does not prevent it; the next log says which one it was.
- A mirror that answers with an error ends the resolution too. No second retry was added: a flaky check gets one.
