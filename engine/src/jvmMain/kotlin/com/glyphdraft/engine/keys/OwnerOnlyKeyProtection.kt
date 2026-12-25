package com.glyphdraft.engine.keys

import com.glyphdraft.core.Outcome
import com.glyphdraft.engine.log.FileLog
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.AclEntry
import java.nio.file.attribute.AclEntryPermission
import java.nio.file.attribute.AclEntryType
import java.nio.file.attribute.AclFileAttributeView
import java.nio.file.attribute.PosixFileAttributeView
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.UserPrincipal

/**
 * [KeyProtection] by the file alone, for Linux: the key is stored as it is, in a file that only its owner can read
 * (`rw-------` on Linux, an access list of the owner and the current user on Windows). It is not encrypted: a program
 * that runs as the user can read it. On Windows [DpapiKeyProtection] adds the encryption. A folder on a file system
 * without file permissions (FAT, for one) takes no key.
 */
class OwnerOnlyKeyProtection(private val log: FileLog) : KeyProtection {
    override fun restrict(file: Path): Outcome<Unit> =
        try {
            val posix = Files.getFileAttributeView(file, PosixFileAttributeView::class.java)
            if (posix != null) {
                posix.setPermissions(setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE))
                Outcome.Success(Unit)
            } else {
                restrictByAccessList(file)
            }
        } catch (e: IOException) {
            Outcome.Failure("Cannot make $file readable by its owner only: ${e.message}", e)
        }

    override fun seal(key: String): Outcome<String> = Outcome.Success(key)

    override fun open(stored: String): Outcome<String> = Outcome.Success(stored)

    private fun restrictByAccessList(file: Path): Outcome<Unit> {
        val view =
            Files.getFileAttributeView(file, AclFileAttributeView::class.java)
                ?: return Outcome.Failure("The file system of $file cannot keep a file private.")

        // The owner of a file that an elevated process made is the Administrators group, which the same user without
        // elevation is not counted in; so the user is named too.
        val allowed = listOfNotNull(view.owner, currentUser(file)).distinct()
        view.acl = allowed.map { allowEverything(it) }
        return Outcome.Success(Unit)
    }

    /** Null when the system cannot look the name up (a domain account, for one): the owner alone is allowed then. */
    private fun currentUser(file: Path): UserPrincipal? =
        try {
            file.fileSystem.userPrincipalLookupService.lookupPrincipalByName(System.getProperty("user.name"))
        } catch (e: IOException) {
            log.error("The file system does not know the current user", e)
            null
        }

    private fun allowEverything(principal: UserPrincipal): AclEntry =
        AclEntry
            .newBuilder()
            .setType(AclEntryType.ALLOW)
            .setPrincipal(principal)
            .setPermissions(AclEntryPermission.entries.toSet())
            .build()
}
