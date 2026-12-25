package com.glyphdraft.engine.keys

import com.glyphdraft.core.ApiKeyProblem
import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.AclFileAttributeView
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermission
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest

class FileApiKeyStoreTest {
    private val folder: Path = Files.createTempDirectory("glyphdraft-keys")
    private val file = folder.resolve("keys.properties")
    private val log = folder.resolve("log.txt")

    private fun store(protection: KeyProtection = OwnerOnlyKeyProtection(FileLog(log))) =
        FileApiKeyStore(file, protection, FileLog(log), Dispatchers.Unconfined)

    @Test
    fun eachReaderKeepsItsOwnKeyUntilItIsRemoved() =
        runTest {
            assertEquals(Outcome.Success(null), store().load("first"))

            assertIs<Outcome.Success<Unit>>(store().save("first", "  key-1\n"))
            assertIs<Outcome.Success<Unit>>(store().save("second", "key-2"))
            assertIs<Outcome.Success<Unit>>(store().save("first", "key-3"))

            assertEquals(Outcome.Success("key-3"), store().load("first"))
            assertEquals(Outcome.Success("key-2"), store().load("second"))

            assertIs<Outcome.Success<Unit>>(store().remove("first"))
            assertIs<Outcome.Success<Unit>>(store().remove("never saved"))

            assertEquals(Outcome.Success(null), store().load("first"))
            assertEquals(Outcome.Success("key-2"), store().load("second"))
            assertTrue(Files.notExists(folder.resolve("keys.properties.tmp")))
        }

