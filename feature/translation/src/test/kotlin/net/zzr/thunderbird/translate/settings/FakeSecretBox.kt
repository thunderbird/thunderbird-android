package net.zzr.thunderbird.translate.settings

import android.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Test-only stand-in for the Android Keystore box (Robolectric has no AndroidKeyStore provider).
 * Uses the same "ks1:" format with a fixed in-memory AES key. Never used in production code.
 */
internal class FakeSecretBox(private val available: Boolean = true) : SecretBox {
    private val key = SecretKeySpec(ByteArray(32) { (it * 7).toByte() }, "AES")

    override fun encrypt(plain: String): String {
        check(available) { "keystore unavailable" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return KeystoreSecretBox.PREFIX + Base64.encodeToString(cipher.iv + cipher.doFinal(plain.toByteArray()), Base64.NO_WRAP)
    }

    override fun decrypt(stored: String): String? {
        if (!KeystoreSecretBox.isEncrypted(stored)) return null
        return try {
            val bytes = Base64.decode(stored.removePrefix(KeystoreSecretBox.PREFIX), Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)))
        } catch (e: Exception) {
            null
        }
    }
}
