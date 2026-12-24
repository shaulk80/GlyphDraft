import javax.inject.Inject

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

val prepareStrings =
    tasks.register<PrepareStrings>("prepareStrings") {
        source = layout.projectDirectory.dir("src/commonMain/composeResources")
        resources = layout.buildDirectory.dir("strings/resources")
        code = layout.buildDirectory.dir("strings/kotlin")
    }

compose.resources {
    packageOfResClass = "com.glyphdraft.ui.resources"
    // The camera screen of the Android app takes its texts from here, too: a language is one file.
    publicResClass = true
    customDirectory("commonMain", prepareStrings.flatMap { it.resources })
}

kotlin {
    jvmToolchain(21)
    jvm()
    android {
        namespace = "com.glyphdraft.ui"
        compileSdk = 37
        minSdk = 26
        // Without it the string resources (composeResources/) are not packaged into the APK.
        androidResources { enable = true }
        withHostTest {}
    }

    applyDefaultHierarchyTemplate()

    sourceSets {
        // `java.util.Locale` is the same on both targets, so the code that sets it is shared.
        val jvmAndAndroidMain = create("jvmAndAndroidMain") { dependsOn(commonMain.get()) }
        jvmMain.get().dependsOn(jvmAndAndroidMain)
        androidMain.get().dependsOn(jvmAndAndroidMain)
        commonMain {
            kotlin.srcDir(prepareStrings.flatMap { it.code })
        }
        commonMain.dependencies {
            api(project(":core"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.material3)
            implementation(libs.compose.resources)
        }
        jvmTest.dependencies {
            implementation(libs.compose.ui.test)
            implementation(compose.desktop.currentOs)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.coroutines.test)
        }
    }
}

/**
 * Prepares the string files for the resource library. Android before 15 calls Hebrew `iw` and the library matches the
 * code as it is, so the Hebrew file is packaged under both codes. Also writes the list of the app's languages from the
 * files that are there, so that a new language needs nothing but its file.
 */
abstract class PrepareStrings : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: DirectoryProperty

    @get:OutputDirectory
    abstract val resources: DirectoryProperty

    @get:OutputDirectory
    abstract val code: DirectoryProperty

    @get:Inject
    abstract val files: FileSystemOperations

    @TaskAction
    fun prepare() {
        val from = source.get()
        files.sync {
            from(from)
            from(from.dir("values-he")) {
                into("values-iw")
            }
            into(resources)
        }
        writeLanguages()
    }

    private fun writeLanguages() {
        val folders = source.get().asFile.listFiles { file -> file.name == "values" || file.name.startsWith("values-") }
        val languages = folders.orEmpty().map { it.name.substringAfter('-', "en") to ownName(it.resolve("strings.xml")) }
        // English comes first, as the one for an unknown code; the others by their own names, so Latin before Cyrillic
        // before Hebrew.
        val entries =
            languages
                .sortedWith(compareBy({ it.first != "en" }, { it.second }))
                .joinToString("") { (code, name) -> "        AppLanguage(\"$code\", \"$name\"),\n" }
        val target = code.get().file("com/glyphdraft/ui/AppLanguages.kt").asFile
        target.parentFile.mkdirs()
        target.writeText("package com.glyphdraft.ui\n\ninternal val APP_LANGUAGES =\n    listOf(\n$entries    )\n")
    }

    /** Throws: a task has no other way to fail the build, and a language without a name could not be chosen. */
    private fun ownName(strings: File): String =
        Regex("""<string name="language_name">([^<"\\$]+)</string>""").find(strings.readText())?.groupValues?.get(1)
            ?: throw GradleException("$strings has no plain 'language_name' string")
}
