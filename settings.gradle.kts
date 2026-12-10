// A repository that answers with an error (429, 5xx) ends the resolution: Gradle does not ask the next one, and only
// "not found" moves on. Maven Central throttles CI runners, so its mirror comes first, and Maven Central itself is
// asked only for what the mirror does not have.
pluginManagement {
    repositories {
        google()
        maven(providers.gradleProperty("mavenCentralMirror")) { name = "MavenCentralMirror" }
        // Before Maven Central: a plugin that only the portal has must not depend on Maven Central's answer.
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven(providers.gradleProperty("mavenCentralMirror")) { name = "MavenCentralMirror" }
        mavenCentral()
    }
}

rootProject.name = "GlyphDraft"

include(":core", ":ui", ":engine", ":desktopApp", ":androidApp")
