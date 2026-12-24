plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.glyphdraft.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.glyphdraft.app"
        minSdk = 26
        targetSdk = 37
        val appVersion = providers.gradleProperty("appVersion").get()
        // Android refuses to install a lower code over a higher one, so the code grows with the version (0.3.0 is 300).
        versionCode = versionCodeOf(appVersion)
        versionName = appVersion
        // ONNX Runtime ships four ABIs (about 15 MB each); phones are arm64, the emulator on x86_64 PCs is x86_64.
        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    packaging {
        resources {
            // The JavaCPP jars carry GraalVM native-image metadata with the same path in each; Android does not use it.
            excludes += "META-INF/native-image/**"
            // The same jars also carry C headers, CMake and pkg-config files under lib/<abi>/. The installer extracts
            // everything under lib/<abi>/ as a native library and rejects the APK ("Failed to extract native libraries").
            excludes += listOf("lib/*/include/**", "lib/*/lib/**", "lib/*/tesseract", "lib/*/tesseract/**", "lib/*/share/**")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    // The release key (decision 0002) is never in the repo. CI decodes it from a secret on release runs and sets these
    // variables; without all four the release APK is signed with the debug key, which is fine for builds nobody updates from.
    val releaseKey = ReleaseKey.fromEnvironment { providers.environmentVariable(it).orNull }
    if (releaseKey == null) {
        logger.lifecycle("androidApp: no release key in the environment, the release APK is signed with the debug key")
    }

    signingConfigs {
        if (releaseKey != null) {
            create("release") {
                storeFile = file(releaseKey.file)
                storePassword = releaseKey.storePassword
                keyAlias = releaseKey.alias
                keyPassword = releaseKey.keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName(if (releaseKey != null) "release" else "debug")
        }
    }
}

/**
 * The Android `versionCode` of an `appVersion` such as `0.3.0`: major * 10000 + minor * 100 + patch. Minor and patch
 * must stay below 100. (A suffix such as `-rc1` is not allowed: the Windows packaging rejects it too.) A version that
 * does not fit stops the build: Gradle configuration has no result channel, and a wrong code would let an older
 * release replace a newer one.
 */
fun versionCodeOf(appVersion: String): Int {
    val match = Regex("""^(\d+)\.(\d+)\.(\d+)$""").matchEntire(appVersion)
    val numbers = match?.groupValues?.drop(1)?.map { it.toInt() }
    if (numbers == null || numbers[1] > 99 || numbers[2] > 99) {
        throw GradleException("appVersion '$appVersion' in gradle.properties must look like 1.2.3, with minor and patch below 100")
    }
    return numbers[0] * 10000 + numbers[1] * 100 + numbers[2]
}

/** The four variables that describe the release keystore. */
class ReleaseKey(val file: String, val storePassword: String, val alias: String, val keyPassword: String) {
    companion object {
        fun fromEnvironment(read: (String) -> String?): ReleaseKey? {
            val file = read("GLYPHDRAFT_KEYSTORE_FILE")
            val storePassword = read("GLYPHDRAFT_KEYSTORE_PASSWORD")
            val alias = read("GLYPHDRAFT_KEY_ALIAS")
            val keyPassword = read("GLYPHDRAFT_KEY_PASSWORD")
            if (file == null || storePassword == null || alias == null || keyPassword == null) {
                return null
            }
            return ReleaseKey(file, storePassword, alias, keyPassword)
        }
    }
}

dependencies {
    implementation(project(":ui"))
    implementation(project(":engine"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // The camera screen (decision 0043); `checkLicense` sees these now that they are not debug-only.
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    // The camera screen is Compose: `ui` keeps these to itself.
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.compose.resources)
    // Native libraries of the JavaCPP presets, one jar per ABI of the filter above.
    for (platform in listOf("android-arm64", "android-x86_64")) {
        runtimeOnly("${libs.javacpp.get()}:$platform")
        runtimeOnly("${libs.tesseract.get()}:$platform")
        runtimeOnly("${libs.leptonica.get()}:$platform")
    }
}
