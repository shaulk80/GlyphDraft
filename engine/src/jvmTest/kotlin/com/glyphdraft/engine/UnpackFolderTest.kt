package com.glyphdraft.engine

import com.glyphdraft.core.Outcome
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UnpackFolderTest {
    private val parent: Path = Files.createTempDirectory("glyphdraft-unpack")

    private val cases: List<Pair<String, (Path) -> Outcome<Path>>> =
        listOf(
            JavaCppNativeLibraries.CACHE_PROPERTY to JavaCppNativeLibraries::prepare,
            JnaNativeLibraries.FOLDER_PROPERTY to JnaNativeLibraries::prepare,
        )

    @Test
    fun theFolderIsMadeAndNamedInTheProperty() {
        for ((property, prepare) in cases) {
            val target = parent.resolve(property).resolve("natives")

            keeping(property) {
                assertEquals(Outcome.Success(target), prepare(target))
                assertTrue(Files.isDirectory(target), property)
                assertEquals(target.toAbsolutePath().toString(), System.getProperty(property))
            }
        }
    }

    @Test
    fun aFolderThatCannotBeMadeIsAFailureAndLeavesTheProperty() {
        val blocker = parent.resolve("not-a-folder")
        Files.write(blocker, byteArrayOf(1))

        for ((property, prepare) in cases) {
            keeping(property) {
                val before = System.getProperty(property)
                assertIs<Outcome.Failure>(prepare(blocker.resolve("natives")), property)
                assertEquals(before, System.getProperty(property))
            }
        }
    }

    /** Runs [check] and puts [property] back as it was, because other tests load the libraries too. */
    private fun keeping(property: String, check: () -> Unit) {
        val previous = System.getProperty(property)
        try {
            check()
        } finally {
            if (previous == null) {
                System.clearProperty(property)
            } else {
                System.setProperty(property, previous)
            }
        }
    }
}
