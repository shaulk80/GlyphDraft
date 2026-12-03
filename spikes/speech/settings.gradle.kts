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

// Stand-alone throw-away build for M5 task 3; not part of the product build.
// Run from the repository root: see docs/spikes/m5-speech.md.
rootProject.name = "speech-spike"
