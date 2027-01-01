pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
    // The same versions as the product, so that the figures are comparable.
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}

// Stand-alone throw-away build for M14 task 2; not part of the product build.
// Run from the repository root: see docs/spikes/m14-live-text.md.
rootProject.name = "live-speech-spike"
