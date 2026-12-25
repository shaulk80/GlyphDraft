package com.glyphdraft.engine.keys

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import java.nio.file.Files
import java.nio.file.Path
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

/** The real DPAPI, so what seals and opens is checked on Windows only. */
class DpapiKeyProtectionTest {
    private val folder: Path = Files.createTempDirectory("glyphdraft-dpapi")
    private val file = folder.resolve("keys.properties")
    private val log = FileLog(folder.resolve("log.txt"))
    private val protection = DpapiKeyProtection(OwnerOnlyKeyProtection(log))

    @Test
    fun onlyWindowsEncrypts() {
        val cases = listOf("Windows 10" to true, "Windows 11" to true, "Linux" to false)

        for ((system, encrypts) in cases) {
            assertEquals(encrypts, desktopKeyProtection(log, system) is DpapiKeyProtection, system)
        }
    }

    @Test
    fun aKeyInTheClearIsOpenedAsItIs() {
        assertFalse(protection.isSealed(KEY))
        assertEquals(Outcome.Success(KEY), protection.open(KEY))
    }

    @Test
    fun aSealedKeyHidesTheKeyAndOpensAgain() =
        onWindows {
            for (key in listOf(KEY, "ключ-מפתח", "x".repeat(5000))) {
                val sealed = seal(key)

                assertTrue(protection.isSealed(sealed))
                assertFalse(key in sealed)
                assertEquals(Outcome.Success(key), protection.open(sealed))
            }
        }

    @Test
    fun aValueThatCannotBeDecryptedIsAFailure() =
        onWindows {
            val blob = Base64.getDecoder().decode(seal(KEY).removePrefix(MARK))
            val cases =
                mapOf(
                    // What another account or computer sees: the master key that the value names is not there.
                    "unknown master key" to encoded(blob.changedAt(MASTER_KEY_ID)),
                    "changed at its end" to encoded(blob.changedAt(blob.size - 1)),
                    "cut" to encoded(blob.copyOf(blob.size / 2)),
                    "empty" to MARK,
                    "not Base64" to "$MARK***",
                )

            for ((name, stored) in cases) {
                val failure = assertIs<Outcome.Failure>(protection.open(stored), name)
                assertFalse(KEY in failure.message, name)
            }
        }

    @Test
    fun keysOfAnEarlierVersionAreEncryptedInTheFileAndStayUsable() =
        onWindows {
            Files.write(file, "first=$KEY\nsecond=$KEY-2\n".toByteArray())

            assertIs<Outcome.Success<Unit>>(store().sealStored())

            assertFalse(KEY in fileText())
            assertEquals(Outcome.Success(KEY), store().load("first"))
            assertEquals(Outcome.Success("$KEY-2"), store().load("second"))
        }

    @Test
    fun aKeyThatCannotBeDecryptedStaysInTheFileUntilItIsEnteredAgain() =
        onWindows {
            val blob = Base64.getDecoder().decode(seal(KEY).removePrefix(MARK))
            Files.write(file, "first=${encoded(blob.changedAt(MASTER_KEY_ID))}\n".toByteArray())
            val before = fileText()

            assertIs<Outcome.Success<Unit>>(store().sealStored())
            assertEquals(ApiKeyProblem.Unreadable, assertIs<Outcome.Failure>(store().load("first")).problem)
            assertEquals(before, fileText())

            assertIs<Outcome.Success<Unit>>(store().save("first", "new-key"))
            assertEquals(Outcome.Success("new-key"), store().load("first"))
        }

    private fun store() = FileApiKeyStore(file, protection, log, Dispatchers.Unconfined)

    private fun seal(key: String): String = assertIs<Outcome.Success<String>>(protection.seal(key)).value

    private fun encoded(blob: ByteArray): String = MARK + Base64.getEncoder().encodeToString(blob)

    private fun ByteArray.changedAt(index: Int): ByteArray = copyOf().also { it[index] = (it[index].toInt() xor 1).toByte() }

    private fun fileText(): String = Files.readAllBytes(file).toString(Charsets.UTF_8)

    private fun onWindows(check: suspend () -> Unit) {
        if (!System.getProperty("os.name").startsWith("Windows")) {
            return
        }

        runTest { check() }
    }

    private companion object {
        const val KEY = "sk-test-0123456789"
        const val MARK = "dpapi:"

        /** Where a DPAPI value holds the id of the user's master key: after its version and the id of its provider. */
        const val MASTER_KEY_ID = 24
    }
}