    @Test
    fun theKeyFileCanBeReadByItsOwnerOnly() =
        runTest {
            store().save("first", "key-1")

            val posix = Files.getFileAttributeView(file, PosixFileAttributeView::class.java)
            if (posix != null) {
                assertEquals(setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE), posix.readAttributes().permissions())
            } else {
                val view = Files.getFileAttributeView(file, AclFileAttributeView::class.java)
                val user = file.fileSystem.userPrincipalLookupService.lookupPrincipalByName(System.getProperty("user.name"))
                val allowed = view.acl.map { it.principal() }.toSet()
                assertTrue(allowed.isNotEmpty())
                assertTrue(setOf(view.owner, user).containsAll(allowed), "allowed: $allowed")
            }
        }

    @Test
    fun theFileHoldsTheKeyAsTheProtectionSealsIt() =
        runTest {
            val protected = store(ReversingProtection())

            protected.save("first", "key-1")

            assertFalse("key-1" in Files.readAllBytes(file).toString(Charsets.UTF_8))
            assertEquals(Outcome.Success("key-1"), protected.load("first"))
        }

    @Test
    fun aBlankKeyIsRefusedAndTheEarlierOneStays() =
        runTest {
            store().save("first", "key-1")

            for (blank in listOf("", "   ", "\n")) {
                assertEquals(Outcome.Failure(ApiKeyProblem.Empty), store().save("first", blank))
            }

            assertEquals(Outcome.Success("key-1"), store().load("first"))
        }

    @Test
    fun aFailedProtectionIsReportedAndChangesNothing() =
        runTest {
            store(ReversingProtection()).save("first", "old-key")
            val cases =
                listOf(
                    ReversingProtection(restrictFails = true) to ApiKeyProblem.NotSaved,
                    ReversingProtection(sealFails = true) to ApiKeyProblem.NotSaved,
                )

            for ((protection, problem) in cases) {
                val outcome = store(protection).save("first", "new-key")

                assertEquals(problem, assertIs<Outcome.Failure>(outcome).problem)
                assertEquals(Outcome.Success("old-key"), store(ReversingProtection()).load("first"))
                assertTrue(Files.notExists(folder.resolve("keys.properties.tmp")))
            }

            val unopened = store(ReversingProtection(openFails = true)).load("first")

            assertEquals(ApiKeyProblem.Unreadable, assertIs<Outcome.Failure>(unopened).problem)
            assertFalse("new-key" in Files.readAllBytes(log).toString(Charsets.UTF_8))
        }

    @Test
    fun keysOfAnEarlierVersionAreSealedOnceAllTogether() =
        runTest {
            Files.write(file, "first=clear-1\nsecond=clear-2\n".toByteArray())
            assertIs<Outcome.Success<Unit>>(store(MarkingProtection()).save("third", "key-3"))

            assertIs<Outcome.Success<Unit>>(store(MarkingProtection()).sealStored())

            val sealed = Files.readAllBytes(file).toString(Charsets.UTF_8)
            assertFalse("clear-" in sealed, sealed)
            for ((reader, key) in listOf("first" to "clear-1", "second" to "clear-2", "third" to "key-3")) {
                assertEquals(Outcome.Success(key), store(MarkingProtection()).load(reader))
            }

            assertIs<Outcome.Success<Unit>>(store(MarkingProtection()).sealStored())
            assertEquals(sealed, Files.readAllBytes(file).toString(Charsets.UTF_8), "nothing is left to seal, so nothing is written")
        }

    @Test
    fun keysThatCannotBeSealedStayAsTheyWere() =
        runTest {
            val earlier = "first=clear-1\nsecond=clear-2\n"
            Files.write(file, earlier.toByteArray())
            val failing = listOf(MarkingProtection(sealFails = true), MarkingProtection(restrictFails = true))

            for (protection in failing) {
                assertIs<Outcome.Failure>(store(protection).sealStored())

                assertEquals(earlier, Files.readAllBytes(file).toString(Charsets.UTF_8))
                assertEquals(Outcome.Success("clear-1"), store(protection).load("first"))
            }
        }

    @Test
    fun withoutAKeyFileThereIsNothingToSeal() =
        runTest {
            assertIs<Outcome.Success<Unit>>(store(MarkingProtection()).sealStored())

            assertTrue(Files.notExists(file))
        }

    @Test
    fun aFileThatCannotBeReadOrWrittenIsAFailure() =
        runTest {
            val blocker = folder.resolve("not-a-folder")
            Files.write(blocker, byteArrayOf(1))
            val unwritable = FileApiKeyStore(blocker.resolve("keys.properties"), ReversingProtection(), FileLog(log), Dispatchers.Unconfined)
            assertIs<Outcome.Failure>(unwritable.save("first", "key-1"))

            Files.write(file, "first=\\uZZZZ\n".toByteArray())
            assertIs<Outcome.Failure>(store().load("first"))
            assertIs<Outcome.Failure>(store().save("first", "key-1"))
            assertIs<Outcome.Failure>(store().remove("first"))
            assertIs<Outcome.Failure>(store().sealStored())
        }

    /** Stores a key backwards after a mark; a value without the mark is a key in the clear, as earlier versions stored it. */
    private class MarkingProtection(
        restrictFails: Boolean = false,
        sealFails: Boolean = false,
        private val reversing: KeyProtection = ReversingProtection(restrictFails, sealFails),
    ) : KeyProtection by reversing {
        override fun isSealed(stored: String): Boolean = stored.startsWith(MARK)

        override fun seal(key: String): Outcome<String> =
            when (val sealed = reversing.seal(key)) {
                is Outcome.Failure -> sealed
                is Outcome.Success -> Outcome.Success(MARK + sealed.value)
            }

        override fun open(stored: String): Outcome<String> {
            if (!isSealed(stored)) {
                return Outcome.Success(stored)
            }

            return reversing.open(stored.removePrefix(MARK))
        }

        private companion object {
            const val MARK = "sealed:"
        }
    }

    /** Stores a key backwards; each step can be made to fail. */
    private class ReversingProtection(
        private val restrictFails: Boolean = false,
        private val sealFails: Boolean = false,
        private val openFails: Boolean = false,
    ) : KeyProtection {
        override fun restrict(file: Path): Outcome<Unit> = unless(restrictFails, Unit)

        override fun seal(key: String): Outcome<String> = unless(sealFails, key.reversed())

        override fun open(stored: String): Outcome<String> = unless(openFails, stored.reversed())

        private fun <T> unless(fails: Boolean, value: T): Outcome<T> {
            if (fails) {
                return Outcome.Failure("made to fail")
            }

            return Outcome.Success(value)
        }
    }
}
