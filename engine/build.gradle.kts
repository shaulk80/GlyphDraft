import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
}

kotlin {
    jvmToolchain(21)
    jvm()
    android {
        namespace = "com.glyphdraft.engine"
        compileSdk = 37
        minSdk = 26
        withHostTest {}
    }

    // ONNX Runtime has the same Java API on both targets (JVM jar, Android AAR), so the code that uses it is shared
    // by jvm and android in one source set; only the dependency differs.
    applyDefaultHierarchyTemplate {
        common {
            group("jvmAndAndroid") {
                withJvm()
                // withAndroidTarget() does not match the com.android.kotlin.multiplatform.library plugin.
                withCompilations { it.platformType == KotlinPlatformType.androidJvm }
            }
        }
    }

    // The fixture tests with the real models run only when these variables are set (scripts/build.ps1 sets the first
    // one on CI). They are task inputs, so a run with models is never replaced by a cached run without them. So are the
    // fixtures: they sit outside the source sets, and a changed page or text has to run the tests again.
    tasks.withType<Test>().configureEach {
        inputs.property("networkTests", providers.environmentVariable("GLYPHDRAFT_NETWORK_TESTS").orElse(""))
        inputs.property("modelsDirectory", providers.environmentVariable("GLYPHDRAFT_MODELS_DIR").orElse(""))
        // RealAnthropicReadTest (paid calls); the API key itself is not an input.
        inputs.property("onlineTests", providers.environmentVariable("GLYPHDRAFT_ONLINE_TESTS").orElse(""))
        inputs.property("onlinePages", providers.environmentVariable("GLYPHDRAFT_ONLINE_PAGES").orElse(""))
        inputs.property("onlineCorrect", providers.environmentVariable("GLYPHDRAFT_ONLINE_CORRECT").orElse(""))
        inputs.property("onlineModel", providers.environmentVariable("GLYPHDRAFT_ONLINE_MODEL").orElse(""))
        inputs.property("onlineSet", providers.environmentVariable("GLYPHDRAFT_ONLINE_SET").orElse(""))
        inputs.property("onlinePairs", providers.environmentVariable("GLYPHDRAFT_ONLINE_PAIRS").orElse(""))
        inputs.property("onlineRecorder", providers.environmentVariable("GLYPHDRAFT_ONLINE_RECORDER_PORT").orElse(""))
        inputs.property("onlineSpeech", providers.environmentVariable("GLYPHDRAFT_ONLINE_SPEECH").orElse(""))
        inputs.dir("src/test/resources/fixtures").withPropertyName("fixtures").withPathSensitivity(PathSensitivity.RELATIVE)
        // The folder of private speech recordings (fixtures/speech/README.md).
        inputs.property("privateSpeech", providers.environmentVariable("GLYPHDRAFT_PRIVATE_SPEECH_DIR").orElse(""))
        // LongSpeechTest (by hand).
        inputs.property("longSpeech", providers.environmentVariable("GLYPHDRAFT_LONG_SPEECH").orElse(""))
        inputs.property("failingSpeech", providers.environmentVariable("GLYPHDRAFT_FAILING_SPEECH").orElse(""))
        inputs.property("longSpeechModel", providers.environmentVariable("GLYPHDRAFT_LONG_SPEECH_MODEL").orElse(""))
        // LiveSpeechBaselineTest (its long files, by hand).
        for (name in listOf("", "_MODEL", "_SLOWER", "_STAYS")) {
            inputs.property("liveSpeech$name", providers.environmentVariable("GLYPHDRAFT_LIVE_SPEECH$name").orElse(""))
        }
        // RealMicrophoneTest (by hand): opens the microphone of this computer.
        inputs.property("microphoneSeconds", providers.environmentVariable("GLYPHDRAFT_MICROPHONE_SECONDS").orElse(""))
    }
    // What a test asked a real server for again (NetworkRetry) shows in the log of a green run, too.
    tasks.withType<Test>().configureEach {
        addTestOutputListener { _, event ->
            if (event.message.startsWith("RETRY:")) {
                logger.lifecycle(event.message.trim())
            }
        }
    }
    // The handwriting and speech baseline and translation tests write their tables here
    // (scripts/build.ps1 prints them). Declared as outputs, so that a run taken from the build cache brings them.
    tasks.withType<Test>().matching { it.name == "jvmTest" }.configureEach {
        outputs.dir(layout.buildDirectory.dir("reports/handwriting")).withPropertyName("handwritingReport")
        outputs.dir(layout.buildDirectory.dir("reports/speech")).withPropertyName("speechReport")
    }

    sourceSets {
        commonMain.dependencies {
            api(project(":core"))
        }
        // The JavaCPP presets (Tesseract, Leptonica) have the same Java API on both targets as well. Their native
        // libraries are classifier jars chosen by the app that is built (desktopApp: host OS; androidApp: ABIs).
        jvmMain.dependencies {
            api(libs.onnxruntime.jvm)
            api(libs.tesseract)
            api(libs.leptonica)
            // MP3 on the desktop (decision 0032); Android has its own decoders.
            implementation(libs.javamp3)
            // DPAPI for the stored API keys on Windows (decision 0069); the desktop app has it already, through FileKit.
            implementation(libs.jna.platform)
        }
        androidMain.dependencies {
            api(libs.onnxruntime.android)
            api(libs.tesseract)
            api(libs.leptonica)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.coroutines.test)
        }
        jvmTest.dependencies {
            val platform = rootProject.extra["javacppHostPlatform"]
            runtimeOnly("${libs.javacpp.get()}:$platform")
            runtimeOnly("${libs.tesseract.get()}:$platform")
            runtimeOnly("${libs.leptonica.get()}:$platform")
        }
    }
}
