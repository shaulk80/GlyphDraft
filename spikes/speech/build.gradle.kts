plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(libs.onnxruntime.jvm)
    implementation("com.google.code.gson:gson:2.11.0")
}

application {
    mainClass.set("spike.MainKt")
    // A small heap, so that the peak memory of a run says something about the models.
    applicationDefaultJvmArgs = listOf("-Xmx256m", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")
}

// The classes the spike needs besides ONNX Runtime (which Android takes from its own AAR), for the emulator run.
tasks.register<Sync>("deviceJars") {
    from(tasks.named("jar"))
    from(configurations.runtimeClasspath.map { classpath -> classpath.filterNot { it.name.startsWith("onnxruntime") } })
    into(layout.buildDirectory.dir("deviceJars"))
}
