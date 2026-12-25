package com.glyphdraft.engine.keys

import com.glyphdraft.core.Outcome
import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.Win32Exception
import com.sun.jna.platform.win32.WinCrypt
import java.nio.file.Path
import java.util.Base64

/**
 * [KeyProtection] for Windows: the key is encrypted with DPAPI for the current Windows user, in a file that [files]
 * keeps to its owner. A copy of the file is of no use on another computer or account; a program that runs as the user
 * can still have the key decrypted.
 *
 * A sealed value starts with [MARK]. One without it was stored in the clear by a version up to 0.11 and is opened as it is.
 */
class DpapiKeyProtection(private val files: KeyProtection) : KeyProtection {
    override fun restrict(file: Path): Outcome<Unit> = files.restrict(file)

    override fun isSealed(stored: String): Boolean = stored.startsWith(MARK)

    override fun seal(key: String): Outcome<String> =
        withDpapi {
            val sealed = Crypt32Util.cryptProtectData(key.toByteArray(Charsets.UTF_8), WinCrypt.CRYPTPROTECT_UI_FORBIDDEN)
            MARK + Base64.getEncoder().encodeToString(sealed)
        }

    override fun open(stored: String): Outcome<String> {
        if (!isSealed(stored)) {
            return Outcome.Success(stored)
        }

        return withDpapi {
            val sealed = Base64.getDecoder().decode(stored.removePrefix(MARK))
            String(Crypt32Util.cryptUnprotectData(sealed, WinCrypt.CRYPTPROTECT_UI_FORBIDDEN), Charsets.UTF_8)
        }
    }

    /** The failures of DPAPI, of a damaged value and of loading JNA, as outcomes. */
    private fun withDpapi(action: () -> String): Outcome<String> =
        try {
            Outcome.Success(action())
        } catch (e: Win32Exception) {
            failure(e)
        } catch (e: IllegalArgumentException) {
            // The value is not Base64.
            failure(e)
        } catch (e: LinkageError) {
            // JNA could not unpack or load its library.
            failure(e)
        }

    private fun failure(e: Throwable): Outcome.Failure = Outcome.Failure("Windows data protection (DPAPI) failed: ${e.message}", e)

    private companion object {
        const val MARK = "dpapi:"
    }
}
