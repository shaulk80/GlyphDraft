plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(21)
    // The product's own sources, compiled into this module: the spike measures them and may use what is internal.
    sourceSets.main {
        kotlin.srcDirs(
            "../../core/src/commonMain/kotlin",
            "../../engine/src/commonMain/kotlin",
            "../../engine/src/jvmAndAndroidMain/kotlin",
            "../../engine/src/jvmMain/kotlin",
            layout.buildDirectory.dir("score"),
        )
    }
}

// The error measure of the product's speech tests.
val scoreSource =
    tasks.register<Copy>("scoreSource") {
        from("../../engine/src/jvmTest/kotlin/com/glyphdraft/engine/speech/SpeechScore.kt")
        into(layout.buildDirectory.dir("score"))
    }

tasks.named("compileKotlin") {
    dependsOn(scoreSource)
}

dependencies {
    implementation(libs.coroutines.core)
    implementation(libs.onnxruntime.jvm)
    implementation(libs.tesseract)
    implementation(libs.leptonica)
    implementation(libs.javamp3)
    implementation(libs.jna.platform)
}

application {
    mainClass.set("spike.MainKt")
    applicationDefaultJvmArgs = listOf("-Xmx768m", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}
