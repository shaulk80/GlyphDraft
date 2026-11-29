plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

// The spike runs the product's own pipeline with other models, so it compiles the product sources as they are, and the
// few test helpers that score a reading.
val repository = rootDir.parentFile.parentFile
val testHelpers =
    tasks.register<Sync>("testHelpers") {
        from(repository.resolve("engine/src/jvmTest/kotlin/com/glyphdraft/engine")) {
            include("ocr/Cer.kt", "ocr/TestModels.kt", "ocr/handwriting/HandwritingPages.kt", "ocr/handwriting/HandwritingScore.kt")
        }
        into(layout.buildDirectory.dir("testHelpers"))
    }

kotlin {
    jvmToolchain(21)
    sourceSets.main {
        listOf("core/src/commonMain", "engine/src/commonMain", "engine/src/jvmAndAndroidMain", "engine/src/jvmMain")
            .forEach { kotlin.srcDir(repository.resolve("$it/kotlin")) }
        kotlin.srcDir(testHelpers)
    }
}

dependencies {
    implementation(libs.coroutines.core)
    implementation(libs.onnxruntime.jvm)
    implementation(libs.tesseract)
    implementation(libs.leptonica)
    implementation(libs.kotlin.test)
    // Tesseract natives for the app's own engine (`auto`); the spike's figures come from Windows only.
    listOf(libs.javacpp, libs.tesseract, libs.leptonica).forEach { runtimeOnly("${it.get()}:windows-x86_64") }
}

application {
    mainClass.set("spike.MainKt")
    // A small heap, so that the peak memory of a run says something about the models.
    applicationDefaultJvmArgs = listOf("-Xmx384m", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}
