package com.glyphdraft.engine.keys

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.glyphdraft.core.Outcome
import java.io.IOException
import java.nio.file.Path
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * [KeyProtection] for Android: the key is encrypted (AES-GCM) with a secret that the Android Keystore holds and never
 * hands out. The file lies in the app's private folder, which no other app can read.
 */
class KeystoreKeyProtection : KeyProtection {
    override fun restrict(file: Path): Outcome<Unit> = Outcome.Success(Unit)

    override fun seal(key: String): Outcome<String> =
        withKeystore {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secret())
            Base64.getEncoder().encodeToString(cipher.iv + cipher.doFinal(key.toByteArray(Charsets.UTF_8)))
        }

    override fun open(stored: String): Outcome<String> =
        withKeystore {
            val sealed = Base64.getDecoder().decode(stored)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
            String(cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES), Charsets.UTF_8)
        }

    /** The secret of the app, made on the first use. */
    private fun secret(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        val existing = store.getKey(ALIAS, null) as? SecretKey
        if (existing != null) {
            return existing
        }

        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val specification =
            KeyGenParameterSpec
                .Builder(ALIAS, purposes)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(specification)
        return generator.generateKey()
    }

    /** The failures of the Keystore and of a value that was not sealed by it, as outcomes. */
    private fun withKeystore(action: () -> String): Outcome<String> =
        try {
            Outcome.Success(action())
        } catch (e: GeneralSecurityException) {
            failure(e)
        } catch (e: IOException) {
            failure(e)
        } catch (e: ProviderException) {
            failure(e)
        } catch (e: IllegalArgumentException) {
            failure(e)
        } catch (e: IndexOutOfBoundsException) {
            // A stored value shorter than its initialisation vector.
            failure(e)
        }

    private fun failure(e: Exception): Outcome.Failure = Outcome.Failure("The Android Keystore failed: ${e.message}", e)

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "glyphdraft.apikeys"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
